package com.lasopro.ministore.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.lasopro.ministore.util.Util;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.TitledBorder;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/**
 * Único lugar donde se definen el tema, la paleta y la tipografía de la
 * aplicación. Las pantallas aplican estos estilos después de initComponents,
 * por lo que el editor visual de NetBeans se puede seguir usando.
 */
final class Estilos {

    // ---- Paleta ----
    static final Color PRIMARIO = new Color(0x25639E);
    static final Color PRIMARIO_OSCURO = new Color(0x1D4F80);
    static final Color PRIMARIO_SUAVE = new Color(0xE8F0F8);
    static final Color MENU = new Color(0x1E2F40);
    static final Color MENU_ACTIVO = new Color(0x2C435A);
    static final Color MENU_TEXTO = new Color(0xD5DFE9);
    static final Color FONDO = Color.WHITE;
    static final Color FONDO_ALTERNO = new Color(0xF6F8FA);
    static final Color BORDE = new Color(0xD5DCE3);
    static final Color TEXTO = new Color(0x22303D);
    static final Color TEXTO_SUAVE = new Color(0x5C6B7A);
    static final Color EXITO = new Color(0x1E7145);
    static final Color EXITO_SUAVE = new Color(0xE1F3E8);
    static final Color ALERTA = new Color(0x8A5300);
    static final Color ALERTA_SUAVE = new Color(0xFDF0D5);
    static final Color PELIGRO = new Color(0xB3261E);
    static final Color PELIGRO_SUAVE = new Color(0xFBE6E4);
    static final Color NEUTRO_SUAVE = new Color(0xE9EDF1);

    /** Fuente de ancho fijo, solo para el comprobante y la cinta de la calculadora. */
    static final String FUENTE_FIJA = Font.MONOSPACED;
    static final int MARGEN = 12;

    private Estilos() {
    }

    // ------------------------------------------------------------------
    // Tema y tipografía
    // ------------------------------------------------------------------

    /** Instala el tema. Debe llamarse antes de crear cualquier ventana. */
    static void instalar() {
        Map<String, String> d = new HashMap<>();
        d.put("@accentColor", hex(PRIMARIO));
        d.put("@background", hex(FONDO));
        d.put("@foreground", hex(TEXTO));
        d.put("Component.arc", "8");
        d.put("Button.arc", "8");
        d.put("TextComponent.arc", "8");
        d.put("Component.borderColor", hex(BORDE));
        d.put("Component.focusWidth", "1");
        d.put("Component.innerFocusWidth", "0");
        d.put("Button.background", hex(FONDO));
        d.put("Button.margin", "4,14,4,14");
        d.put("TextField.margin", "4,8,4,8");
        d.put("PasswordField.margin", "4,8,4,8");
        d.put("ComboBox.padding", "4,8,4,8");
        d.put("TextField.inactiveBackground", hex(FONDO_ALTERNO));
        d.put("TextField.disabledBackground", hex(FONDO_ALTERNO));
        d.put("ScrollBar.thumbArc", "999");
        d.put("ScrollBar.width", "12");
        d.put("ScrollBar.thumbInsets", "2,2,2,2");
        d.put("ScrollBar.track", hex(FONDO));
        d.put("Popup.dropShadowPainted", "false");
        d.put("Table.alternateRowColor", hex(FONDO_ALTERNO));
        d.put("Table.selectionBackground", "#CFE1F2");
        d.put("Table.selectionForeground", hex(TEXTO));
        d.put("Table.selectionInactiveBackground", "#DFE9F3");
        d.put("Table.selectionInactiveForeground", hex(TEXTO));
        d.put("Table.cellMargins", "2,8,2,8");
        d.put("TableHeader.background", hex(NEUTRO_SUAVE));
        d.put("TableHeader.foreground", hex(TEXTO_SUAVE));
        d.put("TableHeader.separatorColor", hex(NEUTRO_SUAVE));
        d.put("TableHeader.bottomSeparatorColor", hex(BORDE));
        d.put("TableHeader.cellMargins", "4,8,4,8");
        d.put("TableHeader.font", "bold");
        d.put("List.selectionBackground", "#CFE1F2");
        d.put("List.selectionForeground", hex(TEXTO));
        d.put("List.selectionInactiveBackground", "#DFE9F3");
        d.put("List.selectionInactiveForeground", hex(TEXTO));
        d.put("Button.default.background", hex(PRIMARIO));
        d.put("Button.default.foreground", "#FFFFFF");
        d.put("Button.default.focusedBackground", hex(PRIMARIO));
        d.put("Button.default.hoverBackground", hex(PRIMARIO_OSCURO));
        d.put("Button.default.pressedBackground", hex(MENU));
        d.put("Button.default.borderColor", hex(PRIMARIO));
        d.put("Button.default.borderWidth", "1");
        // Las secciones llevan título en negrita, sin recuadro
        d.put("TitledBorder.border", "4,0,4,0");
        d.put("TitledBorder.titleColor", hex(PRIMARIO_OSCURO));
        d.put("TitledBorder.font", "bold +2");
        FlatLaf.setGlobalExtraDefaults(d);
        FlatLaf.setUseNativeWindowDecorations(false);
        aplicarFuente(13);
        if (!FlatLightLaf.setup()) {
            System.err.println("No se pudo instalar el tema de la interfaz");
        }
    }

