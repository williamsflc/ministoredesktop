package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.FelDocumentos;
import com.lasopro.ministore.fel.FelConfig;
import com.lasopro.ministore.fel.FelException;
import com.lasopro.ministore.fel.FelServicio;
import com.lasopro.ministore.fel.FelXml;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** Datos del cliente para generar una FEL, y consulta de una FEL ya emitida. */
final class DialogFel extends JDialog {

    private final JTextField tDocumento = new JTextField(20);
    private final JTextField tNombre = new JTextField(20);
    private final JTextField tDireccion = new JTextField(20);
    private final JTextField tCorreo = new JTextField(20);
    private final JButton btConsultar = new JButton("Consultar");
    private final JButton btGenerar = new JButton("Generar FEL");
    private final BigDecimal total;
    private FelServicio.Receptor receptor;

    private DialogFel(Map<String, Object> venta) {
        super(MinistoreDesktop.getMainFrame(), "Generar FEL", true);
        total = BigDecimal.valueOf(((Number) venta.get("total_a_pagar")).doubleValue());
        boolean pruebas = FelConfig.PRUEBAS.equals(FelConfig.ambienteActual());

        String documento = Util.normalizarDocumento(texto(venta.get("factura_nit")));
        tDocumento.setText(documento.isEmpty() ? "CF" : documento);
        tNombre.setText(texto(venta.get("factura_nombre")));
        tNombre.setEditable(false);
        tNombre.setFocusable(false);
        tNombre.setToolTipText("La factura siempre sale con el nombre registrado en la SAT");
        String direccion = texto(venta.get("factura_direccion"));
        tDireccion.setText(direccion.isBlank() ? "Ciudad" : direccion);
        tCorreo.setText(texto(venta.get("factura_email")));

        JLabel titulo = new JLabel("Generar FEL de la venta " + venta.get("id"));
        Estilos.estilo(titulo, "font:bold +4");
        JLabel ambiente = new JLabel(pruebas ? "PRUEBAS: sin validez fiscal" : "PRODUCCIÓN: se emitirá una factura real");
        Estilos.estilo(ambiente, "font:bold");
        ambiente.setForeground(pruebas ? Estilos.ALERTA : Estilos.PELIGRO);
        LocalDate fecha = FelServicio.fechaFactura((Date) venta.get("fecha"));
        JLabel monto = new JLabel(Util.formatoMonto(total));
        Estilos.estilo(monto, "font:bold +4");

        JPanel documentoYBoton = new JPanel(new BorderLayout(8, 0));
        documentoYBoton.setOpaque(false);
        documentoYBoton.add(tDocumento, BorderLayout.CENTER);
        documentoYBoton.add(btConsultar, BorderLayout.EAST);
        btConsultar.setToolTipText("Buscar en la SAT el nombre de este NIT o CUI");
        JButton btCancelar = new JButton("Cancelar");
        Estilos.principal(btGenerar);

        JPanel p = new JPanel();
        p.setBackground(Estilos.FONDO);
        p.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        Estilos.formulario(p,
                Estilos.fila(titulo),
                Estilos.fila(ambiente),
                Estilos.fila(new JLabel("Total:"), monto),
                Estilos.fila(new JLabel("Fecha de la factura:"), new JLabel(Util.formatFecha(fecha))),
                Estilos.fila(new JLabel("NIT, CUI (DPI) o CF:"), documentoYBoton),
                Estilos.fila(new JLabel("Nombre:"), tNombre),
                Estilos.fila(new JLabel("Dirección:"), tDireccion),
                Estilos.fila(new JLabel("Correo (opcional):"), tCorreo),
                Estilos.fila(Estilos.barra(null, btCancelar, btGenerar)));
        setContentPane(p);

        btCancelar.addActionListener(e -> dispose());
        btGenerar.addActionListener(e -> aceptar());
        btConsultar.addActionListener(e -> consultarNombre());
        tDocumento.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void cambio() {
                boolean cf = "CF".equals(Util.normalizarDocumento(tDocumento.getText()));
                tNombre.setText(cf ? "Consumidor final" : "");
                Estilos.marcarValido(tDocumento, true);
            }

            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                cambio();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                cambio();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
            }
        });
        getRootPane().setDefaultButton(btGenerar);
        getRootPane().registerKeyboardAction(e -> dispose(), javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setLocationRelativeTo(getOwner());
    }

    /** @return los datos confirmados, o null si se canceló */
    static FelServicio.Receptor pedirReceptor(Map<String, Object> venta) {
        DialogFel d = new DialogFel(venta);
        d.setVisible(true);
        return d.receptor;
    }

    private boolean documentoValido() {
        try {
            String doc = Util.normalizarDocumento(tDocumento.getText());
            if (!Util.validarDocumento(doc)) {
                throw new FelException("Ingrese un NIT válido, un CUI (DPI) de 13 dígitos o CF.");
            }
            FelServicio.validarReceptor(doc, total);
            return true;
        } catch (FelException e) {
            Estilos.marcarValido(tDocumento, false);
            JOptionPane.showMessageDialog(this, e.getMessage(), "Revise los datos del cliente", JOptionPane.WARNING_MESSAGE);
            tDocumento.requestFocus();
            return false;
        }
    }

    private void aceptar() {
        if (documentoValido()) {
            receptor = new FelServicio.Receptor(Util.normalizarDocumento(tDocumento.getText()), tDireccion.getText(), tCorreo.getText());
            dispose();
        }
    }

    private void consultarNombre() {
        String doc = Util.normalizarDocumento(tDocumento.getText());
        if ("CF".equals(doc) || !documentoValido()) {
            return;
        }
        btConsultar.setEnabled(false);
        new Thread(() -> {
            String nombre = "";
            String error = null;
            try {
                nombre = FelServicio.nombreReceptor(doc);
            } catch (RuntimeException e) {
                error = e.getMessage();
            }
            String n = nombre;
            String err = error;
            SwingUtilities.invokeLater(() -> {
                btConsultar.setEnabled(true);
                if (!isShowing()) {
                    return;
                }
                if (err != null) {
                    JOptionPane.showMessageDialog(this, err, "Consultar nombre", JOptionPane.WARNING_MESSAGE);
                } else if (doc.equals(Util.normalizarDocumento(tDocumento.getText()))) {
                    tNombre.setText(n);
                }
            });
        }, "fel-nombre").start();
    }

    // ------------------------------------------------------------------
    // FEL emitida
    // ------------------------------------------------------------------

    static void mostrar(Component padre, Map<String, Object> doc) {
        StringBuilder s = new StringBuilder();
        linea(s, "Estado", nombreEstado(texto(doc.get("estado"))));
        linea(s, "Ambiente", FelConfig.PRUEBAS.equals(doc.get("ambiente")) ? "Pruebas, sin validez fiscal" : "Producción");
        linea(s, "Autorización", doc.get("numero_autorizacion"));
        linea(s, "Serie", doc.get("serie"));
        linea(s, "Número", doc.get("numero"));
        linea(s, "Emisión", fecha(doc.get("fecha_emision")));
        linea(s, "Certificación", fecha(doc.get("fecha_certificacion")));
        linea(s, "Cliente", texto(doc.get("id_receptor")) + "  " + texto(doc.get("nombre_receptor")));
        linea(s, "Total", Util.formatoMonto((Number) doc.get("total")));
        linea(s, "Anulación", fecha(doc.get("fecha_anulacion")));
        linea(s, "Motivo", doc.get("motivo_anulacion"));
        linea(s, "Aviso", doc.get("ultimo_error"));
        JTextArea t = new JTextArea(s.toString().trim());
        t.setEditable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setColumns(52);
        t.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        String[] opciones = {"Abrir PDF", "Guardar XML", "Cerrar"};
        int r = JOptionPane.showOptionDialog(padre, t, "Factura electrónica (FEL)", JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, opciones, opciones[0]);
        if (r == 0) {
            enSegundoPlano(padre, "Descargando PDF...", () -> {
                Path archivo = Files.createTempFile("FEL-" + doc.get("numero_autorizacion") + "-", ".pdf");
                archivo.toFile().deleteOnExit();
                Files.write(archivo, new FelServicio().descargarPdf(doc));
                return archivo;
            }, archivo -> abrir(padre, archivo));
        } else if (r == 1) {
            guardarXml(padre, doc);
        }
    }

    private static void abrir(Component padre, Path archivo) {
        try {
            Desktop.getDesktop().open(archivo.toFile());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(padre, "No se encontró un programa para abrir el PDF:\n" + archivo,
                    "Abrir PDF", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static void guardarXml(Component padre, Map<String, Object> doc) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(doc.get("numero_autorizacion") + ".xml"));
        if (fc.showSaveDialog(padre) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path destino = fc.getSelectedFile().toPath();
        if (Files.exists(destino) && JOptionPane.showConfirmDialog(padre, "El archivo ya existe. ¿Desea reemplazarlo?",
                "Guardar XML", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        enSegundoPlano(padre, "Guardando XML...", () -> {
            String xml = texto(doc.get("xml"));
            try {
                new FelXml(xml);
            } catch (IllegalArgumentException e) {
                xml = new FelServicio().recuperarXml(doc);
            }
            Files.writeString(destino, xml, StandardCharsets.UTF_8);
            return destino;
        }, d -> Aviso.info("XML guardado en " + d));
    }

    /** Ejecuta algo que usa la red mostrando un aviso de espera; los errores se muestran al usuario. */
    static <T> void enSegundoPlano(Component padre, String mensaje, Callable<T> tarea, Consumer<T> alTerminar) {
        enSegundoPlano(padre, mensaje, tarea, alTerminar, () -> { });
    }

    /** @param siFalla se ejecuta después de mostrar el error */
    static <T> void enSegundoPlano(Component padre, String mensaje, Callable<T> tarea, Consumer<T> alTerminar, Runnable siFalla) {
        MinistoreDesktop.runInThreadLock(mensaje, () -> {
            Runnable fin;
            try {
                T r = tarea.call();
                fin = () -> alTerminar.accept(r);
            } catch (Exception e) {
                MinistoreDesktop.log.err("FEL: " + e.getMessage(), e);
                String m = e.getMessage() == null ? e.toString() : e.getMessage();
                fin = () -> {
                    JTextArea t = new JTextArea(m);
                    t.setEditable(false);
                    t.setOpaque(false);
                    t.setLineWrap(true);
                    t.setWrapStyleWord(true);
                    t.setColumns(40);
                    t.setSize(t.getPreferredSize());
                    JOptionPane.showMessageDialog(padre, t, "Factura electrónica (FEL)", JOptionPane.WARNING_MESSAGE);
                    siFalla.run();
                };
            }
            Runnable f = fin;
            // Dos turnos: primero se cierra el aviso de espera
            SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(f));
        });
    }

    static String nombreEstado(String estado) {
        return switch (estado) {
            case FelDocumentos.EMITIDO -> "Emitida";
            case FelDocumentos.ANULADO -> "Anulada";
            case FelDocumentos.NO_EMITIDO -> "No emitida";
            case FelDocumentos.PENDIENTE -> "Sin confirmar";
            case FelDocumentos.ANULANDO -> "Anulación sin confirmar";
            default -> estado;
        };
    }

    private static void linea(StringBuilder s, String nombre, Object valor) {
        if (!texto(valor).isBlank()) {
            s.append(nombre).append(": ").append(texto(valor).trim()).append('\n');
        }
    }

    private static String fecha(Object v) {
        return v instanceof Date d ? Util.formatFechaHora(d) : "";
    }

    private static String texto(Object v) {
        return v == null ? "" : v.toString();
    }
}
