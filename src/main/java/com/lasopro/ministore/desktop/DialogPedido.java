package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.HistoricoInventario;
import com.lasopro.ministore.db.Productos;
import com.lasopro.ministore.db.Proveedores;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;

/**
 * Ingreso de un pedido completo: los datos del pedido se escriben una sola vez y
 * se suman las existencias de todos sus productos en una misma transacción.
 */
class DialogPedido extends JDialog {

    private static final int CANTIDAD = 3;

    private static final class Linea {
        final Map<String, Object> producto;
        double cantidad;

        Linea(Map<String, Object> producto) {
            this.producto = producto;
        }

        double stock() {
            return producto.get("stock") instanceof Number n ? n.doubleValue() : 0;
        }
    }

    private final class Modelo extends AbstractTableModel {
        private final String[] columnas = {"Código", "Producto", "Stock actual", "Cantidad", "Nuevo stock"};

        @Override public int getRowCount() { return lineas.size(); }
        @Override public int getColumnCount() { return columnas.length; }
        @Override public String getColumnName(int c) { return columnas[c]; }
        @Override public boolean isCellEditable(int f, int c) { return c == CANTIDAD; }

        @Override
        public Object getValueAt(int f, int c) {
            Linea l = lineas.get(f);
            return switch (c) {
                case 0 -> l.producto.get("codigo");
                case 1 -> l.producto.get("nombre");
                case 2 -> l.stock();
                case CANTIDAD -> l.cantidad;
                default -> l.stock() + l.cantidad;
            };
        }

        @Override
        public void setValueAt(Object valor, int f, int c) {
            Double cantidad = leerCantidad(String.valueOf(valor));
            if (cantidad == null) {
                java.awt.Toolkit.getDefaultToolkit().beep();
            } else {
                lineas.get(f).cantidad = cantidad;
            }
            fireTableRowsUpdated(f, f);
            mostrarResumen();
        }
    }

    private final List<Linea> lineas = new ArrayList<>();
    private final Modelo modelo = new Modelo();
    private final JTable tabla = new JTable(modelo);
    private final JComboBox<ComboBoxItem> cbProveedor = new JComboBox<>();
    private final JTextField tNumero = new JTextField(20);
    private final JTextField tFecha = new JTextField(20);
    private final SuggestTextField tProducto = new SuggestTextField();
    private final JTextField tCantidad = new JTextField("1", 5);
    private final JLabel lResumen = new JLabel();
    private final JButton btQuitar = new JButton("Quitar producto");
    private boolean registrado;

