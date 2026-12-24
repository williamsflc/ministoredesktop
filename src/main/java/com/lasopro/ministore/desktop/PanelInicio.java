package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.Productos;
import com.lasopro.ministore.db.Ventas;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/** Resumen del día para el administrador: ventas de hoy y productos que requieren atención. */
class PanelInicio extends JPanel implements PanelInterface {

    /** Tarjeta con un dato grande; al hacer clic abre la pantalla relacionada. */
    private static final class Tarjeta extends JPanel {
        private final JLabel valor = new JLabel("…");
        private final JLabel detalle = new JLabel(" ");

        Tarjeta(String titulo, Runnable alAbrir) {
            super(new BorderLayout(0, 2));
            setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            Estilos.estilo(this, "arc:12");
            Estilos.estilo(valor, "font:bold +13");
            add(new JLabel(titulo), BorderLayout.NORTH);
            add(valor, BorderLayout.CENTER);
            add(detalle, BorderLayout.SOUTH);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    alAbrir.run();
                }
            });
        }

        void mostrar(String texto, String nota, Estilos.Tono tono) {
            valor.setText(texto);
            valor.setForeground(tono.texto);
            detalle.setText(nota);
            detalle.setForeground(tono.texto);
            setBackground(tono.fondo);
        }
    }

    private final Tarjeta ventas = new Tarjeta("Ventas de hoy", () -> abrir("ventas"));
    private final Tarjeta stock = new Tarjeta("Stock bajo o agotado", () -> verInventario(PanelInventory.Alerta.STOCK_BAJO));
    private final Tarjeta porVencer = new Tarjeta("Por vencer (6 meses)", () -> verInventario(PanelInventory.Alerta.POR_VENCER));
    private final Tarjeta vencidos = new Tarjeta("Vencidos", () -> verInventario(PanelInventory.Alerta.VENCIDOS));
    private final Lista listaStock = new Lista("Stock bajo o agotado", "Stock", "Mínimo");
    private final Lista listaVencimiento = new Lista("Vencidos y por vencer", "Stock", "Vencimiento");

    PanelInicio() {
        super(new BorderLayout(0, Estilos.MARGEN));
        setBackground(Estilos.FONDO);
        setBorder(BorderFactory.createEmptyBorder(Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN));

        JLabel titulo = new JLabel("Resumen de hoy");
        Estilos.estilo(titulo, "font:bold +5");
        JButton nuevaVenta = new JButton("Nueva venta");
        Estilos.principal(nuevaVenta);
        nuevaVenta.addActionListener(e -> {
            abrir("ventas");
            if (MinistoreDesktop.getMainFrame().getPanel("ventas") instanceof PanelVentas p) {
                p.nuevaVenta();
            }
        });

        JPanel tarjetas = new JPanel(new GridLayout(1, 4, Estilos.MARGEN, 0));
        tarjetas.setOpaque(false);
        for (Tarjeta t : new Tarjeta[]{ventas, stock, porVencer, vencidos}) {
            t.mostrar("…", " ", Estilos.Tono.NEUTRO);
            tarjetas.add(t);
        }

        listaStock.tabla.getColumnModel().getColumn(2).setCellRenderer(new Estilos.CeldaEtiqueta(SwingConstants.RIGHT,
                (e, v) -> e.mostrar(Estilos.numero(v[0]),
                        PanelInventory.tonoStock(listaStock.productos.get((Integer) v[1])))));
        listaStock.tabla.getColumnModel().getColumn(3).setCellRenderer(new Estilos.CeldaNumero());
        listaVencimiento.tabla.getColumnModel().getColumn(2).setCellRenderer(new Estilos.CeldaNumero());
        listaVencimiento.tabla.getColumnModel().getColumn(3).setCellRenderer(new Estilos.CeldaEtiqueta(SwingConstants.LEFT,
                (e, v) -> e.mostrar(Util.formatFecha(v[0]), PanelInventory.tonoVencimiento(v[0]))));

        JPanel listas = new JPanel(new GridLayout(1, 2, Estilos.MARGEN * 2, 0));
        listas.setOpaque(false);
        listas.add(listaStock);
        listas.add(listaVencimiento);

        JPanel norte = new JPanel(new BorderLayout(0, Estilos.MARGEN));
        norte.setOpaque(false);
        norte.add(Estilos.barra(titulo, null, nuevaVenta), BorderLayout.NORTH);
        norte.add(tarjetas, BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);
        add(listas, BorderLayout.CENTER);
    }

    /** Tabla de productos que se editan con doble clic o Enter. */
    private final class Lista extends JPanel {
        private List<Map<String, Object>> productos = new ArrayList<>();
        private final DefaultTableModel modelo;
        private final JTable tabla;
        private final String[] campos;

        Lista(String titulo, String columna3, String columna4) {
            super(new BorderLayout(0, 6));
            setOpaque(false);
            campos = new String[]{"codigo", "nombre", "stock",
                "Mínimo".equals(columna4) ? "min_stock" : "fecha_vencimiento"};
            modelo = new DefaultTableModel(new Object[]{"Código", "Nombre", columna3, columna4}, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            tabla = new JTable(modelo);
            Estilos.tabla(tabla);
            Estilos.anchos(tabla, 80, 260, 65, 105);
            tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            tabla.setToolTipText("Doble clic para abrir el producto");
            tabla.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        editar();
                    }
                }
            });
            tabla.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "editarProducto");
            tabla.getActionMap().put("editarProducto", new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    editar();
                }
            });
            JLabel l = new JLabel(titulo);
            Estilos.estilo(l, "font:bold +1");
            l.setForeground(Estilos.PRIMARIO_OSCURO);
            add(l, BorderLayout.NORTH);
            add(new JScrollPane(tabla), BorderLayout.CENTER);
        }

        void mostrar(List<Map<String, Object>> datos) {
            modelo.setRowCount(0);
            productos = datos;
            for (Map<String, Object> p : datos) {
                Object[] fila = new Object[campos.length];
                for (int i = 0; i < campos.length; i++) {
                    fila[i] = p.get(campos[i]);
                }
                modelo.addRow(fila);
            }
        }

        private void editar() {
            int fila = tabla.getSelectedRow();
            if (fila >= 0) {
                int res = DialogProducto.getInst().showEditDialog(((Number) productos.get(fila).get("id")).intValue());
                if (res != DialogProducto.CANCELED) {
                    refresh();
                }
            }
        }
    }

    private static void abrir(String panel) {
        MinistoreDesktop.getMainFrame().displayPanel(panel);
    }

    private static void verInventario(PanelInventory.Alerta alerta) {
        abrir("inventario");
        if (MinistoreDesktop.getMainFrame().getPanel("inventario") instanceof PanelInventory p) {
            p.mostrarAlerta(alerta);
        }
    }

    @Override
    public String name() {
        return "inicio";
    }

    @Override
    public void refresh() {
        MinistoreDesktop.runInThread("Actualizando resumen...", this::_refresh);
    }

    private void _refresh() {
        java.sql.Date hoy = new java.sql.Date(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        double vendido = 0;
        int cantidad = 0;
        for (Map<String, Object> v : new Ventas().listByDate(hoy)) {
            if ("Finalizada".equalsIgnoreCase(String.valueOf(v.get("estado")))) {
                vendido += numero(v.get("total")) - numero(v.get("descuento"));
                cantidad++;
            }
        }
        List<Map<String, Object>> bajos = new ArrayList<>();
        List<Map<String, Object>> vencimientos = new ArrayList<>();
        int yaVencidos = 0;
        int agotados = 0;
        for (Map<String, Object> p : new Productos().listActiveOnly(1, 10000000).getData()) {
            if (PanelInventory.Alerta.STOCK_BAJO.incluye(p)) {
                bajos.add(p);
                agotados += numero(p.get("stock")) <= 0 ? 1 : 0;
            }
            if (PanelInventory.Alerta.VENCIDOS.incluye(p)) {
                vencimientos.add(p);
                yaVencidos++;
            } else if (PanelInventory.Alerta.POR_VENCER.incluye(p)) {
                vencimientos.add(p);
            }
        }
        bajos.sort(Comparator.comparingDouble(p -> numero(p.get("stock"))));
        vencimientos.sort(Comparator.comparing(p -> Util.parseFecha(Util.formatFecha(p.get("fecha_vencimiento")))));

        String monto = Util.formatoMonto(vendido);
        String notaVentas = cantidad == 1 ? "1 venta finalizada" : cantidad + " ventas finalizadas";
        String notaStock = agotados == 1 ? "1 agotado" : agotados + " agotados";
        int proximos = vencimientos.size() - yaVencidos;
        int pasados = yaVencidos;
        SwingUtilities.invokeLater(() -> {
            ventas.mostrar(monto, notaVentas, Estilos.Tono.INFO);
            stock.mostrar(String.valueOf(bajos.size()), notaStock,
                    bajos.isEmpty() ? Estilos.Tono.EXITO : Estilos.Tono.ALERTA);
            porVencer.mostrar(String.valueOf(proximos), "productos activos",
                    proximos == 0 ? Estilos.Tono.EXITO : Estilos.Tono.ALERTA);
            vencidos.mostrar(String.valueOf(pasados), "productos activos",
                    pasados == 0 ? Estilos.Tono.EXITO : Estilos.Tono.PELIGRO);
            listaStock.mostrar(bajos);
            listaVencimiento.mostrar(vencimientos);
        });
    }

    private static double numero(Object v) {
        return v instanceof Number n ? n.doubleValue() : 0;
    }
}
