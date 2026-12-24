package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.Categorias;
import com.lasopro.ministore.db.HistoricoInventario;
import com.lasopro.ministore.db.Productos;
import com.lasopro.ministore.db.Proveedores;
import com.lasopro.ministore.db.VentaDetalle;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;

/**
 *
 * @author williams
 */
public class DialogProducto extends javax.swing.JDialog {

    private final JLabel lTipo = new JLabel("Tipo:");
    /** Así se declara en la factura electrónica; solo aparece si la base ya tiene FEL. */
    private final javax.swing.JComboBox<String> cbTipo = new javax.swing.JComboBox<>(new String[]{"Bien", "Servicio"});

    
    private static DialogProducto me;
    
    private Productos db;
    private HistoricoInventario historicoDb;
    private VentaDetalle ventaDetalleDb;
    private DialogHistoricoPedido dialogHistoricoPedido;
    
    private Integer idProducto;
    private Double originalStock;
    private final DefaultTableModel cambiosStock = modeloLectura("Fecha", "Pedido", "Actual", "Nuevo");
    private final DefaultTableModel ventas = modeloLectura("Fecha", "Cantidad");
    private JPanel panelDerecho;
    private javax.swing.JButton btToggleHistorial;
    private boolean panelDerechoVisible;
    private JPanel panelImagen;
    private JLabel lImagen;
    private static final int IMAGEN_MAX_WIDTH = 220;
    private static final int IMAGEN_MAX_HEIGHT = 160;

    public static final int UPDATED=1;
    public static final int INSERTED=2;
    public static final int DELETED=3;
    public static final int CANCELED=4;


    private int result;


    /**
     * Creates new form PanelEditAddProducto
     * @param parent
     * @param modal
     */
    public DialogProducto(java.awt.Frame parent, boolean modal) {
        super(parent, modal);
        initComponents();
        aplicarEstilo();
        setupPanelesInfo();
        db = new Productos();
        historicoDb = new HistoricoInventario();
        ventaDetalleDb = new VentaDetalle();
        dialogHistoricoPedido = new DialogHistoricoPedido(parent);
    }
    
    
    public static DialogProducto getInst(){
        if(me == null){
            me = new DialogProducto(MinistoreDesktop.getMainFrame(), true);
            me.setTitle("Agregar / Modificar producto");
            me.setDefaultCloseOperation(JDialog.HIDE_ON_CLOSE);
            me.setLocationByPlatform(true);
            
        }
        return me;
    }
    

