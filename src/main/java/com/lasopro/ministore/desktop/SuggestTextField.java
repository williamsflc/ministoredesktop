package com.lasopro.ministore.desktop;

import com.lasopro.ministore.util.Util;
import javax.swing.*;
import javax.swing.event.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * JTextField con sugerencias tipo autocomplete.
 * - Coincidencia EXACTA por codigo -> dispara ActionEvent
 * - Coincidencias parciales por nombre -> muestra popup con sugerencias
 * - Búsqueda case-insensitive e ignora tildes
 * - Navegación con flechas y Enter
 * - Si hay ruta de imágenes configurada, muestra una miniatura de 35x35 al
 *   inicio de cada sugerencia. Las miniaturas se cargan de forma asíncrona,
 *   solo para las filas visibles, y la carga se cancela al seleccionar un
 *   producto, al seguir escribiendo o al cerrar el popup.
 */
public class SuggestTextField extends JTextField {

    // ---- Miniaturas ----
    private static final int THUMB_SIZE = 35;
    /** Variante de alta resolución para pantallas con escala (150 % - 200 %). */
    private static final int THUMB_SIZE_HIDPI = THUMB_SIZE * 2;
    private static final int ROW_HEIGHT_TEXT = 28;
    private static final int ROW_HEIGHT_IMAGE = THUMB_SIZE + 6;
    private static final int MAX_POPUP_HEIGHT_TEXT = 150;
    private static final int MAX_POPUP_HEIGHT_IMAGE = 260;
    /** Filas extra (fuera de la vista) que se precargan. */
    private static final int PRELOAD_BEFORE = 2;
    private static final int PRELOAD_AFTER = 5;
    private static final int THUMB_CACHE_MAX = 500;
    /** Pausa tras dejar de escribir / hacer scroll antes de pedir miniaturas. */
    private static final int THUMB_DELAY_MS = 150;

    /** Marca de "producto sin imagen" en la caché (para no volver a buscarlo). */
    private static final Icon NO_IMAGE = new EmptyIcon(0, null);
    private static final Icon EMPTY_ICON = new EmptyIcon(THUMB_SIZE, null);
    private static final Icon LOADING_ICON = new EmptyIcon(THUMB_SIZE, Estilos.NEUTRO_SUAVE);

