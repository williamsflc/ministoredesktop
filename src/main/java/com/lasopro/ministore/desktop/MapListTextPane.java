package com.lasopro.ministore.desktop;

/**
 *
 * @author williams
 */
import com.lasopro.ministore.util.Resources;
import com.lasopro.ministore.util.Util;
import javax.swing.*;
import javax.swing.event.CaretEvent;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MapListTextPane extends JTextPane {

    private List<Map<String, Object>> data;
    private int selectedIndex = -1;

    private final SimpleAttributeSet normalStyle = new SimpleAttributeSet();
    private final SimpleAttributeSet selectedStyle = new SimpleAttributeSet();
    private Formatter formater;
    private int headerLines = 0;
    private int footerLines = 0;
    
    private List<ActionListener> actionListener;

    public MapListTextPane() {
        
        this.data = new ArrayList<>();
        
        actionListener = new ArrayList<>();
        setEditable(false);
        setOpaque(true);
        setBackground(Estilos.FONDO);
        //setFont(new Font("Monospaced", Font.PLAIN, 15));

        StyleConstants.setBackground(normalStyle, Estilos.FONDO);
        StyleConstants.setBackground(selectedStyle, Estilos.PRIMARIO_SUAVE);

        // Detectar cambio de línea por mouse o teclado
        addCaretListener(this::onCaretUpdate);

        // Doble click
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    fireActionListener();
                }
            }
        });

        // Enter
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    e.consume();
                    fireActionListener();
                }
            }
        });
    }

    /* ================================
       API PUBLICA
       ================================ */

    public void setData(List<Map<String, Object>> data) {
        this.data = data;
        selectedIndex = -1;
        setFormatter(formater);
        setText("");

        if (data == null || data.isEmpty()) return;
        
        if(selectedIndex < 0) selectedIndex = 0;
        
        String header = formater.header();
        String footer = formater.footer();
        headerLines = countLines(header);
        footerLines = countLines(footer);
        StringBuilder sb = new StringBuilder();
        sb.append(header).append("\n\n");
        for (Map<String, Object> map : data) {
            sb.append(formater.format(map)).append("\n");
        }
        sb.append(footer);
        setText(sb.toString());
        insertarImagenes();
        try {
        highlightLine(selectedIndex, getTotalLines());    
        } catch (Exception e) {
        }
        
        
    }
    
    public List<Map<String, Object>> getData(){
        return this.data;
    }
    
    
    public void setFormatter(Formatter formatter){
        this.formater  =formatter;
    }
   
    

    public Map<String, Object> getSelectedElement() {
        if (data == null || selectedIndex < 0 || selectedIndex >= data.size()) {
            return null;
        }
        return data.get(selectedIndex);
    }

    /** Posición en pantalla de la línea del producto, o null si aún no se ha dibujado. */
    Rectangle lineaDeProducto(int fila) {
        try {
            java.awt.geom.Rectangle2D r = modelToView2D(getLineStartOffset(headerLines + 2 + fila));
            return r == null ? null : r.getBounds();
        } catch (BadLocationException | RuntimeException e) {
            return null;
        }
    }

    /* ================================
       LOGICA INTERNA
       ================================ */

    private void onCaretUpdate(CaretEvent e) {
        try {
            int caretPos = e.getDot();
            int line = getLineOfOffset(caretPos);
            int totalLines = getTotalLines();
            highlightLine(line,totalLines);
        } catch (BadLocationException ignored) {}
    }

    private void highlightLine(int line, int totalLines) {
        if (data == null || line < 0) {
            return;
        }

        try {
            long st = Calendar.getInstance().getTimeInMillis();
            StyledDocument doc = getStyledDocument();

            int dl = doc.getLength();

            if (dl <= 0) {
                return;
            }

            // replace=false: solo se cambia el fondo; con true se borrarían
            // también las imágenes insertadas con ${image:...}
            doc.setCharacterAttributes(
                    0,
                    doc.getLength(),
                    normalStyle,
                    false
            );
            
            if (line > headerLines && line <= (totalLines-footerLines-2)) {
                int start = getLineStartOffset(line);
                int end = getLineEndOffset(line);

                doc.setCharacterAttributes(
                        start,
                        end - start,
                        selectedStyle,
                        false
                );
                selectedIndex = line - headerLines-2;
            }
        } catch (Exception ignored) {}
    }

    private int getTotalLines() throws BadLocationException{
        Element root = getDocument().getDefaultRootElement();
        return root.getElementCount();
    }

    private int getLineOfOffset(int offset) throws BadLocationException {
        Element root = getDocument().getDefaultRootElement();
        return root.getElementIndex(offset);
    }

    private int getLineStartOffset(int line) throws BadLocationException {
        Element root = getDocument().getDefaultRootElement();
        return root.getElement(line).getStartOffset();
    }

    private int getLineEndOffset(int line) throws BadLocationException {
        Element root = getDocument().getDefaultRootElement();
        return root.getElement(line).getEndOffset();
    }
    
    public static interface Formatter{
        public String format(Map<String,Object> info);
        public String header();
        public String footer();
    }
    
    
    public void addActionListener(ActionListener listener){
        actionListener.add(listener);
    }
    
    public void fireActionListener(){
        for(ActionListener l : actionListener){
            l.actionPerformed(new ActionEvent(this, 0, "select"));
        }
    }
    
    public static int countLines(String texto) {
        if (texto == null || texto.isEmpty()) {
            return 0;
        }
        return texto.split("\\R", -1).length - 1;
    }

    /* ================================
       IMAGENES EN EL TEXTO
       ${image:ruta}              -> imagen con su tamaño original
       ${image:ruta,ancho,alto}   -> imagen redimensionada a ancho x alto
       ${logo}                    -> logo de la app (app.logo) a 150x150
       Cada tag se reemplaza por UN solo carácter que lleva la imagen, sin
       agregar ni quitar saltos de línea, por lo que el conteo de líneas y la
       selección de productos no cambian.
       ================================ */

    private static final Pattern IMAGE_TAG = Pattern.compile(
            "\\$\\{image:([^,}]+?)\\s*(?:,\\s*(\\d+)\\s*,\\s*(\\d+)\\s*)?\\}|\\$\\{logo\\}");
    private static final int LOGO_SIZE = 150;
    /** Imágenes ya cargadas, por ruta y tamaño (setData se llama con cada cambio). */
    private static final Map<String, Icon> IMAGE_CACHE = new ConcurrentHashMap<>();
    /** Rutas que fallaron y cuándo, para no reintentar ni llenar el log en cada setData. */
    private static final Map<String, Long> IMAGE_FAILED = new ConcurrentHashMap<>();
    private static final long RETRY_FAILED_MS = 60_000;

    private void insertarImagenes() {
        StyledDocument doc = getStyledDocument();
        String text;
        try {
            text = doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            return;
        }
        if (!text.contains("${")) {
            return;
        }
        List<int[]> rangos = new ArrayList<>();
        List<Icon> iconos = new ArrayList<>();
        Matcher m = IMAGE_TAG.matcher(text);
        while (m.find()) {
            Icon icon;
            if (m.group(0).equals("${logo}")) {
                icon = imagen(Resources.p("app.logo"), LOGO_SIZE, LOGO_SIZE);
            } else {
                int w = m.group(2) == null ? -1 : Integer.parseInt(m.group(2));
                int h = m.group(3) == null ? -1 : Integer.parseInt(m.group(3));
                icon = imagen(m.group(1).trim(), w, h);
            }
            rangos.add(new int[]{m.start(), m.end()});
            iconos.add(icon);
        }
        // De atrás hacia adelante para no desplazar las posiciones pendientes
        for (int i = rangos.size() - 1; i >= 0; i--) {
            int start = rangos.get(i)[0];
            int end = rangos.get(i)[1];
            try {
                doc.remove(start, end - start);
                Icon icon = iconos.get(i);
                if (icon != null) {
                    SimpleAttributeSet attrs = new SimpleAttributeSet();
                    StyleConstants.setIcon(attrs, icon);
                    doc.insertString(start, " ", attrs);
                }
            } catch (BadLocationException e) {
                logError("No se pudo insertar la imagen en la posición " + start, e);
            }
        }
    }

    private static void logError(String msg, Throwable e) {
        if (MinistoreDesktop.log != null) {
            MinistoreDesktop.log.err(msg, e);
        }
    }

    /**
     * Carga (con caché) la imagen de la ruta indicada. ancho/alto &lt;= 0 usa
     * el tamaño original.
     *
     * @return el icono o null si no se pudo leer la imagen.
     */
    private static Icon imagen(String ruta, int ancho, int alto) {
        if (ruta == null || ruta.isBlank()) {
            return null;
        }
        String key = ruta + "|" + ancho + "|" + alto;
        Icon cached = IMAGE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        Long fallo = IMAGE_FAILED.get(key);
        if (fallo != null && System.currentTimeMillis() - fallo < RETRY_FAILED_MS) {
            return null;
        }
        try {
            java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new java.io.File(ruta));
            if (img == null) {
                throw new java.io.IOException("Formato de imagen no soportado");
            }
            int w = ancho > 0 ? ancho : img.getWidth();
            int h = alto > 0 ? alto : img.getHeight();
            Icon icon = new ScaledImageIcon(img, w, h);
            IMAGE_CACHE.put(key, icon);
            IMAGE_FAILED.remove(key);
            return icon;
        } catch (Exception e) {
            IMAGE_FAILED.put(key, System.currentTimeMillis());
            logError("No se pudo cargar la imagen '" + ruta + "' de la factura", e);
            return null;
        }
    }

    /**
     * Icono que ocupa ancho x alto y dibuja la imagen original escalada al
     * pintar. En pantalla usa una copia reducida con buena calidad (según la
     * escala del monitor); al imprimir dibuja la original para que la impresora
     * reciba la imagen en su resolución completa.
     */
    private static final class ScaledImageIcon implements Icon {
        private final java.awt.image.BufferedImage original;
        private final int width;
        private final int height;
        private java.awt.image.BufferedImage pantalla;

        ScaledImageIcon(java.awt.image.BufferedImage original, int width, int height) {
            this.original = original;
            this.width = width;
            this.height = height;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                if (g instanceof java.awt.print.PrinterGraphics || g instanceof PrintGraphics) {
                    g2.drawImage(original, x, y, width, height, null);
                    return;
                }
                double sx = Math.abs(g2.getTransform().getScaleX());
                double sy = Math.abs(g2.getTransform().getScaleY());
                int tw = Math.max(1, (int) Math.round(width * sx));
                int th = Math.max(1, (int) Math.round(height * sy));
                java.awt.image.BufferedImage img = imagenPantalla(tw, th);
                g2.drawImage(img, x, y, width, height, null);
            } finally {
                g2.dispose();
            }
        }

        /** Copia reducida para el tamaño real en pantalla (se recalcula si cambia la escala). */
        private synchronized java.awt.image.BufferedImage imagenPantalla(int tw, int th) {
            if (original.getWidth() <= tw && original.getHeight() <= th) {
                return original; // no se agranda aquí; drawImage la escala con bicúbica
            }
            if (pantalla == null || pantalla.getWidth() != tw || pantalla.getHeight() != th) {
                pantalla = escalarExacto(original, tw, th);
            }
            return pantalla;
        }

        /** Reduce a exactamente tw x th con reducciones sucesivas a la mitad. */
        private static java.awt.image.BufferedImage escalarExacto(java.awt.image.BufferedImage src, int tw, int th) {
            java.awt.image.BufferedImage cur = src;
            int cw = src.getWidth();
            int ch = src.getHeight();
            do {
                cw = Math.max(tw, cw / 2);
                ch = Math.max(th, ch / 2);
                java.awt.image.BufferedImage next = new java.awt.image.BufferedImage(cw, ch, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = next.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    g.drawImage(cur, 0, 0, cw, ch, null);
                } finally {
                    g.dispose();
                }
                cur = next;
            } while (cw != tw || ch != th);
            return cur;
        }

        @Override
        public int getIconWidth() {
            return width;
        }

        @Override
        public int getIconHeight() {
            return height;
        }
    }

}