    public Integer getIdProducto(){
        return idProducto;
    }
    
    
    private void guardar(){
        
        Map<String,Object> info  = new HashMap<>();
        
        StringBuilder sb = new StringBuilder();
        
        if(tCodigo.getText().isBlank()){
            sb.append(" - El campo 'Código' no debe estar vacío\n");
        }
        
        if(tNombre.getText().isBlank()){
            sb.append(" - El campo 'Nombre' no debe estar vacío\n");
        }
        
        try {
            Double.parseDouble(tStock.getText());
        } catch (Exception e) {
            sb.append(" - El campo Stock debe ser un valor numérico\n");
        }
        
        try {
            Double.parseDouble(tStockMinimo.getText());
        } catch (Exception e) {
            sb.append(" - El campo Stock mínimo debe ser un valor numérico\n");
        }
        
        try {
            Double.parseDouble(tPrecioCompra.getText());
        } catch (Exception e) {
            sb.append(" - El campo 'Precio compra' debe ser un valor decimal\n");
        }
        
        try {
            Double.parseDouble(tPrecioVenta.getText());
        } catch (Exception e) {
            sb.append(" - El campo 'Precio venta' debe ser un valor decimal\n");
        }
        
        LocalDate fechaVencimiento = null;
        try {
            fechaVencimiento = Util.parseFecha(tFechaVencimiento.getText());
        } catch (DateTimeParseException e) {
            sb.append(" - El campo 'Fecha vencimiento' debe ser una fecha válida con formato dd/mm/aaaa, o quedar vacío\n");
        }
        
        if(cbCategoria.getSelectedItem() == null){
            sb.append(" - Seleccione la 'Categoría' del producto\n");
        }
        
        if(cbProveedor.getSelectedItem() == null){
            sb.append(" - Seleccione el 'Proveedor' del producto\n");
        }
        
        if(!sb.isEmpty()){
            JOptionPane.showMessageDialog(this, "Errores de validación: \n\n"+sb.toString(), "Errores de validación", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        
        info.put("codigo", tCodigo.getText());
        info.put("codigo_proveedor", tCodigoProveedor.getText().trim());
        info.put("descripcion", tDescripcion.getText());
        info.put("marca", tMarca.getText());
        info.put("nombre", tNombre.getText());
        info.put("precio_compra", Double.valueOf(tPrecioCompra.getText()));
        info.put("precio_venta", Double.valueOf(tPrecioVenta.getText()));
        info.put("stock", Double.valueOf(tStock.getText()));
        info.put("min_stock", Double.valueOf(tStockMinimo.getText()));
        info.put("categoria_id", ((ComboBoxItem)cbCategoria.getSelectedItem()).getId());
        info.put("proveedor_id", ((ComboBoxItem)cbProveedor.getSelectedItem()).getId());
        info.put("activo", cbEstado.getSelectedItem());
        info.put("fecha_vencimiento", fechaVencimiento);
        
        Double nuevoStock = Double.valueOf(tStock.getText());
        Map<String, Object> historicoInfo = null;
        if (requiereHistorico(nuevoStock)) {
            Double stockActual = idProducto == null ? 0.0 : originalStock;
            historicoInfo = dialogHistoricoPedido.showDialog(stockActual, nuevoStock, info.get("proveedor_id"));
            if (historicoInfo == null) {
                return;
            }
            historicoInfo.put("accion", idProducto == null ? "NUEVO_PRODUCTO" : "CAMBIO_STOCK");
            historicoInfo.put("user", MinistoreDesktop.getCurrentUser().getUser());
        }
        
        if(idProducto == null){
            db.insert(info);
            result = INSERTED;
            Map<String, Object> producto = db.findByCodigo(tCodigo.getText());
            if (producto != null && producto.get("id") != null) {
                idProducto = ((Number) producto.get("id")).intValue();
            }
        }else{
            info.put("id", idProducto);
            db.update(info);
            result = UPDATED;
        }
        if (cbTipo.isVisible() && idProducto != null) {
            db.setBienServicio(idProducto, cbTipo.getSelectedIndex() == 1 ? "S" : "B");
        }
        
        if (historicoInfo != null) {
            historicoInfo.put("producto_id", idProducto);
            historicoDb.insert(historicoInfo);
        }
        
        setVisible(false);
        
    }
    
    
    /** Un producto con ventas nunca se borra: sus ventas desaparecerían de los reportes. */
    private void eliminarODesactivar() {
        boolean inactivo = "Inactivo".equals(db.findById(idProducto).get("activo"));
        boolean conVentas = db.tieneVentas(idProducto);
        if (inactivo && conVentas) {
            JOptionPane.showMessageDialog(this, "Este producto ya está inactivo. No se puede eliminar porque tiene ventas registradas.",
                    "Producto con ventas", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String desactivar = "Desactivar";
        String eliminar = "Eliminar";
        String cancelar = "Cancelar";
        String mensaje;
        String[] opciones;
        if (conVentas) {
            mensaje = "Este producto tiene ventas registradas, por lo que no se puede eliminar.\n"
                    + "¿Desea desactivarlo? Ya no aparecerá al vender y sus ventas seguirán en los reportes.";
            opciones = new String[]{desactivar, cancelar};
        } else if (inactivo) {
            mensaje = "¿Desea eliminar este producto? Esta acción no se puede deshacer.";
            opciones = new String[]{eliminar, cancelar};
        } else {
            mensaje = "Puede desactivar el producto, para que ya no aparezca al vender,\n"
                    + "o eliminarlo definitivamente. Eliminarlo no se puede deshacer.";
            opciones = new String[]{desactivar, eliminar, cancelar};
        }
        int res = JOptionPane.showOptionDialog(this, mensaje, "Desactivar o eliminar producto", JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, opciones, inactivo ? cancelar : desactivar);
        String elegida = res < 0 ? cancelar : opciones[res];
        if (elegida.equals(cancelar)) {
            return;
        }
        if (elegida.equals(desactivar)) {
            db.desactivar(idProducto);
            result = UPDATED;
        } else {
            db.delete(idProducto);
            result = DELETED;
        }
        setVisible(false);
    }
    
    
    private boolean requiereHistorico(Double nuevoStock) {
        if (idProducto == null) {
            return true;
        }
        if (originalStock == null) {
            return false;
        }
        return !originalStock.equals(nuevoStock);
    }
    
    
    public int showEditDialog(Integer id){
        result = CANCELED;
        cargarListas();
        Map<String,Object> info = db.findById( id );
        this.idProducto = ((Number)info.get("id")).intValue();
        this.tCodigo.setText((String)info.get("codigo"));
        this.tCodigoProveedor.setText(info.get("codigo_proveedor") == null ? "" : String.valueOf(info.get("codigo_proveedor")));
        this.tDescripcion.setText((String)info.get("descripcion"));
        this.tMarca.setText((String)info.get("marca"));
        this.tNombre.setText((String)info.get("nombre"));
        this.tPrecioCompra.setText(info.get("precio_compra")+"");
        this.tPrecioVenta.setText(info.get("precio_venta")+"");
        this.tStock.setText(Estilos.numero(info.get("stock")));
        this.tStockMinimo.setText((Number)info.get("min_stock")+"");
        this.tFechaVencimiento.setText(Util.formatFecha(info.get("fecha_vencimiento")));
        this.originalStock = ((Number) info.get("stock")).doubleValue();
        this.lTitulo.setText("Modificar producto");
        this.bAceptar.setText("Modificar");
        this.bEliminar.setVisible(true);
        // Si ya no existe la categoría o el proveedor, queda sin selección
        if(info.get("categoria_id") != null){
            this.cbCategoria.setSelectedItem(new ComboBoxItem(info.get("categoria_id")));
        }
        if(info.get("proveedor_id") != null){
            this.cbProveedor.setSelectedItem(new ComboBoxItem(info.get("proveedor_id")));
        }
        this.cbEstado.setSelectedItem(info.get("activo"));
        mostrarTipo(info.get("bien_servicio"));
        
        cargarImagen(this.tCodigo.getText());
        resetPanelDerecho();
        this.setVisible(true);
        return result;
    }
    
    public int showNewDialog(){
        result = CANCELED;
        this.idProducto = null;
        this.originalStock = null;
        cargarListas();
        this.cbEstado.setSelectedItem("Activo");
        mostrarTipo(null);
        this.tCodigo.setText(db.getNextProductCode());
        this.tCodigo.select(0, this.tCodigo.getText().length());
        this.tCodigoProveedor.setText("");
        this.tDescripcion.setText("");
        this.tMarca.setText("");
        this.tNombre.setText("");
        this.tPrecioCompra.setText("");
        this.tPrecioVenta.setText("");
        this.tStock.setText("");
        this.tStockMinimo.setText("0");
        this.tFechaVencimiento.setText("");
        this.lTitulo.setText("Agregar nuevo producto");
        this.bAceptar.setText("Agregar");
        this.bEliminar.setVisible(false);
        cargarPanelesInfo(null);
        cargarImagen(null);
        resetPanelDerecho();
        this.setVisible(true);
        return result;
    }

    private void mostrarTipo(Object bienServicio) {
        boolean visible = false;
        try {
            visible = new com.lasopro.ministore.db.FelDocumentos().hayTipoDeProducto();
        } catch (RuntimeException e) {
            MinistoreDesktop.log.err("No se pudo consultar el tipo de producto", e);
        }
        lTipo.setVisible(visible);
        cbTipo.setVisible(visible);
        cbTipo.setSelectedIndex("S".equals(bienServicio) ? 1 : 0);
    }

    private void resetPanelDerecho() {
        panelDerechoVisible = false;
        if (panelDerecho != null) {
            panelDerecho.setVisible(false);
        }
        if (btToggleHistorial != null) {
            btToggleHistorial.setText("Ver historial »");
        }
        pack();
    }

    private void togglePanelDerecho() {
        panelDerechoVisible = !panelDerechoVisible;
        panelDerecho.setVisible(panelDerechoVisible);
        btToggleHistorial.setText(panelDerechoVisible ? "Ocultar historial «" : "Ver historial »");
        
        
        if(panelDerechoVisible) cargarPanelesInfo(idProducto);
        
        cargarImagen(tCodigo.getText());
        pack();
        // En pantallas angostas la imagen cede su lugar al historial
        if(panelDerechoVisible && getWidth() > getGraphicsConfiguration().getBounds().width){
            panelImagen.setVisible(false);
            pack();
        }
    }

    private void setupPanelesInfo() {
        JScrollPane scrollCambios = new JScrollPane(tablaHistorial(cambiosStock));
        JScrollPane scrollVentas = new JScrollPane(tablaHistorial(ventas));
        scrollCambios.setPreferredSize(new Dimension(400, 200));
        scrollVentas.setPreferredSize(new Dimension(400, 200));

        JPanel panelCambios = new JPanel(new BorderLayout(0, 4));
        panelCambios.setBackground(java.awt.Color.WHITE);
        panelCambios.add(tituloSeccion("Cambios de stock"), BorderLayout.NORTH);
        panelCambios.add(scrollCambios, BorderLayout.CENTER);

        JPanel panelVentas = new JPanel(new BorderLayout(0, 4));
        panelVentas.setBackground(java.awt.Color.WHITE);
        panelVentas.add(tituloSeccion("Ventas"), BorderLayout.NORTH);
        panelVentas.add(scrollVentas, BorderLayout.CENTER);

        panelDerecho = new JPanel(new GridLayout(2, 1, 0, 8));
        panelDerecho.setBackground(java.awt.Color.WHITE);
        panelDerecho.setPreferredSize(new Dimension(380, 0));
        panelDerecho.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 0, 16, 16));
        panelDerecho.add(panelCambios);
        panelDerecho.add(panelVentas);
        panelDerecho.setVisible(false);

        lImagen = new JLabel();
        lImagen.setHorizontalAlignment(SwingConstants.CENTER);
        lImagen.setVerticalAlignment(SwingConstants.CENTER);
        lImagen.setPreferredSize(new Dimension(IMAGEN_MAX_WIDTH, IMAGEN_MAX_HEIGHT));

        panelImagen = new JPanel(new BorderLayout());
        panelImagen.setBackground(java.awt.Color.WHITE);
        panelImagen.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 0));
        panelImagen.add(lImagen, BorderLayout.CENTER);
        panelImagen.setVisible(false);

        JPanel panelIzquierdo = new JPanel(new BorderLayout());
        panelIzquierdo.setBackground(java.awt.Color.WHITE);
        panelIzquierdo.add(panelImagen, BorderLayout.WEST);
        panelIzquierdo.add(jPanel1, BorderLayout.CENTER);

        getContentPane().removeAll();
        getContentPane().setLayout(new BorderLayout(12, 0));
        getContentPane().add(panelIzquierdo, BorderLayout.CENTER);
        getContentPane().add(panelDerecho, BorderLayout.EAST);
        pack();
    }

