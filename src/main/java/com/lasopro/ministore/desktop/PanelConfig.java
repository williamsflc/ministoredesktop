package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.Config;
import com.lasopro.ministore.db.FelDocumentos;
import com.lasopro.ministore.fel.FelConfig;
import com.lasopro.ministore.fel.FelServicio;
import com.lasopro.ministore.util.Resources;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 *
 * @author williams
 */
public class PanelConfig extends javax.swing.JPanel implements PanelInterface {

    private static final String KEY_APP_NAME = "app.name";
    private static final String KEY_APP_LOGO = "app.logo";
    private static final String KEY_APP_CURRENCY = "app.currency";
    private static final String KEY_PAYMENT_METHOD = "app.payment.method";
    private static final String KEY_PRODUCT_PREFIX = "app.product.code.prefix";
    private static final String KEY_PRODUCT_STARTS = "app.product.code.starts";
    private static final String KEY_DESC_VENTA_TOTAL = "desc.x.venta.total";
    private static final String KEY_DESC_VENTA_PROD = "desc.x.venta.y.prod";
    private static final String KEY_INVOICE_HEADER = "app.invoice.header";
    private static final String KEY_INVOICE_FOOTER = "app.invoice.footer";
    private static final String KEY_UI_FONT_SIZE = "app.ui.font.size";
    private static final String KEY_PRINT_FONT_SIZE = "app.print.font.size";
    private static final String KEY_RUTA_IMAGEN_PRODUCTO = "app.ruta.imagen.producto";

    private Config db;
    private JFileChooser fileChooser;

    private JTextField tAppName;
    private JTextField tAppLogo;
    private JTextField tAppCurrency;
    private JTextField tPaymentMethod;
    private JTextField tProductPrefix;
    private JTextField tProductStarts;
    private JComboBox<String> cbDescVentaTotal;
    private JComboBox<String> cbDescVentaProd;
    private JTextArea tInvoiceHeader;
    private JTextArea tInvoiceFooter;
    private JTextField tUiFontSize;
    private JTextField tPrintFontSize;
    private JTextField tRutaImagenProducto;
    private JComboBox<String> cbFelEmision;
    private JComboBox<String> cbFelAmbiente;
    private JTextField tFelNit;
    private JTextField tFelEstablecimiento;
    private JPasswordField tFelTokenPruebas;
    private JPasswordField tFelTokenProduccion;
    private JPasswordField tFelTokenFel;

    public PanelConfig() {
        initComponents();
        db = new Config();
        refresh();
    }

    @Override
    public final void refresh() {
        MinistoreDesktop.runInThread("Actualizando configuración...", () -> {
            _refresh();
        });
    }

    public void _refresh() {
        Map<String, String> config = db.listAsMap();
        tAppName.setText(config.getOrDefault(KEY_APP_NAME, ""));
        tAppLogo.setText(config.getOrDefault(KEY_APP_LOGO, ""));
        tAppCurrency.setText(config.getOrDefault(KEY_APP_CURRENCY, ""));
        tPaymentMethod.setText(config.getOrDefault(KEY_PAYMENT_METHOD, "CASH"));
        tProductPrefix.setText(config.getOrDefault(KEY_PRODUCT_PREFIX, ""));
        tProductStarts.setText(config.getOrDefault(KEY_PRODUCT_STARTS, ""));
        cbDescVentaTotal.setSelectedItem(normalizarEstado(config.get(KEY_DESC_VENTA_TOTAL)));
        cbDescVentaProd.setSelectedItem(normalizarEstado(config.get(KEY_DESC_VENTA_PROD)));
        tInvoiceHeader.setText(config.getOrDefault(KEY_INVOICE_HEADER, ""));
        tInvoiceFooter.setText(config.getOrDefault(KEY_INVOICE_FOOTER, ""));
        tUiFontSize.setText(config.getOrDefault(KEY_UI_FONT_SIZE, "13"));
        tPrintFontSize.setText(config.getOrDefault(KEY_PRINT_FONT_SIZE, ""));
        tRutaImagenProducto.setText(config.getOrDefault(KEY_RUTA_IMAGEN_PRODUCTO, ""));
        cbFelEmision.setSelectedItem("Habilitado".equalsIgnoreCase(config.get(FelConfig.KEY_EMISION)) ? "Habilitado" : "Inhabilitado");
        cbFelAmbiente.setSelectedIndex(FelConfig.PRODUCCION.equals(config.get(FelConfig.KEY_AMBIENTE)) ? 1 : 0);
        tFelNit.setText(config.getOrDefault(FelConfig.KEY_NIT, ""));
        tFelEstablecimiento.setText(config.getOrDefault(FelConfig.KEY_ESTABLECIMIENTO, "1"));
        mostrarTokens();
    }

