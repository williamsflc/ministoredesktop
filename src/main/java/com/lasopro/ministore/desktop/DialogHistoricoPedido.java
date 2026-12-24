package com.lasopro.ministore.desktop;

import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

/**
 *
 * @author williams
 */
public class DialogHistoricoPedido extends JDialog {

    private JComboBox<ComboBoxItem> cbProveedor;
    private JTextField tNumeroPedido;
    private JTextField tFechaPedido;
    private JLabel lStockActual;
    private JLabel lNuevoStock;
    private Map<String, Object> result;
    private Double stockActual;
    private Double nuevoStock;

    public DialogHistoricoPedido(java.awt.Frame parent) {
        super(parent, true);
        initComponents();
    }

    private void initComponents() {
        setTitle("Datos del pedido");
        setBackground(Estilos.FONDO);
        setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Estilos.FONDO);
        panel.setBorder(new EmptyBorder(16, 20, 8, 20));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        cbProveedor = new JComboBox<>();
        tNumeroPedido = new JTextField(20);
        tFechaPedido = new JTextField(20);
        tFechaPedido.setToolTipText("Opcional, formato dd/mm/aaaa");
        lStockActual = new JLabel("-");
        lNuevoStock = new JLabel("-");

        int row = 0;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        panel.add(new JLabel("Stock actual:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(lStockActual, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        panel.add(new JLabel("Nuevo stock:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(lNuevoStock, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        panel.add(new JLabel("Proveedor:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(cbProveedor, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        panel.add(new JLabel("Número de pedido:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(tNumeroPedido, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        panel.add(new JLabel("Fecha de pedido:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        panel.add(tFechaPedido, gbc);

        JPanel buttons = new JPanel();
        buttons.setBackground(Estilos.FONDO);
        JButton bAceptar = new JButton("Aceptar");
        JButton bCancelar = new JButton("Cancelar");
        buttons.setBorder(new EmptyBorder(0, 0, 8, 0));
        buttons.add(bCancelar);
        buttons.add(bAceptar);
        Estilos.principal(bAceptar);
        Estilos.ayuda(tFechaPedido, "dd/mm/aaaa (opcional)");
        SelectorFecha.instalar(tFechaPedido);
        cbProveedor.setRenderer(new Estilos.OpcionPendiente("Seleccionar proveedor..."));

        bAceptar.addActionListener(e -> aceptar());
        bCancelar.addActionListener(e -> cancelar());

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(panel, BorderLayout.CENTER);
        getContentPane().add(buttons, BorderLayout.SOUTH);
        pack();
        setLocationByPlatform(true);
    }
    

    public void fillProveedores(List<Map<String, Object>> proveedores) {
        cbProveedor.removeAllItems();
        proveedores.forEach(m -> cbProveedor.addItem(new ComboBoxItem(m.get("id"), m, (String) m.get("nombre"))));
    }

    private void aceptar() {
        if (cbProveedor.getSelectedItem() == null) {
            javax.swing.JOptionPane.showMessageDialog(this, "Debe seleccionar un proveedor", "Validación", javax.swing.JOptionPane.ERROR_MESSAGE);
            return;
        }
        LocalDate fechaPedido;
        try {
            fechaPedido = Util.parseFecha(tFechaPedido.getText());
        } catch (DateTimeParseException e) {
            javax.swing.JOptionPane.showMessageDialog(this, "La fecha de pedido debe ser una fecha válida con formato dd/mm/aaaa, o quedar vacía", "Validación", javax.swing.JOptionPane.ERROR_MESSAGE);
            return;
        }
        result = new HashMap<>();
        result.put("proveedor_id", ((ComboBoxItem) cbProveedor.getSelectedItem()).getId());
        result.put("numero_pedido", tNumeroPedido.getText());
        result.put("fecha_pedido", fechaPedido);
        result.put("stock_actual", stockActual);
        result.put("nuevo_stock", nuevoStock);
        setVisible(false);
    }

    private void cancelar() {
        result = null;
        setVisible(false);
    }

    public Map<String, Object> showDialog(Double stockActual, Double nuevoStock, Object proveedorId) {
        result = null;
        this.stockActual = stockActual;
        this.nuevoStock = nuevoStock;
        // Propone el proveedor del producto; si no está en la lista, queda sin selección.
        cbProveedor.setSelectedItem(null);
        if (proveedorId != null) {
            cbProveedor.setSelectedItem(new ComboBoxItem(proveedorId));
        }
        lStockActual.setText(formatStock(stockActual));
        lNuevoStock.setText(formatStock(nuevoStock));
        setVisible(true);
        return result;
    }

    static String formatStock(Double value) {
        if (value == null) {
            return "";
        }
        if (value == Math.floor(value)) {
            return String.valueOf(value.intValue());
        }
        return String.valueOf(value);
    }
}
