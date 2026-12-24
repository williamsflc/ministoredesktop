package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.HistoricoInventario;
import com.lasopro.ministore.db.Productos;
import com.lasopro.ministore.db.Proveedores;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 *
 * @author williams
 */
public class DialogHistoricoInventario extends JDialog {

    private static DialogHistoricoInventario me;
    private final DefaultTableModel modelo;
    private final JLabel lTotal = new JLabel();

    public DialogHistoricoInventario(java.awt.Frame parent) {
        super(parent, true);
        setTitle("Historial de cambios de inventario");
        setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);

        modelo = new DefaultTableModel(new Object[]{"Fecha", "Producto", "Proveedor", "No. de pedido",
            "Fecha de pedido", "Stock actual", "Nuevo stock", "Acción", "Usuario"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                return switch (column) {
                    case 0 -> Date.class;
                    case 4 -> LocalDate.class;
                    case 5, 6 -> Double.class;
                    default -> String.class;
                };
            }
        };
        JTable tabla = new JTable(modelo);
        tabla.setAutoCreateRowSorter(true);
        Estilos.tabla(tabla);
        Estilos.anchos(tabla, 125, 250, 150, 115, 130, 100, 105, 130, 85);
        tabla.setDefaultRenderer(Date.class, new Estilos.CeldaFecha());
        tabla.setDefaultRenderer(LocalDate.class, new Estilos.CeldaFecha());
        tabla.setDefaultRenderer(Double.class, new Estilos.CeldaNumero());
        tabla.getColumnModel().getColumn(7).setCellRenderer(new Estilos.CeldaEtiqueta(SwingConstants.LEFT,
                (e, v) -> e.mostrar((String) v[0],
                        "Nuevo producto".equals(v[0]) ? Estilos.Tono.INFO
                        : "Ingreso de pedido".equals(v[0]) ? Estilos.Tono.EXITO : Estilos.Tono.NEUTRO)));

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(new EmptyBorder(Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN));
        panel.add(new JScrollPane(tabla), BorderLayout.CENTER);
        panel.add(lTotal, BorderLayout.SOUTH);
        setContentPane(panel);
        setSize(1200, 460);
        setLocationByPlatform(true);
    }

    private static String textoAccion(Object accion) {
        return switch (accion == null ? "" : accion.toString()) {
            case "CAMBIO_STOCK" -> "Cambio de stock";
            case "INGRESO_PEDIDO" -> "Ingreso de pedido";
            case "NUEVO_PRODUCTO" -> "Nuevo producto";
            default -> accion == null ? "" : accion.toString();
        };
    }

    public static DialogHistoricoInventario getInst() {
        if (me == null) {
            me = new DialogHistoricoInventario(MinistoreDesktop.getMainFrame());
        }
        return me;
    }

    public void refresh() {
        List<Map<String, Object>> registros = (new HistoricoInventario()).list(1, 500).getData();
        List<Map<String, Object>> proveedores = (new Proveedores()).list(1, 500).getData();
        List<Map<String, Object>> productos = (new Productos()).list(1, 50000).getData();

        modelo.setRowCount(0);
        for (Map<String, Object> registro : registros) {
            String proveedor = "";
            Object proveedorId = registro.get("proveedor_id");
            if (proveedorId != null) {
                for (Map<String, Object> p : proveedores) {
                    if (((Number) p.get("id")).intValue() == ((Number) proveedorId).intValue()) {
                        proveedor = (String) p.get("nombre");
                        break;
                    }
                }
            }
            String producto = findNombreProducto(productos, registro.get("producto_id"));
            modelo.addRow(new Object[]{
                registro.get("fecha"),
                producto,
                proveedor,
                registro.get("numero_pedido"),
                Util.parseFecha(Util.formatFecha(registro.get("fecha_pedido"))),
                numero(registro.get("stock_actual")),
                numero(registro.get("nuevo_stock")),
                textoAccion(registro.get("accion")),
                registro.get("user")
            });
        }

        lTotal.setText(registros.isEmpty() ? "No hay registros en el historial." : registros.size() + " registros");
    }

    public void showDialog() {
        refresh();
        setVisible(true);
    }

    private static Double numero(Object value) {
        return value == null ? null : ((Number) value).doubleValue();
    }

    private static String findNombreProducto(List<Map<String, Object>> productos, Object productoId) {
        if (productoId == null) {
            return "";
        }
        int id = ((Number) productoId).intValue();
        for (Map<String, Object> p : productos) {
            if (((Number) p.get("id")).intValue() == id) {
                return (String) p.get("nombre");
            }
        }
        return "";
    }
}