    /** Los tokens guardados nunca se muestran; solo se indica si existen. */
    private void mostrarTokens() {
        for (Map.Entry<String, JPasswordField> e : camposToken().entrySet()) {
            e.getValue().setText("");
            Estilos.ayuda(e.getValue(), FelConfig.hayToken(e.getKey()) ? "Guardado. Escriba uno nuevo para reemplazarlo"
                    : e.getKey().equals(FelConfig.KEY_TOKEN_FEL) ? "Solo si el servicio se lo asignó" : "Sin configurar");
            e.getValue().repaint();
        }
    }

    private Map<String, JPasswordField> camposToken() {
        return Map.of(FelConfig.KEY_TOKEN_PRUEBAS, tFelTokenPruebas,
                FelConfig.KEY_TOKEN_PRODUCCION, tFelTokenProduccion,
                FelConfig.KEY_TOKEN_FEL, tFelTokenFel);
    }

    private boolean emisionFel() {
        return "Habilitado".equals(cbFelEmision.getSelectedItem());
    }

    /** Prueba lo que está guardado, sin emitir ninguna factura. */
    private void probarFel() {
        for (JPasswordField t : camposToken().values()) {
            if (t.getPassword().length > 0) {
                JOptionPane.showMessageDialog(this, "Guarde la configuración antes de probar la conexión.",
                        "Probar conexión", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
        }
        DialogFel.enSegundoPlano(this, "Probando conexión...", () -> FelServicio.probarConexion(FelConfig.actual()),
                r -> JOptionPane.showMessageDialog(this, r, "Probar conexión", JOptionPane.INFORMATION_MESSAGE));
    }

    /** @return false si se decidió no pasar a producción */
    private boolean confirmarProduccion() {
        boolean cambia = emisionFel() && cbFelAmbiente.getSelectedIndex() == 1
                && !(FelConfig.emisionHabilitada() && FelConfig.PRODUCCION.equals(FelConfig.ambienteActual()));
        return !cambia || JOptionPane.showConfirmDialog(this,
                "En producción, cada FEL que genere será una factura real ante la SAT.\n¿Desea continuar?",
                "Pasar a producción", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void guardarFel() {
        if (emisionFel()) {
            new FelDocumentos().prepararBase();
        }
        Map<String, String> valores = new HashMap<>();
        valores.put(FelConfig.KEY_EMISION, (String) cbFelEmision.getSelectedItem());
        valores.put(FelConfig.KEY_AMBIENTE, cbFelAmbiente.getSelectedIndex() == 1 ? FelConfig.PRODUCCION : FelConfig.PRUEBAS);
        valores.put(FelConfig.KEY_NIT, com.lasopro.ministore.util.Util.normalizarDocumento(tFelNit.getText()));
        valores.put(FelConfig.KEY_ESTABLECIMIENTO, tFelEstablecimiento.getText().trim());
        Map<String, String> tokens = new HashMap<>();
        camposToken().forEach((clave, campo) -> tokens.put(clave, new String(campo.getPassword())));
        FelConfig.guardar(valores, tokens);
        mostrarTokens();
    }

    private String normalizarEstado(String value) {
        if (value != null && value.equalsIgnoreCase("Inhabilitado")) {
            return "Inhabilitado";
        }
        return "Habilitado";
    }

    private void seleccionarLogo() {
        if (fileChooser == null) {
            fileChooser = new JFileChooser();
            fileChooser.setFileFilter(new FileNameExtensionFilter("Imágenes", "png", "jpg", "jpeg", "gif", "bmp"));
        }
        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File selected = fileChooser.getSelectedFile();
            if (selected != null) {
                tAppLogo.setText(selected.getPath());
            }
        }
    }

    private void guardar() {
        StringBuilder errors = new StringBuilder();

        if (tAppName.getText().isBlank()) {
            errors.append(" - El nombre de la aplicación es obligatorio\n");
        }
        if (tAppLogo.getText().isBlank()) {
            errors.append(" - Debe indicar la ruta del logo\n");
        }
        if (tAppCurrency.getText().isBlank()) {
            errors.append(" - El prefijo de moneda es obligatorio\n");
        }
        if (tProductPrefix.getText().isBlank()) {
            errors.append(" - El prefijo de código de producto es obligatorio\n");
        }
        try {
            Integer.parseInt(tProductStarts.getText().trim());
        } catch (Exception e) {
            errors.append(" - El valor inicial de códigos debe ser numérico\n");
        }
        try {
            int size = Integer.parseInt(tUiFontSize.getText().trim());
            if (size <= 0) {
                errors.append(" - El tamaño de fuente de la interfaz debe ser mayor a cero\n");
            }
        } catch (Exception e) {
            errors.append(" - El tamaño de fuente de la interfaz debe ser un valor numérico\n");
        }
        try {
            int size = Integer.parseInt(tPrintFontSize.getText().trim());
            if (size <= 0) {
                errors.append(" - El tamaño de fuente para impresión debe ser mayor a cero\n");
            }
        } catch (Exception e) {
            errors.append(" - El tamaño de fuente para impresión debe ser un valor numérico\n");
        }

        if (!tFelEstablecimiento.getText().trim().matches("\\d{1,6}")) {
            errors.append(" - El número de establecimiento de FEL debe ser numérico\n");
        }
        if (emisionFel()) {
            boolean produccion = cbFelAmbiente.getSelectedIndex() == 1;
            if (tFelNit.getText().isBlank()) {
                errors.append(" - Para habilitar FEL debe indicar el NIT del emisor\n");
            }
            if ((produccion ? tFelTokenProduccion : tFelTokenPruebas).getPassword().length == 0
                    && !FelConfig.hayToken(produccion ? FelConfig.KEY_TOKEN_PRODUCCION : FelConfig.KEY_TOKEN_PRUEBAS)) {
                errors.append(" - Para habilitar FEL debe indicar el token de ").append(produccion ? "producción" : "pruebas").append("\n");
            }
        }

        if (!errors.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Errores de validación:\n\n" + errors, "Validación", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!confirmarProduccion()) {
            return;
        }

        try {
            Map<String, String> values = new HashMap<>();
            values.put(KEY_APP_NAME, tAppName.getText().trim());
            values.put(KEY_APP_LOGO, tAppLogo.getText().trim());
            values.put(KEY_APP_CURRENCY, tAppCurrency.getText().trim());
            values.put(KEY_PAYMENT_METHOD, tPaymentMethod.getText().trim());
            values.put(KEY_PRODUCT_PREFIX, tProductPrefix.getText().trim());
            values.put(KEY_PRODUCT_STARTS, tProductStarts.getText().trim());
            values.put(KEY_DESC_VENTA_TOTAL, (String) cbDescVentaTotal.getSelectedItem());
            values.put(KEY_DESC_VENTA_PROD, (String) cbDescVentaProd.getSelectedItem());
            values.put(KEY_INVOICE_HEADER, tInvoiceHeader.getText());
            values.put(KEY_INVOICE_FOOTER, tInvoiceFooter.getText());
            values.put(KEY_UI_FONT_SIZE, tUiFontSize.getText().trim());
            values.put(KEY_PRINT_FONT_SIZE, tPrintFontSize.getText().trim());
            values.put(KEY_RUTA_IMAGEN_PRODUCTO, tRutaImagenProducto.getText().trim());

            db.updateAll(values);
            Resources.reload();
            guardarFel();
            MinistoreDesktop.getMainFrame().refreshAppConfig();
            JOptionPane.showMessageDialog(this, "Configuración guardada correctamente", "Configuración", JOptionPane.INFORMATION_MESSAGE);
        } catch (Throwable err) {
            MinistoreDesktop.log.err("Error al guardar la configuración", err);
            JOptionPane.showMessageDialog(this, "Error al guardar la configuración: " + err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void initComponents() {
        setBackground(Estilos.FONDO);
        setLayout(new java.awt.BorderLayout());

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Estilos.FONDO);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;

        tAppName = new JTextField(40);
        tAppLogo = new JTextField(40);
        tAppCurrency = new JTextField(5);
        tPaymentMethod = new JTextField(10);
        tPaymentMethod.setText("CASH");
        tPaymentMethod.setEditable(false);
        tProductPrefix = new JTextField(20);
        tProductStarts = new JTextField(20);
        cbDescVentaTotal = new JComboBox<>(new String[]{"Habilitado", "Inhabilitado"});
        cbDescVentaProd = new JComboBox<>(new String[]{"Habilitado", "Inhabilitado"});
        tInvoiceHeader = new JTextArea(5, 40);
        tInvoiceHeader.setLineWrap(true);
        tInvoiceHeader.setWrapStyleWord(true);
        tInvoiceFooter = new JTextArea(2, 40);
        tInvoiceFooter.setLineWrap(true);
        tInvoiceFooter.setWrapStyleWord(true);
        tUiFontSize = new JTextField(10);
        tPrintFontSize = new JTextField(10);
        tRutaImagenProducto = new JTextField(40);
        tRutaImagenProducto.setToolTipText("Ruta web (http://dominio/imagenes/) o carpeta local (C:/imagenes). Se buscará <ruta>/CODIGO.png, .jpg o .jpeg");

        JButton btLogo = new JButton("...");
        btLogo.setToolTipText("Seleccionar archivo");
        btLogo.addActionListener(e -> seleccionarLogo());

        JPanel logoPanel = new JPanel(new java.awt.BorderLayout(4, 0));
        logoPanel.setBackground(Estilos.FONDO);
        logoPanel.add(tAppLogo, java.awt.BorderLayout.CENTER);
        logoPanel.add(btLogo, java.awt.BorderLayout.EAST);

        int row = 0;
        addField(form, gbc, row++, "Nombre de la aplicación:", tAppName);
        addField(form, gbc, row++, "Logo (Seleccione un archivo):", logoPanel);
        addField(form, gbc, row++, "Prefijo de moneda:", tAppCurrency);
        addField(form, gbc, row++, "Método de pago:", tPaymentMethod);
        addField(form, gbc, row++, "Prefijo para códigos de nuevos productos:", tProductPrefix);
        addField(form, gbc, row++, "Valor inicial para códigos de nuevos productos:", tProductStarts);
        addField(form, gbc, row++, "Descuento sobre venta total:", cbDescVentaTotal);
        addField(form, gbc, row++, "Descuento sobre producto por venta:", cbDescVentaProd);
        addField(form, gbc, row++, "Encabezado de comprobante:", new JScrollPane(tInvoiceHeader));
        addField(form, gbc, row++, "Pie de comprobante:", new JScrollPane(tInvoiceFooter));
        addField(form, gbc, row++, "Tamaño de fuente de la interfaz:", tUiFontSize);
        addField(form, gbc, row++, "Tamaño de fuente para impresión:", tPrintFontSize);
        addField(form, gbc, row++, "Ruta de imágenes de productos:", tRutaImagenProducto);

        cbFelEmision = new JComboBox<>(new String[]{"Habilitado", "Inhabilitado"});
        cbFelEmision.setToolTipText("Al inhabilitarlo no se generan FEL nuevas; las emitidas se pueden consultar y anular");
        cbFelAmbiente = new JComboBox<>(new String[]{"Pruebas (sin validez fiscal)", "Producción"});
        tFelNit = new JTextField(20);
        tFelEstablecimiento = new JTextField(10);
        tFelTokenPruebas = new JPasswordField(40);
        tFelTokenProduccion = new JPasswordField(40);
        tFelTokenFel = new JPasswordField(40);
        JButton btProbarFel = new JButton("Probar conexión");
        btProbarFel.addActionListener(e -> probarFel());
        JLabel tituloFel = new JLabel("Factura electrónica (FEL)");
        Estilos.estilo(tituloFel, "font:bold +2");
        tituloFel.setForeground(Estilos.PRIMARIO_OSCURO);
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(22, 8, 6, 8);
        form.add(tituloFel, gbc);
        gbc.gridwidth = 1;
        gbc.insets = new Insets(6, 8, 6, 8);
        addField(form, gbc, row++, "Generar FEL:", cbFelEmision);
        addField(form, gbc, row++, "Ambiente:", cbFelAmbiente);
        addField(form, gbc, row++, "NIT del emisor:", tFelNit);
        addField(form, gbc, row++, "Número de establecimiento:", tFelEstablecimiento);
        addField(form, gbc, row++, "Token de pruebas:", tFelTokenPruebas);
        addField(form, gbc, row++, "Token de producción:", tFelTokenProduccion);
        addField(form, gbc, row++, "token_fel (opcional):", tFelTokenFel);
        addField(form, gbc, row++, "", Estilos.barra(btProbarFel, null));

        gbc.gridx = 1;
        gbc.gridy = row;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.EAST;
        JButton btGuardar = new JButton("Guardar configuración");
        Estilos.principal(btGuardar);
        btGuardar.addActionListener(e -> guardar());
        form.add(btGuardar, gbc);

        
        JPanel container = new JPanel();
        container.setLayout(new GridBagLayout());
        form.setMaximumSize(new Dimension(600,5000));
        container.add(form);
        JScrollPane scroll = new JScrollPane(container);
        scroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
        scroll.getViewport().setBackground(Estilos.FONDO);
        add(scroll, java.awt.BorderLayout.CENTER);
    }

    private void addField(JPanel form, GridBagConstraints gbc, int row, String label, java.awt.Component field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 100;
        form.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        form.add(field, gbc);
    }
    
    @Override
    public String name() {
        return "config";
    }
}