    /** Caché compartida (LRU) de miniaturas por código de producto. */
    private static final Map<String, Icon> THUMB_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<String, Icon>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Icon> eldest) {
                    return size() > THUMB_CACHE_MAX;
                }
            });

    /** Hilos para leer y reducir imágenes sin bloquear la interfaz. */
    private static final ExecutorService THUMB_POOL = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "suggest-thumbnails");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    /** Se incrementa cada vez que se cancelan las cargas; las tareas viejas se descartan. */
    private volatile long thumbGeneration = 0;
    /** Códigos con carga en curso (solo se usa desde el hilo de la interfaz). */
    private final Set<String> pendingThumbs = new HashSet<>();
    /** Tareas enviadas al pool (solo se usa desde el hilo de la interfaz). */
    private final List<Future<?>> thumbTasks = new ArrayList<>();
    private final javax.swing.Timer thumbTimer = new javax.swing.Timer(THUMB_DELAY_MS, e -> requestVisibleThumbnails());
    private boolean imagesEnabled = false;

    // ---- Sugerencias ----
    private List<Map<String, Object>> values = new ArrayList<>();

    private final JPopupMenu popup = new JPopupMenu();
    private final JList<Map<String, Object>> suggestionList = new JList<>();
    private DefaultListModel<Map<String, Object>> listModel = new DefaultListModel<>();
    private JScrollPane scroll;

    private Map<String, Object> selected = null;

    public SuggestTextField() {
        super();
        thumbTimer.setRepeats(false);
        initUI();
        initListeners();
    }

    /**
     * Carga los valores base para las sugerencias.
     * @param list
     */
    public void setValues(List<Map<String, Object>> list) {
        this.values = (list != null) ? list : new ArrayList<>();
        this.values.forEach((m)->{
            m.put("normalized",Util.normalize((String)m.get("nombre")+" "+m.get("descripcion") +" "+m.get("codigo")));
        });

    }

    private void initUI() {
        suggestionList.setModel(listModel);
        suggestionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        suggestionList.setFixedCellHeight(ROW_HEIGHT_TEXT);
        suggestionList.setCellRenderer(new FilaProducto());

        scroll = new JScrollPane(suggestionList);
        scroll.setBorder(null);
        popup.setBorder(BorderFactory.createLineBorder(Estilos.BORDE));
        popup.add(scroll);
    }

    /** Existencias, código, nombre y precio en columnas alineadas. */
    private final class FilaProducto extends JPanel implements ListCellRenderer<Map<String, Object>> {
        private final Estilos.Etiqueta stock = new Estilos.Etiqueta();
        private final JLabel codigo = new JLabel();
        private final JLabel nombre = new JLabel();
        private final JLabel precio = new JLabel();

        FilaProducto() {
            super(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            JPanel izquierda = new JPanel(new BorderLayout(10, 0));
            izquierda.setOpaque(false);
            izquierda.add(stock, BorderLayout.WEST);
            izquierda.add(codigo, BorderLayout.CENTER);
            add(izquierda, BorderLayout.WEST);
            add(nombre, BorderLayout.CENTER);
            add(precio, BorderLayout.EAST);
            nombre.setIconTextGap(8);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Map<String, Object>> list,
                Map<String, Object> m, int index, boolean isSelected, boolean cellHasFocus) {
            setBackground(isSelected ? list.getSelectionBackground() : list.getBackground());
            FontMetrics fm = list.getFontMetrics(list.getFont());
            stock.setPreferredSize(new Dimension(fm.stringWidth("Agotado") + 20, 0));
            codigo.setPreferredSize(new Dimension(fm.stringWidth("000000000000000"), 0));
            for (JLabel l : new JLabel[]{stock, codigo, nombre, precio}) {
                l.setFont(list.getFont());
            }
            if (m.get("stock") instanceof Number n) {
                boolean hay = n.doubleValue() > 0;
                stock.mostrar(hay ? Estilos.numero(n) : "Agotado", hay ? Estilos.Tono.EXITO : Estilos.Tono.PELIGRO);
            } else {
                stock.mostrar("", null);
            }
            codigo.setText(String.valueOf(m.get("codigo")));
            nombre.setText(String.valueOf(m.get("nombre")));
            nombre.setIcon(imagesEnabled ? iconFor(m.get("codigo")) : null);
            precio.setText(m.get("precio_venta") instanceof Number n ? Util.formatDecimal(n.doubleValue()) : "");
            return this;
        }
    }

    private void initListeners() {
        // Detectar escritura
        getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { updateSuggestions(); }
            public void removeUpdate(DocumentEvent e) { updateSuggestions(); }
            public void changedUpdate(DocumentEvent e) { updateSuggestions(); }
        });

        // Teclas de navegación
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!popup.isVisible()) return;

                switch (e.getKeyCode()) {
                    case KeyEvent.VK_DOWN:
                        moveSelection(1);
                        e.consume();
                        break;
                    case KeyEvent.VK_UP:
                        moveSelection(-1);
                        e.consume();
                        break;
                    case KeyEvent.VK_ENTER:
                        acceptSelection();
                        e.consume();
                        break;
                    case KeyEvent.VK_ESCAPE:
                        popup.setVisible(false);
                        break;
                }
            }
        });

        // Click con mouse
        suggestionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 1) {
                    acceptSelection();
                }
            }
        });
        suggestionList.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!popup.isVisible()) return;

                switch (e.getKeyCode()) {
                    case KeyEvent.VK_ENTER:
                        acceptSelection();
                        e.consume();
                        break;
                }
            }
        });

        // Al hacer scroll, pedir las miniaturas de las nuevas filas visibles
        scroll.getViewport().addChangeListener(e -> {
            if (imagesEnabled && popup.isVisible()) {
                thumbTimer.restart();
            }
        });

        // Al cerrarse el popup (selección, Esc, pérdida de foco) cancelar cargas pendientes
        popup.addPopupMenuListener(new PopupMenuListener() {
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) { }
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) { cancelThumbnails(); }
            public void popupMenuCanceled(PopupMenuEvent e) { cancelThumbnails(); }
        });
    }

    private void updateSuggestions() {
        cancelThumbnails();
        selected = null; // lo elegido antes ya no corresponde al texto

        String text = getText();
        if (text == null || text.trim().isEmpty() || text.length() <3) {
            popup.setVisible(false);
            return;
        }

        String normalizedInput = Util.normalize(text);

        // 2. Buscar coincidencias por nombre (contains)
        listModel = new DefaultListModel();
        for (Map<String, Object> m : values) {
            String normalized = (String)m.get("normalized");
            if (normalized != null) {
                if (normalized.contains(normalizedInput)) {
                    listModel.addElement(m);
                }
            }
        }

        if (!listModel.isEmpty()) {
            boolean conImagenes = ProductImageLoader.isConfigured();
            if (conImagenes != imagesEnabled) {
                imagesEnabled = conImagenes;
                suggestionList.setFixedCellHeight(imagesEnabled ? ROW_HEIGHT_IMAGE : ROW_HEIGHT_TEXT);
            }
            this.suggestionList.setModel(listModel);
            suggestionList.setSelectedIndex(0);
            showPopup();
            if (imagesEnabled) {
                thumbTimer.restart();
            }
        } else {
            popup.setVisible(false);
        }
    }

    private void showPopup() {
        if (popup.isVisible()) return;
        int maxAlto = imagesEnabled ? MAX_POPUP_HEIGHT_IMAGE : MAX_POPUP_HEIGHT_TEXT;
        popup.setPopupSize(getWidth(), Math.min(maxAlto, listModel.getSize() * suggestionList.getFixedCellHeight())+50);
        popup.show(this, 0, getHeight());
        requestFocusInWindow();
    }

    private void moveSelection(int delta) {
        int index = suggestionList.getSelectedIndex();
        int size = listModel.getSize();
        int newIndex = Math.max(0, Math.min(size - 1, index + delta));
        suggestionList.setSelectedIndex(newIndex);
        suggestionList.ensureIndexIsVisible(newIndex);
    }

    private void acceptSelection() {
        Map<String, Object> elegido = suggestionList.getSelectedValue();
        if (elegido != null) {
            cancelThumbnails();
            setText(String.valueOf(elegido.get("codigo")));
            selected = elegido;
            popup.setVisible(false);
            fireActionEvent(String.valueOf(elegido.get("codigo")));
        }
    }

    /**
     * Dispara ActionEvent estándar de JTextField
     */
    private void fireActionEvent(String codigo) {
        ActionEvent evt = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, codigo);
        for (ActionListener l : getActionListeners()) {
            l.actionPerformed(evt);
        }
    }


    public Map<String, Object> getSelected(){
        return selected;
    }

    // ------------------------------------------------------------------
    // Miniaturas
    // ------------------------------------------------------------------

    /** Icono a mostrar en la fila; nunca bloquea (solo consulta la caché). */
    private Icon iconFor(Object codigo) {
        if (codigo == null) {
            return EMPTY_ICON;
        }
        Icon icon = THUMB_CACHE.get(codigo.toString().trim());
        if (icon == null) {
            return LOADING_ICON;
        }
        return icon == NO_IMAGE ? EMPTY_ICON : icon;
    }

    /** Pide las miniaturas de las filas visibles (más unas filas de margen). */
    private void requestVisibleThumbnails() {
        if (!imagesEnabled || !popup.isVisible() || listModel.isEmpty()) {
            return;
        }
        int first = suggestionList.getFirstVisibleIndex();
        int last = suggestionList.getLastVisibleIndex();
        if (first < 0) {
            return;
        }
        int from = Math.max(0, first - PRELOAD_BEFORE);
        int to = Math.min(listModel.getSize() - 1, last + PRELOAD_AFTER);
        final long gen = thumbGeneration;
        thumbTasks.removeIf(Future::isDone);
        for (int i = from; i <= to; i++) {
            Object c = listModel.get(i).get("codigo");
            if (c == null) {
                continue;
            }
            final String codigo = c.toString().trim();
            if (codigo.isEmpty() || THUMB_CACHE.containsKey(codigo) || pendingThumbs.contains(codigo)) {
                continue;
            }
            pendingThumbs.add(codigo);
            thumbTasks.add(THUMB_POOL.submit(() -> loadThumbnail(codigo, gen)));
        }
    }

    /** Se ejecuta en un hilo del pool. */
    private void loadThumbnail(String codigo, long gen) {
        if (gen != thumbGeneration) {
            return; // cancelada antes de empezar
        }
        Icon icon = null;
        try {
            BufferedImage img = ProductImageLoader.findThumbnailImage(codigo);
            icon = img == null ? NO_IMAGE : toIcon(img);
        } catch (Exception e) {
            // Error de lectura/red: no se guarda en caché para reintentar más adelante
            MinistoreDesktop.log.err("No se pudo cargar la miniatura del producto " + codigo, e);
        }
        if (icon != null) {
            THUMB_CACHE.put(codigo, icon);
        }
        SwingUtilities.invokeLater(() -> {
            pendingThumbs.remove(codigo);
            if (gen == thumbGeneration && popup.isVisible()) {
                repaintCodigo(codigo);
            }
        });
    }

    /** Repinta solo la fila del código indicado. */
    private void repaintCodigo(String codigo) {
        for (int i = 0; i < listModel.getSize(); i++) {
            Object c = listModel.get(i).get("codigo");
            if (c != null && codigo.equals(c.toString().trim())) {
                Rectangle r = suggestionList.getCellBounds(i, i);
                if (r != null) {
                    suggestionList.repaint(r);
                }
            }
        }
    }

    /**
     * Cancela las cargas pendientes. Las que ya están leyendo un archivo terminan
     * (como máximo por el timeout), pero su resultado solo se guarda en la caché
     * y no se repinta nada.
     */
    private void cancelThumbnails() {
        thumbGeneration++;
        thumbTimer.stop();
        for (Future<?> f : thumbTasks) {
            f.cancel(false);
        }
        thumbTasks.clear();
        pendingThumbs.clear();
    }

    /**
     * Crea un icono cuadrado de 35x35 con la imagen centrada, más una variante de
     * 70x70 para pantallas con escala alta.
     */
    private static Icon toIcon(BufferedImage img) {
        BufferedImage base = square(ProductImageLoader.scaleToFit(img, THUMB_SIZE, THUMB_SIZE), THUMB_SIZE);
        BufferedImage hidpi = square(ProductImageLoader.scaleToFit(img, THUMB_SIZE_HIDPI, THUMB_SIZE_HIDPI), THUMB_SIZE_HIDPI);
        return new ImageIcon(new BaseMultiResolutionImage(base, hidpi));
    }

    private static BufferedImage square(BufferedImage img, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.drawImage(img, (size - img.getWidth()) / 2, (size - img.getHeight()) / 2, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    /** Icono vacío (o cuadro de color) del tamaño de la miniatura. */
    private static final class EmptyIcon implements Icon {
        private final int size;
        private final Color color;

        EmptyIcon(int size, Color color) {
            this.size = size;
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            if (color != null) {
                g.setColor(color);
                g.fillRect(x, y, size, size);
            }
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
