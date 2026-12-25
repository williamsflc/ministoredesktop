package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.HistoricoInventario;
import com.lasopro.ministore.db.Productos;
import com.lasopro.ministore.db.Proveedores;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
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
    private final JTextField tBuscar = new JTextField();
    /** Registros que se muestran a la vez; la búsqueda revisa el historial completo. */
    private static final int MAX_VISIBLES = 500;
    private static final int MAX_BUSQUEDA = 100000;
    private List<Registro> registros = new ArrayList<>();
    private int totalRegistros;
    /** Solo se cargan los últimos registros hasta que se busca algo. */
    private boolean completo;
    private boolean cargando;

    /** @param busqueda pedido, código y nombre del producto, en minúsculas y sin tildes */
    private record Registro(Object[] fila, String busqueda) {
    }

    public DialogHistoricoInventario(java.awt.Frame parent) {
        super(parent, true);
        setTitle("Historial de cambios de inventario");
        setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);

        modelo = new DefaultTableModel(new Object[]{"Fecha", "Código", "Producto", "Proveedor", "No. de pedido",
            "Fecha de pedido", "Stock actual", "Nuevo stock", "Acción", "Usuario"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                return switch (column) {
                    case 0 -> Date.class;
                    case 5 -> LocalDate.class;
                    case 6, 7 -> Double.class;
                    default -> String.class;
                };
            }
        };
        JTable tabla = new JTable(modelo);
        tabla.setAutoCreateRowSorter(true);
        Estilos.tabla(tabla);
        Estilos.anchos(tabla, 125, 85, 235, 150, 115, 130, 100, 105, 130, 85);
        tabla.setDefaultRenderer(Date.class, new Estilos.CeldaFecha());
        tabla.setDefaultRenderer(LocalDate.class, new Estilos.CeldaFecha());
        tabla.setDefaultRenderer(Double.class, new Estilos.CeldaNumero());
        tabla.getColumnModel().getColumn(8).setCellRenderer(new Estilos.CeldaEtiqueta(SwingConstants.LEFT,
                (e, v) -> e.mostrar((String) v[0],
                        "Nuevo producto".equals(v[0]) ? Estilos.Tono.INFO
                        : "Ingreso de pedido".equals(v[0]) ? Estilos.Tono.EXITO : Estilos.Tono.NEUTRO)));

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(new EmptyBorder(Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN));
        Estilos.ayuda(tBuscar, "Buscar por número de pedido, código o nombre de producto");
        tBuscar.putClientProperty("JTextField.showClearButton", true);
        tBuscar.registerKeyboardAction(e -> tBuscar.setText(""), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_FOCUSED);
        tBuscar.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                filtrar();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                filtrar();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
            }
        });
        panel.add(tBuscar, BorderLayout.NORTH);
        panel.add(new JScrollPane(tabla), BorderLayout.CENTER);
        panel.add(lTotal, BorderLayout.SOUTH);
        setContentPane(panel);
        setSize(1280, 500);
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

    /** Muestra los últimos registros y limpia la búsqueda anterior. */
    public void refresh() {
        registros = new ArrayList<>();
        completo = false;
        tBuscar.setText("");
        var pagina = new HistoricoInventario().list(1, MAX_VISIBLES);
        totalRegistros = pagina.getTotal();
        registros = registros(pagina.getData());
        completo = registros.size() >= totalRegistros;
        filtrar();
    }

    private static List<Registro> registros(List<Map<String, Object>> datos) {
        Map<Integer, Map<String, Object>> proveedores = porId(new Proveedores().list(1, 500).getData());
        Map<Integer, Map<String, Object>> productos = porId(new Productos().list(1, 50000).getData());
        List<Registro> lista = new ArrayList<>();
        for (Map<String, Object> registro : datos) {
            Object codigo = campo(productos, registro.get("producto_id"), "codigo");
            Object producto = campo(productos, registro.get("producto_id"), "nombre");
            Object pedido = registro.get("numero_pedido");
            lista.add(new Registro(new Object[]{
                registro.get("fecha"),
                codigo,
                producto,
                campo(proveedores, registro.get("proveedor_id"), "nombre"),
                pedido,
                Util.parseFecha(Util.formatFecha(registro.get("fecha_pedido"))),
                numero(registro.get("stock_actual")),
                numero(registro.get("nuevo_stock")),
                textoAccion(registro.get("accion")),
                registro.get("user")
            }, normalizar((pedido == null ? "" : pedido) + "\n" + codigo + "\n" + producto)));
        }
        return lista;
    }

    /** Muestra los registros que contienen todas las palabras escritas. */
    private void filtrar() {
        String texto = normalizar(tBuscar.getText()).trim();
        if (!texto.isEmpty() && !completo) {
            cargarTodo();
            return;
        }
        String[] palabras = texto.split("\\s+");
        int coincidencias = 0;
        modelo.setRowCount(0);
        for (Registro r : registros) {
            boolean coincide = true;
            for (String palabra : palabras) {
                coincide &= r.busqueda().contains(palabra);
            }
            if (coincide && ++coincidencias <= MAX_VISIBLES) {
                modelo.addRow(r.fila());
            }
        }
        if (texto.isEmpty()) {
            lTotal.setText(totalRegistros == 0 ? "No hay registros en el historial."
                    : totalRegistros > MAX_VISIBLES ? "Últimos " + MAX_VISIBLES + " de " + totalRegistros
                            + " registros. Use el buscador para encontrar los demás."
                    : totalRegistros + " registros");
        } else {
            lTotal.setText(coincidencias == 0 ? "Ningún registro coincide con la búsqueda."
                    : coincidencias + " de " + totalRegistros + " registros"
                            + (coincidencias > MAX_VISIBLES ? "; se muestran los últimos " + MAX_VISIBLES : ""));
        }
    }

    /** Carga el historial completo sin bloquear la ventana y repite la búsqueda. */
    private void cargarTodo() {
        lTotal.setText("Buscando...");
        if (cargando) {
            return;
        }
        cargando = true;
        List<Registro> alEmpezar = registros;
        new SwingWorker<List<Registro>, Void>() {
            @Override
            protected List<Registro> doInBackground() {
                return registros(new HistoricoInventario().list(1, MAX_BUSQUEDA).getData());
            }

            @Override
            protected void done() {
                cargando = false;
                try {
                    List<Registro> todos = get();
                    // Si mientras tanto se volvió a abrir, estos datos ya no son los actuales
                    if (registros == alEmpezar) {
                        registros = todos;
                        totalRegistros = todos.size();
                        completo = true;
                    }
                    filtrar();
                } catch (Exception e) {
                    MinistoreDesktop.log.err("No se pudo cargar el historial completo", e);
                    lTotal.setText("No se pudo buscar en el historial. Intente de nuevo.");
                }
            }
        }.execute();
    }

    public void showDialog() {
        refresh();
        tBuscar.requestFocusInWindow();
        setVisible(true);
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static Double numero(Object value) {
        return value == null ? null : ((Number) value).doubleValue();
    }

    private static Map<Integer, Map<String, Object>> porId(List<Map<String, Object>> filas) {
        Map<Integer, Map<String, Object>> r = new HashMap<>();
        for (Map<String, Object> fila : filas) {
            r.put(((Number) fila.get("id")).intValue(), fila);
        }
        return r;
    }

    private static String campo(Map<Integer, Map<String, Object>> filas, Object id, String campo) {
        Map<String, Object> fila = id == null ? null : filas.get(((Number) id).intValue());
        return fila == null || fila.get(campo) == null ? "" : fila.get(campo).toString();
    }
}
