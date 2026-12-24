package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.FelDocumentos;
import com.lasopro.ministore.fel.FelConfig;
import com.lasopro.ministore.fel.FelServicio;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/** Facturas electrónicas generadas, con las que quedaron sin confirmar siempre incluidas. */
final class DialogFelLista extends JDialog {

    private static final String TODAS = "Todas";
    private static final String SIN_CONFIRMAR = "Sin confirmar";
    private final JComboBox<String> cbEstado = new JComboBox<>(new String[]{TODAS, SIN_CONFIRMAR, "Emitida", "No emitida", "Anulada"});
    private final JComboBox<String> cbDias = new JComboBox<>(new String[]{"Últimos 30 días", "Últimos 6 meses", "Último año"});
    private final JButton btVerificar = new JButton("Verificar sin confirmar");
    private final DefaultTableModel modelo = new DefaultTableModel(
            new String[]{"Fecha", "Venta", "Estado", "Ambiente", "NIT / CUI", "Cliente", "Total", "Autorización", "Detalle"}, 0) {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };
    private final JTable tabla = new JTable(modelo);
    private final LongConsumer abrirVenta;
    private List<Map<String, Object>> docs = new ArrayList<>();

    /** @param abrirVenta muestra la venta elegida en la pantalla de ventas */
    DialogFelLista(LongConsumer abrirVenta) {
        super(MinistoreDesktop.getMainFrame(), "Facturas electrónicas (FEL)", true);
        this.abrirVenta = abrirVenta;
        Estilos.tabla(tabla);
        tabla.getColumnModel().getColumn(0).setCellRenderer(new Estilos.CeldaFecha());
        tabla.getColumnModel().getColumn(6).setCellRenderer(new Estilos.CeldaNumero());
        Estilos.anchos(tabla, 145, 62, 135, 90, 125, 150, 75, 290, 170);

        JButton btAbrir = new JButton("Abrir venta");
        Estilos.principal(btAbrir);
        JButton btCerrar = new JButton("Cerrar");
        JPanel p = new JPanel(new BorderLayout(0, Estilos.MARGEN));
        p.setBackground(Estilos.FONDO);
        p.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        p.add(Estilos.barra(new JLabel("Estado:"), cbEstado, cbDias, null, btVerificar), BorderLayout.NORTH);
        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        p.add(Estilos.barra(null, btCerrar, btAbrir), BorderLayout.SOUTH);
        setContentPane(p);
        btVerificar.setToolTipText("Averigua si se emitieron o anularon. Nunca genera facturas nuevas.");

        cbEstado.addActionListener(e -> llenar());
        cbDias.addActionListener(e -> cargar());
        btVerificar.addActionListener(e -> verificar());
        btCerrar.addActionListener(e -> dispose());
        btAbrir.addActionListener(e -> abrir());
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    abrir();
                }
            }
        });
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        cargar();
        Dimension d = getOwner().getSize();
        setSize(Math.max(760, d.width - 120), Math.max(420, d.height - 160));
        setLocationRelativeTo(getOwner());
    }

    private void cargar() {
        LocalDate hoy = LocalDate.now();
        LocalDate desde = switch (cbDias.getSelectedIndex()) {
            case 1 -> hoy.minusMonths(6);
            case 2 -> hoy.minusYears(1);
            default -> hoy.minusDays(30);
        };
        try {
            docs = new FelDocumentos().listar(java.sql.Timestamp.valueOf(desde.atStartOfDay()));
        } catch (RuntimeException e) {
            MinistoreDesktop.log.err("No se pudieron cargar las FEL", e);
            JOptionPane.showMessageDialog(this, "No se pudieron cargar las facturas electrónicas.", "Error", JOptionPane.ERROR_MESSAGE);
        }
        llenar();
    }

    private static boolean sinConfirmar(Map<String, Object> d) {
        return FelDocumentos.PENDIENTE.equals(d.get("estado")) || FelDocumentos.ANULANDO.equals(d.get("estado"));
    }

    private void llenar() {
        String filtro = (String) cbEstado.getSelectedItem();
        modelo.setRowCount(0);
        for (Map<String, Object> d : docs) {
            String estado = DialogFel.nombreEstado(String.valueOf(d.get("estado")));
            if (TODAS.equals(filtro) || estado.equals(filtro) || SIN_CONFIRMAR.equals(filtro) && sinConfirmar(d)) {
                modelo.addRow(new Object[]{d.get("fecha_creacion"), d.get("venta_id"), estado,
                    FelConfig.PRUEBAS.equals(d.get("ambiente")) ? "Pruebas" : "Producción", d.get("id_receptor"),
                    d.get("nombre_receptor"), Util.formatDecimal((Number) d.get("total")), d.get("numero_autorizacion"), d.get("ultimo_error")});
            }
        }
        btVerificar.setEnabled(docs.stream().anyMatch(DialogFelLista::sinConfirmar));
    }

    private void abrir() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            JOptionPane.showMessageDialog(this, "Seleccione una factura de la lista.");
            return;
        }
        long venta = ((Number) modelo.getValueAt(fila, 1)).longValue();
        dispose();
        abrirVenta.accept(venta);
    }

    private void verificar() {
        List<Map<String, Object>> pendientes = docs.stream().filter(DialogFelLista::sinConfirmar).toList();
        DialogFel.enSegundoPlano(this, "Verificando facturas...", () -> {
            StringBuilder s = new StringBuilder();
            for (Map<String, Object> d : pendientes) {
                String r;
                try {
                    // La lista no trae lo que se envió, necesario para comparar
                    r = new FelServicio().verificar(new FelDocumentos().buscar(
                            ((Number) d.get("venta_id")).longValue(), String.valueOf(d.get("ambiente"))));
                } catch (RuntimeException e) {
                    MinistoreDesktop.log.err("No se pudo verificar la FEL de la venta " + d.get("venta_id"), e);
                    r = e.getMessage();
                }
                s.append("Venta ").append(d.get("venta_id")).append(": ").append(r).append('\n');
            }
            return s.toString();
        }, r -> {
            cargar();
            JOptionPane.showMessageDialog(this, r, "Resultado de la verificación", JOptionPane.INFORMATION_MESSAGE);
        });
    }
}