    DialogPedido(java.awt.Frame parent) {
        super(parent, "Ingresar pedido", true);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cancelar();
            }
        });

        Estilos.ayuda(tNumero, "Opcional");
        Estilos.ayuda(tFecha, "dd/mm/aaaa (opcional)");
        SelectorFecha.instalar(tFecha);
        Estilos.ayuda(tProducto, "Código o nombre del producto recibido");
        cbProveedor.setRenderer(new Estilos.OpcionPendiente("Seleccionar proveedor..."));
        tCantidad.setHorizontalAlignment(JTextField.RIGHT);
        tProducto.addActionListener(e -> agregar(tProducto.getSelected()));

        JPanel datos = new JPanel();
        datos.setOpaque(false);
        Estilos.formulario(datos,
                Estilos.fila(new JLabel("Proveedor:"), cbProveedor),
                Estilos.fila(new JLabel("Número de pedido:"), tNumero),
                Estilos.fila(new JLabel("Fecha de pedido:"), tFecha));

        JPanel busqueda = new JPanel(new BorderLayout(8, 0));
        busqueda.setOpaque(false);
        busqueda.add(new JLabel("Producto:"), BorderLayout.WEST);
        busqueda.add(tProducto, BorderLayout.CENTER);
        busqueda.add(Estilos.barra(new JLabel("Cantidad:"), tCantidad), BorderLayout.EAST);

        JPanel norte = new JPanel(new BorderLayout(0, Estilos.MARGEN));
        norte.setOpaque(false);
        norte.add(datos, BorderLayout.CENTER);
        norte.add(busqueda, BorderLayout.SOUTH);

        Estilos.tabla(tabla);
        Estilos.anchos(tabla, 100, 330, 95, 85, 95);
        for (int c = 2; c < 5; c++) {
            tabla.getColumnModel().getColumn(c).setCellRenderer(new Estilos.CeldaNumero());
        }
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        tabla.setToolTipText("La cantidad se puede corregir con doble clic");
        tabla.getSelectionModel().addListSelectionListener(e -> btQuitar.setEnabled(tabla.getSelectedRow() >= 0));
        tabla.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "quitar");
        tabla.getActionMap().put("quitar", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                quitar();
            }
        });
        btQuitar.addActionListener(e -> quitar());
        btQuitar.setEnabled(false);
        Estilos.peligro(btQuitar);

        JButton btCancelar = new JButton("Cancelar");
        btCancelar.addActionListener(e -> cancelar());
        JButton btRegistrar = new JButton("Registrar ingreso");
        btRegistrar.addActionListener(e -> registrar());
        Estilos.principal(btRegistrar);

        JPanel contenido = new JPanel(new BorderLayout(0, Estilos.MARGEN));
        contenido.setBackground(Estilos.FONDO);
        contenido.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        contenido.add(norte, BorderLayout.NORTH);
        contenido.add(new JScrollPane(tabla), BorderLayout.CENTER);
        contenido.add(Estilos.barra(btQuitar, lResumen, null, btCancelar, btRegistrar), BorderLayout.SOUTH);
        setContentPane(contenido);
        float k = Estilos.escalaLetra();
        setPreferredSize(new Dimension(Math.round(800 * k), Math.round(560 * k)));
        pack();
        setLocationRelativeTo(parent);
    }

    /** @return true si se registró el pedido */
    static boolean mostrar(java.awt.Frame parent) {
        DialogPedido d = new DialogPedido(parent);
        d.cargar();
        d.setVisible(true);
        d.dispose();
        return d.registrado;
    }

    void cargar() {
        for (Map<String, Object> m : new Proveedores().list(1, 3000).getData()) {
            cbProveedor.addItem(new ComboBoxItem(m.get("id"), m, (String) m.get("nombre")));
        }
        cbProveedor.setSelectedItem(null);
        tProducto.setValues(new Productos().listActiveOnly(1, 10000000).getData());
        mostrarResumen();
    }

    private static Double leerCantidad(String texto) {
        try {
            double d = Double.parseDouble(texto.trim());
            return d > 0 && !Double.isInfinite(d) ? d : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void agregar(Map<String, Object> producto) {
        if (producto == null) {
            return;
        }
        Double cantidad = leerCantidad(tCantidad.getText());
        Estilos.marcarValido(tCantidad, cantidad != null);
        if (cantidad == null) {
            tCantidad.requestFocusInWindow();
            tCantidad.selectAll();
            return;
        }
        terminarEdicion();
        int fila = 0;
        while (fila < lineas.size() && !lineas.get(fila).producto.get("id").equals(producto.get("id"))) {
            fila++;
        }
        if (fila == lineas.size()) {
            lineas.add(new Linea(producto));
        }
        lineas.get(fila).cantidad += cantidad;
        modelo.fireTableDataChanged();
        tabla.setRowSelectionInterval(fila, fila);
        tabla.scrollRectToVisible(tabla.getCellRect(fila, 0, true));
        tCantidad.setText("1");
        tProducto.setText("");
        mostrarResumen();
    }

    private void quitar() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            return;
        }
        if (tabla.isEditing()) {
            tabla.getCellEditor().cancelCellEditing();
        }
        lineas.remove(fila);
        modelo.fireTableDataChanged();
        mostrarResumen();
    }

    private void terminarEdicion() {
        if (tabla.isEditing()) {
            tabla.getCellEditor().stopCellEditing();
        }
    }

    private void mostrarResumen() {
        double unidades = lineas.stream().mapToDouble(l -> l.cantidad).sum();
        lResumen.setText(lineas.isEmpty() ? "Agregue los productos recibidos"
                : lineas.size() + (lineas.size() == 1 ? " producto, " : " productos, ")
                + Estilos.numero(unidades) + (unidades == 1 ? " unidad" : " unidades"));
    }

    private void registrar() {
        terminarEdicion();
        String error = null;
        LocalDate fecha = null;
        try {
            fecha = Util.parseFecha(tFecha.getText());
        } catch (DateTimeParseException e) {
            error = "La fecha de pedido debe tener el formato dd/mm/aaaa, o quedar vacía";
        }
        if (cbProveedor.getSelectedItem() == null) {
            error = "Seleccione el proveedor del pedido";
        } else if (lineas.isEmpty()) {
            error = "Agregue al menos un producto al pedido";
        }
        if (error != null) {
            JOptionPane.showMessageDialog(this, error, "Datos incompletos", JOptionPane.WARNING_MESSAGE);
            return;
        }
        Map<String, Object> pedido = new HashMap<>();
        pedido.put("proveedor_id", ((ComboBoxItem) cbProveedor.getSelectedItem()).getId());
        pedido.put("numero_pedido", tNumero.getText().trim());
        pedido.put("fecha_pedido", fecha);
        Map<Object, Double> cantidades = new LinkedHashMap<>();
        lineas.forEach(l -> cantidades.put(l.producto.get("id"), l.cantidad));
        try {
            new HistoricoInventario().registrarPedido(pedido, cantidades);
        } catch (RuntimeException e) {
            MinistoreDesktop.log.err("Error al registrar el pedido", e);
            String detalle = e.getCause() == null ? e.getMessage() : e.getCause().getMessage();
            JOptionPane.showMessageDialog(this, "No se registró ningún producto del pedido:\n" + detalle,
                    "Error al registrar el pedido", JOptionPane.ERROR_MESSAGE);
            return;
        }
        registrado = true;
        setVisible(false);
        Aviso.exito("Pedido registrado: " + lResumen.getText(), null);
    }

    private void cancelar() {
        if (!lineas.isEmpty() && JOptionPane.showConfirmDialog(this,
                "¿Desea descartar este pedido? No se guardará ningún producto.",
                "Descartar pedido", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        setVisible(false);
    }
}