    /**
     * Carga la imagen del producto de forma asíncrona (ver ProductImageLoader).
     * Si la ruta de imágenes no está configurada o no hay código, el espacio de
     * la imagen se oculta.
     */
    private void cargarImagen(String codigo) {
        panelImagen.setVisible(ProductImageLoader.load(lImagen, codigo, IMAGEN_MAX_WIDTH, IMAGEN_MAX_HEIGHT));
    }

    private void cargarPanelesInfo(Integer productoId) {
        cambiosStock.setRowCount(0);
        ventas.setRowCount(0);
        if (productoId == null) {
            return;
        }

        for (Map<String, Object> registro : historicoDb.listByProductoId(productoId)) {
            cambiosStock.addRow(new Object[]{registro.get("fecha"), registro.get("numero_pedido"),
                registro.get("stock_actual"), registro.get("nuevo_stock")});
        }
        for (Map<String, Object> venta : ventaDetalleDb.listFinalizedSalesByProductoId(productoId, 100)) {
            ventas.addRow(new Object[]{venta.get("fecha"), venta.get("cantidad")});
        }
    }

    private static DefaultTableModel modeloLectura(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static JTable tablaHistorial(DefaultTableModel modelo) {
        JTable t = new JTable(modelo);
        Estilos.tabla(t);
        t.getColumnModel().getColumn(0).setCellRenderer(new Estilos.CeldaFecha());
        t.getColumnModel().getColumn(0).setPreferredWidth(130);
        for (int i = modelo.getColumnCount() == 2 ? 1 : 2; i < modelo.getColumnCount(); i++) {
            t.getColumnModel().getColumn(i).setCellRenderer(new Estilos.CeldaNumero());
        }
        return t;
    }

    private static JLabel tituloSeccion(String texto) {
        JLabel l = new JLabel(texto);
        Estilos.estilo(l, "font:bold +1");
        l.setForeground(Estilos.PRIMARIO_OSCURO);
        return l;
    }

    private void aplicarEstilo() {
        Estilos.normalizar(jPanel1);
        Estilos.estilo(lTitulo, "font:bold +5");
        lTitulo.setHorizontalAlignment(SwingConstants.LEFT);
        Estilos.principal(bAceptar);
        Estilos.peligro(bEliminar);
        Estilos.ayuda(tFechaVencimiento, "dd/mm/aaaa (opcional)");
        SelectorFecha.instalar(tFechaVencimiento);
        cbCategoria.setRenderer(new Estilos.OpcionPendiente("Seleccionar categoría..."));
        cbProveedor.setRenderer(new Estilos.OpcionPendiente("Seleccionar proveedor..."));
        // Mismo ancho en las dos columnas, sin depender del largo de los nombres
        ComboBoxItem ancho = new ComboBoxItem(null, null, "Seleccionar proveedor...");
        cbCategoria.setPrototypeDisplayValue(ancho);
        cbProveedor.setPrototypeDisplayValue(ancho);
        jPanel1.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 20, 16, 20));
        JPanel botones = Estilos.barra(btToggleHistorial, bEliminar, null, bCancelar, bAceptar);
        botones.setBorder(javax.swing.BorderFactory.createEmptyBorder(Estilos.MARGEN, 0, 0, 0));
        Estilos.formulario(jPanel1,
                Estilos.fila(lTitulo),
                Estilos.fila(jLabel2, tCodigo, jLabel13, tCodigoProveedor),
                Estilos.fila(jLabel3, tNombre),
                Estilos.fila(jLabel4, tDescripcion),
                Estilos.fila(jLabel5, tMarca, jLabel14, tFechaVencimiento),
                Estilos.fila(jLabel6, tPrecioCompra, jLabel7, tPrecioVenta),
                Estilos.fila(jLabel8, tStock, jLabel12, tStockMinimo),
                Estilos.fila(jLabel10, cbCategoria, jLabel9, cbProveedor),
                Estilos.fila(jLabel11, cbEstado, lTipo, cbTipo),
                Estilos.fila(botones));
    }

    /** Carga las categorías y proveedores actuales, sin ninguno seleccionado. */
    private void cargarListas(){
        List<Map<String,Object>> proveedores = new Proveedores().list(1, 3000).getData();
        llenarLista(cbCategoria, new Categorias().list(1, 3000).getData());
        llenarLista(cbProveedor, proveedores);
        dialogHistoricoPedido.fillProveedores(proveedores);
    }

    private static void llenarLista(javax.swing.JComboBox<ComboBoxItem> combo, List<Map<String,Object>> datos){
        combo.removeAllItems();
        datos.forEach(m -> combo.addItem(new ComboBoxItem(m.get("id"), m, (String) m.get("nombre"))));
        combo.setSelectedItem(null);
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jTextField4 = new javax.swing.JTextField();
        jPanel1 = new javax.swing.JPanel();
        jLabel2 = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        jLabel5 = new javax.swing.JLabel();
        jLabel6 = new javax.swing.JLabel();
        jLabel7 = new javax.swing.JLabel();
        jLabel8 = new javax.swing.JLabel();
        jLabel10 = new javax.swing.JLabel();
        jLabel9 = new javax.swing.JLabel();
        jLabel11 = new javax.swing.JLabel();
        jLabel13 = new javax.swing.JLabel();
        lTitulo = new javax.swing.JLabel();
        bAceptar = new javax.swing.JButton();
        bCancelar = new javax.swing.JButton();
        bEliminar = new javax.swing.JButton();
        tCodigo = new javax.swing.JTextField();
        tCodigoProveedor = new javax.swing.JTextField();
        tNombre = new javax.swing.JTextField();
        tDescripcion = new javax.swing.JTextField();
        tMarca = new javax.swing.JTextField();
        tPrecioCompra = new javax.swing.JTextField();
        tPrecioVenta = new javax.swing.JTextField();
        tStock = new javax.swing.JTextField();
        cbCategoria = new javax.swing.JComboBox<>();
        cbProveedor = new javax.swing.JComboBox<>();
        cbEstado = new javax.swing.JComboBox<>();
        jLabel12 = new javax.swing.JLabel();
        tStockMinimo = new javax.swing.JTextField();
        jLabel14 = new javax.swing.JLabel();
        tFechaVencimiento = new javax.swing.JTextField();

        jTextField4.setText("jTextField4");

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setBackground(new java.awt.Color(255, 255, 255));

        jPanel1.setBackground(new java.awt.Color(255, 255, 255));

        jLabel2.setText("Código:");

        jLabel13.setText("Código proveedor:");

        jLabel3.setText("Nombre:");

        jLabel4.setText("Descripción:");

        jLabel5.setText("Marca:");

        jLabel6.setText("Precio compra:");

        jLabel7.setText("Precio venta:");

        jLabel8.setText("Stock:");

        jLabel10.setText("Categoría:");

        jLabel9.setText("Proveedor:");

        jLabel11.setText("Estado:");

        lTitulo.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lTitulo.setText("Agregar / Editar, producto");

        bAceptar.setText("Aceptar");
        bAceptar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                bAceptarActionPerformed(evt);
            }
        });

        bCancelar.setText("Cancelar");
        bCancelar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                bCancelarActionPerformed(evt);
            }
        });

        bEliminar.setText("Eliminar");
        bEliminar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                bEliminarActionPerformed(evt);
            }
        });

        btToggleHistorial = new javax.swing.JButton();
        btToggleHistorial.setText("Ver historial »");
        btToggleHistorial.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                togglePanelDerecho();
            }
        });

        cbEstado.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Activo", "Inactivo" }));

        jLabel12.setText("Stock mínimo:");

        jLabel14.setText("Fecha vencimiento:");

        tFechaVencimiento.setToolTipText("Opcional, formato dd/mm/aaaa");

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(lTitulo, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addGap(158, 236, Short.MAX_VALUE)
                        .addComponent(btToggleHistorial)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(bEliminar)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(bAceptar)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(bCancelar))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addContainerGap()
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jLabel11)
                            .addComponent(jLabel9)
                            .addComponent(jLabel10)
                            .addComponent(jLabel8)
                            .addComponent(jLabel7)
                            .addComponent(jLabel6)
                            .addComponent(jLabel5)
                            .addComponent(jLabel4)
                            .addComponent(jLabel3)
                            .addComponent(jLabel2)
                            .addComponent(jLabel13)
                            .addComponent(jLabel12)
                            .addComponent(jLabel14))
                        .addGap(47, 47, 47)
                        .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                            .addComponent(tStockMinimo)
                            .addComponent(tFechaVencimiento)
                            .addComponent(tStock, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(tPrecioVenta, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(tPrecioCompra, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(tMarca, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(tDescripcion, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(tNombre, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(tCodigoProveedor, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(tCodigo, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(cbEstado, javax.swing.GroupLayout.Alignment.LEADING, 0, 341, Short.MAX_VALUE)
                            .addComponent(cbCategoria, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                            .addComponent(cbProveedor, javax.swing.GroupLayout.Alignment.LEADING, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))))
                .addGap(18, 18, 18))
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lTitulo)
                .addGap(12, 12, 12)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel2)
                    .addComponent(tCodigo, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel13)
                    .addComponent(tCodigoProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel3)
                    .addComponent(tNombre, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel4)
                    .addComponent(tDescripcion, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel5)
                    .addComponent(tMarca, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel6)
                    .addComponent(tPrecioCompra, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel7)
                    .addComponent(tPrecioVenta, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel8)
                    .addComponent(tStock, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel12)
                    .addComponent(tStockMinimo, javax.swing.GroupLayout.PREFERRED_SIZE, 24, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel14)
                    .addComponent(tFechaVencimiento, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(jLabel10)
                        .addGap(12, 12, 12)
                        .addComponent(jLabel9)
                        .addGap(12, 12, 12)
                        .addComponent(jLabel11))
                    .addGroup(jPanel1Layout.createSequentialGroup()
                        .addComponent(cbCategoria, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(cbProveedor, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(cbEstado, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 45, Short.MAX_VALUE)
                .addGroup(jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(btToggleHistorial)
                    .addComponent(bAceptar)
                    .addComponent(bCancelar)
                    .addComponent(bEliminar))
                .addGap(11, 11, 11))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGap(0, 0, 0))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void bAceptarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_bAceptarActionPerformed
        try{
            guardar();
            
        }catch(Throwable err){
            MinistoreDesktop.log.err("Error al agregar/modificar el producto", err);
            JOptionPane.showMessageDialog(this, "Error al agregar/modificar el producto: "+err.getMessage(),"Error",JOptionPane.ERROR_MESSAGE);
        }
    }//GEN-LAST:event_bAceptarActionPerformed

    private void bCancelarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_bCancelarActionPerformed
        this.setVisible(false);
    }//GEN-LAST:event_bCancelarActionPerformed

    private void bEliminarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_bEliminarActionPerformed
        try{
            eliminarODesactivar();
        }catch(Throwable err){
            MinistoreDesktop.log.err("Error al eliminar el producto", err);
            JOptionPane.showMessageDialog(this, "Error al eliminar el producto: "+err.getMessage(),"Error",JOptionPane.ERROR_MESSAGE);
        }
    }//GEN-LAST:event_bEliminarActionPerformed



    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton bAceptar;
    private javax.swing.JButton bCancelar;
    private javax.swing.JButton bEliminar;
    private javax.swing.JComboBox<ComboBoxItem> cbCategoria;
    private javax.swing.JComboBox<String> cbEstado;
    private javax.swing.JComboBox<ComboBoxItem> cbProveedor;
    private javax.swing.JLabel jLabel10;
    private javax.swing.JLabel jLabel11;
    private javax.swing.JLabel jLabel12;
    private javax.swing.JLabel jLabel13;
    private javax.swing.JLabel jLabel14;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel5;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JLabel jLabel7;
    private javax.swing.JLabel jLabel8;
    private javax.swing.JLabel jLabel9;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JTextField jTextField4;
    private javax.swing.JLabel lTitulo;
    private javax.swing.JTextField tCodigo;
    private javax.swing.JTextField tCodigoProveedor;
    private javax.swing.JTextField tDescripcion;
    private javax.swing.JTextField tFechaVencimiento;
    private javax.swing.JTextField tMarca;
    private javax.swing.JTextField tNombre;
    private javax.swing.JTextField tPrecioCompra;
    private javax.swing.JTextField tPrecioVenta;
    private javax.swing.JTextField tStock;
    private javax.swing.JTextField tStockMinimo;
    // End of variables declaration//GEN-END:variables
}