    /** Fuente base de toda la interfaz; los demás tamaños son relativos a ella. */
    static void aplicarFuente(int size) {
        UIManager.put("defaultFont", new FontUIResource(familia(), Font.PLAIN, size));
    }

    private static String familia() {
        Set<String> instaladas = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Segoe UI", "Noto Sans"}) {
            if (instaladas.contains(f)) {
                return f;
            }
        }
        return Font.SANS_SERIF;
    }

    static String hex(Color c) {
        return String.format("#%06X", c.getRGB() & 0xFFFFFF);
    }

    /**
     * Quita los colores, fuentes y bordes fijados por el editor visual para que
     * manden los del tema. Se llama justo después de initComponents.
     */
    static void normalizar(Component c) {
        if (c instanceof MapListTextPane || c instanceof JTable) {
            return;
        }
        if (c instanceof JTextField || c instanceof AbstractButton
                || c instanceof JComboBox || c instanceof JLabel) {
            JComponent jc = (JComponent) c;
            boolean etiqueta = c instanceof JLabel;
            jc.setFont(null);
            jc.setForeground(null);
            jc.setBackground(null);
            if (!etiqueta) {
                jc.setBorder(null);
            }
            jc.updateUI();
            if (c instanceof JComboBox) {
                return;
            }
        } else if (c instanceof JPanel p) {
            p.setBackground(FONDO);
            if (p.getBorder() instanceof TitledBorder tb) {
                p.setBorder(BorderFactory.createTitledBorder(tb.getTitle().replaceFirst("^\\[.\\] *", "")));
            }
        }
        if (c instanceof Container cont) {
            for (Component hijo : cont.getComponents()) {
                normalizar(hijo);
            }
        }
    }

    static void estilo(JComponent c, String estilo) {
        c.putClientProperty(FlatClientProperties.STYLE, estilo);
    }

    static void ayuda(JTextField campo, String texto) {
        campo.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, texto);
    }

    /** Marca el campo en rojo si su contenido no es válido. */
    static void marcarValido(JComponent campo, boolean valido) {
        campo.putClientProperty(FlatClientProperties.OUTLINE, valido ? null : FlatClientProperties.OUTLINE_ERROR);
    }

    // ------------------------------------------------------------------
    // Botones: uno principal por pantalla, el resto con el estilo del tema
    // ------------------------------------------------------------------

    static void principal(AbstractButton b) {
        estilo(b, "background:" + hex(PRIMARIO) + ";foreground:#FFFFFF;hoverBackground:" + hex(PRIMARIO_OSCURO)
                + ";pressedBackground:" + hex(MENU) + ";focusedBackground:" + hex(PRIMARIO)
                + ";borderColor:" + hex(PRIMARIO) + ";hoverBorderColor:" + hex(PRIMARIO_OSCURO) + ";font:bold");
    }

    static void peligro(AbstractButton b) {
        estilo(b, "foreground:" + hex(PELIGRO) + ";hoverBackground:" + hex(PELIGRO_SUAVE)
                + ";pressedBackground:" + hex(PELIGRO_SUAVE));
    }

    static void deMenu(AbstractButton b, int margenVertical) {
        estilo(b, "background:" + hex(MENU) + ";foreground:" + hex(MENU_TEXTO)
                + ";hoverBackground:" + hex(MENU_ACTIVO) + ";pressedBackground:" + hex(MENU_ACTIVO)
                + ";focusedBackground:" + hex(MENU) + ";borderWidth:0;focusWidth:0;margin:" + margenVertical + ",12," + margenVertical + ",12"
                + (b instanceof JButton ? "" : ";selectedBackground:" + hex(PRIMARIO) + ";selectedForeground:#FFFFFF"));
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setHorizontalTextPosition(SwingConstants.RIGHT);
        b.setIconTextGap(10);
        b.setAlignmentX(0f);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, b.getPreferredSize().height));
    }

    // ------------------------------------------------------------------
    // Distribución
    // ------------------------------------------------------------------

    /**
     * Acomoda un formulario por filas con espaciado uniforme: dos componentes son
     * etiqueta y campo; cuatro, dos campos en la misma fila; uno solo ocupa todo el ancho.
     */
    static void formulario(JPanel panel, Component[]... filas) {
        panel.removeAll();
        panel.setLayout(new GridBagLayout());
        int columnas = Arrays.stream(filas).anyMatch(f -> f.length == 4) ? 4 : 2;
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.fill = GridBagConstraints.HORIZONTAL;
        for (Component[] fila : filas) {
            for (int i = 0; i < fila.length; i++) {
                boolean etiqueta = fila.length > 1 && i % 2 == 0;
                boolean ultimo = i == fila.length - 1;
                g.gridx = i;
                g.gridwidth = ultimo ? columnas - i : 1;
                g.weightx = etiqueta ? 0 : 1;
                // Entre los dos campos de una fila va una separación mayor
                g.insets = new Insets(4, etiqueta && i > 0 ? MARGEN + 4 : 0, 4, etiqueta ? MARGEN : 0);
                panel.add(fila[i], g);
            }
            g.gridy++;
        }
        g.insets = new Insets(0, 0, 0, 0);
        g.gridx = 0;
        g.gridwidth = columnas;
        g.weighty = 1;
        panel.add(Box.createGlue(), g);
    }

    static Component[] fila(Component... c) {
        return c;
    }

    /** Fila horizontal; un null es el espacio que empuja lo que sigue a la derecha. */
    static JPanel barra(Component... componentes) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        boolean separar = false;
        for (Component c : componentes) {
            if (c == null) {
                p.add(Box.createHorizontalGlue());
                continue;
            }
            if (separar) {
                p.add(Box.createHorizontalStrut(8));
            }
            if (c instanceof JTextField || c instanceof JComboBox) {
                JComponent campo = (JComponent) c;
                limitarAlto(campo);
                // Al cambiar la letra el tema aún se está reinstalando: se mide después
                c.addPropertyChangeListener("font", e -> SwingUtilities.invokeLater(() -> limitarAlto(campo)));
            }
            p.add(c);
            separar = true;
        }
        return p;
    }

    /** Evita que BoxLayout estire el campo; con columnas definidas tampoco crece a lo ancho. */
    private static void limitarAlto(JComponent c) {
        Dimension d = c.getPreferredSize();
        boolean fijo = c instanceof JTextField t && t.getColumns() > 0;
        c.setMaximumSize(new Dimension(fijo ? d.width : Short.MAX_VALUE, d.height));
        c.setMinimumSize(new Dimension(fijo ? d.width : Math.min(d.width, 140), d.height));
        c.revalidate();
    }

    /** Proporción entre la letra configurada y la estándar, para los anchos en píxeles. */
    static float escalaLetra() {
        Font f = UIManager.getFont("defaultFont");
        return f == null ? 1 : Math.max(1, f.getSize2D() / 13f);
    }

    /** Distribución común de los catálogos: formulario, búsqueda y tabla. */
    static void catalogo(JPanel pantalla, JPanel formulario, int anchoFormulario,
            JLabel etiquetaBuscar, JTextField buscar, JButton eliminar, JScrollPane scroll, JTable tabla) {
        pantalla.removeAll();
        pantalla.setLayout(new java.awt.BorderLayout(0, 8));
        pantalla.setBorder(BorderFactory.createEmptyBorder(MARGEN, MARGEN, MARGEN, MARGEN));
        Dimension d = formulario.getPreferredSize();
        formulario.setPreferredSize(new Dimension(Math.max(anchoFormulario, d.width), d.height));
        JPanel izquierda = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        izquierda.setOpaque(false);
        izquierda.add(formulario);
        buscar.setColumns(24);
        peligro(eliminar);
        JPanel norte = new JPanel(new java.awt.BorderLayout(0, MARGEN));
        norte.setOpaque(false);
        norte.add(izquierda, java.awt.BorderLayout.CENTER);
        norte.add(barra(etiquetaBuscar, buscar, null, eliminar), java.awt.BorderLayout.SOUTH);
        pantalla.add(norte, java.awt.BorderLayout.NORTH);
        pantalla.add(scroll, java.awt.BorderLayout.CENTER);
        tabla(tabla);
    }

    // ------------------------------------------------------------------
    // Tablas y etiquetas de estado
    // ------------------------------------------------------------------

    static void tabla(JTable t) {
        t.setFillsViewportHeight(true);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.getTableHeader().setReorderingAllowed(false);
        ajustarAltoFilas(t);
        t.addPropertyChangeListener("font", e -> ajustarAltoFilas(t));
        angostarId(t);
        t.addPropertyChangeListener("model", e -> angostarId(t));

        // El título de cada columna se alinea igual que sus datos
        TableCellRenderer base = t.getTableHeader().getDefaultRenderer();
        t.getTableHeader().setDefaultRenderer((tabla, valor, sel, foco, fila, col) -> {
            Component c = base.getTableCellRendererComponent(tabla, valor, sel, foco, fila, col);
            if (c instanceof JLabel l) {
                TableCellRenderer celda = tabla.getColumnModel().getColumn(col).getCellRenderer();
                if (celda == null) {
                    celda = tabla.getDefaultRenderer(tabla.getColumnClass(col));
                }
                boolean derecha = celda instanceof CeldaNumero
                        || celda instanceof CeldaEtiqueta e && e.etiqueta.getHorizontalAlignment() == SwingConstants.RIGHT;
                l.setHorizontalAlignment(derecha ? SwingConstants.RIGHT : SwingConstants.LEFT);
            }
            return c;
        });
    }

    private static void angostarId(JTable t) {
        if (t.getColumnCount() > 0 && "Id".equals(t.getColumnName(0))) {
            t.getColumnModel().getColumn(0).setMaxWidth(90);
        }
    }

    private static void ajustarAltoFilas(JTable t) {
        t.setRowHeight(t.getFontMetrics(t.getFont()).getHeight() + 11);
    }

    static void anchos(JTable t, int... anchos) {
        aplicarAnchos(t, anchos);
        t.addPropertyChangeListener("font", e -> aplicarAnchos(t, anchos));
    }

    private static void aplicarAnchos(JTable t, int[] anchos) {
        for (int i = 0; i < anchos.length; i++) {
            t.getColumnModel().getColumn(i).setPreferredWidth(Math.round(anchos[i] * escalaLetra()));
        }
    }

    /** Fecha (con hora si el valor la tiene) en el formato único de la aplicación. */
    static class CeldaFecha extends DefaultTableCellRenderer {
        @Override
        protected void setValue(Object v) {
            setText(v instanceof java.util.Date d ? Util.formatFechaHora(d) : Util.formatFecha(v));
        }
    }

    static class CeldaNumero extends DefaultTableCellRenderer {
        CeldaNumero() {
            setHorizontalAlignment(RIGHT);
        }

        @Override
        protected void setValue(Object v) {
            setText(numero(v));
        }
    }

    /** 5.0 se muestra como 5; 2.5 se conserva. */
    static String numero(Object v) {
        if (!(v instanceof Number n)) {
            return v == null ? "" : v.toString();
        }
        double d = n.doubleValue();
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    /** Lista que, mientras no se elige nada, muestra una indicación en gris. */
    static class OpcionPendiente extends javax.swing.DefaultListCellRenderer {
        private final String indicacion;

        OpcionPendiente(String indicacion) {
            this.indicacion = indicacion;
        }

        @Override
        public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value == null ? indicacion : value, index, isSelected, cellHasFocus);
            if (value == null) {
                setForeground(TEXTO_SUAVE);
            }
            return this;
        }
    }

    /**
     * Reemplaza las filas de un catálogo en una sola operación. Se puede llamar
     * desde cualquier hilo; si hay una celda en edición, primero se guarda.
     */
    static void llenar(JTable t, List<Object[]> filas) {
        SwingUtilities.invokeLater(() -> {
            if (t.isEditing()) {
                t.getCellEditor().stopCellEditing();
            }
            javax.swing.table.DefaultTableModel m = (javax.swing.table.DefaultTableModel) t.getModel();
            m.setRowCount(0);
            filas.forEach(m::addRow);
        });
    }

    enum Tono {
        EXITO(Estilos.EXITO, EXITO_SUAVE), ALERTA(Estilos.ALERTA, ALERTA_SUAVE),
        PELIGRO(Estilos.PELIGRO, PELIGRO_SUAVE), INFO(PRIMARIO_OSCURO, PRIMARIO_SUAVE),
        NEUTRO(TEXTO_SUAVE, NEUTRO_SUAVE);

        final Color texto;
        final Color fondo;

        Tono(Color texto, Color fondo) {
            this.texto = texto;
            this.fondo = fondo;
        }
    }

    static Tono tonoEstado(Object estado) {
        return switch (String.valueOf(estado).toLowerCase()) {
            case "activo", "finalizada" -> Tono.EXITO;
            case "anulada" -> Tono.PELIGRO;
            default -> Tono.NEUTRO;
        };
    }

    /** Texto dentro de una cápsula de color. Sin tono se comporta como una etiqueta normal. */
    static class Etiqueta extends JLabel {
        private Tono tono;

        void mostrar(String texto, Tono tono) {
            this.tono = tono;
            setText(texto);
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return tono == null ? d : new Dimension(d.width + 18, d.height + 4);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (tono == null || getText() == null || getText().isEmpty()) {
                super.paintComponent(g);
                return;
            }
            if (isOpaque()) {
                g.setColor(getBackground());
                g.fillRect(0, 0, getWidth(), getHeight());
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            Insets in = getInsets();
            int w = Math.round(BasicGraphicsUtils.getStringWidth(this, fm, getText())) + 16;
            int h = fm.getHeight() + 2;
            int x = switch (getHorizontalAlignment()) {
                case RIGHT, TRAILING -> getWidth() - in.right - w;
                case CENTER -> (getWidth() - w) / 2;
                default -> in.left;
            };
            int y = (getHeight() - h) / 2;
            g2.setColor(tono.fondo);
            g2.fillRoundRect(x, y, w, h, h, h);
            g2.setColor(tono.texto);
            BasicGraphicsUtils.drawString(this, g2, getText(), x + 8, y + 1 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Celda que muestra su texto como etiqueta de color. */
    static class CeldaEtiqueta implements TableCellRenderer {
        private final Etiqueta etiqueta = new Etiqueta();
        private final java.util.function.BiConsumer<Etiqueta, Object[]> asignar;

        /** @param asignar recibe la etiqueta y {valor, fila del modelo} */
        CeldaEtiqueta(int alineacion, java.util.function.BiConsumer<Etiqueta, Object[]> asignar) {
            this.asignar = asignar;
            etiqueta.setHorizontalAlignment(alineacion);
            etiqueta.setOpaque(true);
            etiqueta.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int fila, int col) {
            etiqueta.setFont(t.getFont());
            Color alterno = UIManager.getColor("Table.alternateRowColor");
            etiqueta.setBackground(sel ? t.getSelectionBackground()
                    : fila % 2 == 1 && alterno != null ? alterno : t.getBackground());
            etiqueta.setForeground(sel ? t.getSelectionForeground() : t.getForeground());
            asignar.accept(etiqueta, new Object[]{v, t.convertRowIndexToModel(fila)});
            return etiqueta;
        }
    }

    /**
     * Ordenador que solo muestra la flecha en el encabezado y avisa del clic: el
     * orden lo aplica la pantalla sobre todos los registros, no sobre la página.
     */
    static class OrdenExterno extends javax.swing.RowSorter<javax.swing.table.TableModel> {
        private final javax.swing.table.TableModel modelo;
        private final java.util.function.IntConsumer alHacerClic;
        private List<SortKey> claves = List.of();

        OrdenExterno(javax.swing.table.TableModel modelo, java.util.function.IntConsumer alHacerClic) {
            this.modelo = modelo;
            this.alHacerClic = alHacerClic;
        }

        @Override public javax.swing.table.TableModel getModel() { return modelo; }
        @Override public void toggleSortOrder(int column) { alHacerClic.accept(column); }
        @Override public int convertRowIndexToModel(int index) { return index; }
        @Override public int convertRowIndexToView(int index) { return index; }
        @Override public List<? extends SortKey> getSortKeys() { return claves; }
        @Override public int getViewRowCount() { return modelo.getRowCount(); }
        @Override public int getModelRowCount() { return modelo.getRowCount(); }
        @Override public void modelStructureChanged() { }
        @Override public void allRowsChanged() { }
        @Override public void rowsInserted(int first, int end) { }
        @Override public void rowsDeleted(int first, int end) { }
        @Override public void rowsUpdated(int first, int end) { }
        @Override public void rowsUpdated(int first, int end, int column) { }

        @Override
        public void setSortKeys(List<? extends SortKey> keys) {
            claves = keys == null ? List.of() : List.copyOf(keys);
            fireSortOrderChanged();
        }
    }
}
