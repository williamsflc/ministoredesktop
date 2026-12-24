package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.Categorias;
import com.lasopro.ministore.db.Productos;
import com.lasopro.ministore.db.Proveedores;
import com.lasopro.ministore.util.Resources;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 *
 * @author williams
 */
public class PanelInventory extends javax.swing.JPanel implements PanelInterface {

    private Productos db;
    private List<Map<String,Object>> filteredProducts;
    private List<Map<String,Object>> allProducts;
    private int paginaActual = 1;
    private JTable tabla;
    private DefaultTableModel modelo;
    private Estilos.OrdenExterno orden;
    private List<Map<String,Object>> pagina = new ArrayList<>();

    /** Opción de orden -> campo del producto y columna de la tabla (-1 si no se muestra). */
    private record Orden(String campo, int columna) {}
    private static final Map<String, Orden> ORDENES = new LinkedHashMap<>();
    static {
        ORDENES.put("Ordenar por nombre", new Orden("nombre", 3));
        ORDENES.put("Ordenar por stock", new Orden("stock", 4));
        ORDENES.put("Ordenar por stock mínimo", new Orden("min_stock", 5));
        ORDENES.put("Ordenar por categoría", new Orden("categoria", 2));
        ORDENES.put("Ordenar por proveedor", new Orden("proveedor", -1));
        ORDENES.put("Ordenar por código", new Orden("codigo", 1));
        ORDENES.put("Ordenar por precio de compra", new Orden("precio_compra", 6));
        ORDENES.put("Ordenar por precio de venta", new Orden("precio_venta", 7));
        ORDENES.put("Ordenar por vencimiento", new Orden("fecha_vencimiento", 8));
        ORDENES.put("Ordenar por estado", new Orden("activo", 9));
        ORDENES.put("Ordenar por registro", new Orden("id", -1));
    }
    /** Productos que requieren atención, con el mismo criterio que los reportes. */
    enum Alerta {
        TODOS("Todos los productos"), STOCK_BAJO("Stock bajo o agotado"),
        POR_VENCER("Por vencer (6 meses)"), VENCIDOS("Vencidos");

        private final String texto;

        Alerta(String texto) {
            this.texto = texto;
        }

        boolean incluye(Map<String,Object> producto) {
            return switch (this) {
                case TODOS -> true;
                case STOCK_BAJO -> tonoStock(producto) != null;
                case POR_VENCER -> tonoVencimiento(producto.get("fecha_vencimiento")) == Estilos.Tono.ALERTA;
                case VENCIDOS -> tonoVencimiento(producto.get("fecha_vencimiento")) == Estilos.Tono.PELIGRO;
            };
        }

        @Override
        public String toString() {
            return texto;
        }
    }
    private final JComboBox<ComboBoxItem> cbCategoria = new JComboBox<>(new ComboBoxItem[]{TODAS_LAS_CATEGORIAS});
    private final JComboBox<ComboBoxItem> cbProveedor = new JComboBox<>(new ComboBoxItem[]{TODOS_LOS_PROVEEDORES});
    private final JComboBox<Alerta> cbAlerta = new JComboBox<>(Alerta.values());
    private final JButton btLimpiarFiltros = new JButton("Limpiar filtros");
    private boolean cambiandoFiltros;
    private static final ComboBoxItem TODAS_LAS_CATEGORIAS = new ComboBoxItem(null, null, "Todas las categorías");
    private static final ComboBoxItem TODOS_LOS_PROVEEDORES = new ComboBoxItem(null, null, "Todos los proveedores");

    private List<Map<String,Object>> categoriasCache;
    private List<Map<String,Object>> proveedoresCache;
    
    
    
    /**
     * Creates new form PanelInventory
     */
    public PanelInventory() {
        initComponents();
        crearTabla();
        aplicarEstilo();
        
        this.db = new Productos();
        txPageSize.setText(Resources.p("app.product.page.size"));
    }

    private void crearTabla() {
        modelo = new DefaultTableModel(new Object[]{"No.", "Código", "Categoría", "Nombre", "Stock",
            "Mínimo", "Compra", "Venta", "Vencimiento", "Estado"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tabla = new JTable(modelo) {
            /** Si las columnas ya no caben ni un poco comprimidas, se desplaza a lo ancho. */
            @Override
            public boolean getScrollableTracksViewportWidth() {
                return getParent() == null || getParent().getWidth() >= getPreferredSize().width * 0.8;
            }

            @Override
            protected void paintComponent(java.awt.Graphics g) {
                super.paintComponent(g);
                if (getRowCount() == 0 && allProducts != null) {
                    String texto = allProducts.isEmpty() ? "Aún no hay productos registrados"
                            : "Ningún producto coincide con la búsqueda y los filtros";
                    g.setColor(Estilos.TEXTO_SUAVE);
                    javax.swing.plaf.basic.BasicGraphicsUtils.drawString(this, (java.awt.Graphics2D) g, texto,
                            (getWidth() - g.getFontMetrics().stringWidth(texto)) / 2f, getRowHeight() * 2f);
                }
            }
        };
        Estilos.tabla(tabla);
        Estilos.anchos(tabla, 45, 95, 130, 330, 70, 65, 90, 90, 105, 85);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        orden = new Estilos.OrdenExterno(modelo, this::ordenarPorColumna);
        tabla.setRowSorter(orden);

        var columnas = tabla.getColumnModel();
        for (int c : new int[]{0, 5, 6, 7}) {
            columnas.getColumn(c).setCellRenderer(new Estilos.CeldaNumero());
        }
        columnas.getColumn(4).setCellRenderer(new Estilos.CeldaEtiqueta(SwingConstants.RIGHT,
                (e, v) -> e.mostrar(Estilos.numero(v[0]), tonoStock(pagina.get((Integer) v[1])))));
        columnas.getColumn(8).setCellRenderer(new Estilos.CeldaEtiqueta(SwingConstants.LEFT,
                (e, v) -> e.mostrar(Util.formatFecha(v[0]), tonoVencimiento(v[0]))));
        columnas.getColumn(9).setCellRenderer(new Estilos.CeldaEtiqueta(SwingConstants.LEFT,
                (e, v) -> e.mostrar(valorTexto(v[0]), Estilos.tonoEstado(v[0]))));

        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    crearProducto();
                }
            }
        });
        tabla.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "editarProducto");
        tabla.getActionMap().put("editarProducto", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                crearProducto();
            }
        });
    }

    private void aplicarEstilo() {
        Estilos.normalizar(this);
        cbOrden.setModel(new DefaultComboBoxModel<>(ORDENES.keySet().toArray(new String[0])));
        Estilos.ayuda(tFiltro, "Nombre, descripción o código");
        jButton1.setText("Historial");
        jButton1.setToolTipText("Historial de cambios de stock");
        jLabel2.setText("Buscar:");
        jButton2.setIcon(new NavigationIcon(NavigationIcon.Type.ADD));
        Estilos.principal(jButton2);
        btPaginaAnterior.setIcon(new NavigationIcon(NavigationIcon.Type.PREVIOUS));
        btPaginaSiguiente.setIcon(new NavigationIcon(NavigationIcon.Type.NEXT));
        jLabel1.setText("Por página:");
        txPageSize.setColumns(4);
        cbOrden.setMaximumRowCount(12);
        lPagina.setText("");
        jScrollPane1.setBorder(null);
        jScrollPane1.updateUI();
        jScrollPane1.setViewportView(tabla);

        toolbar.removeAll();
        toolbar.setLayout(new GridLayout(3, 1, 0, 8));
        JButton btPedido = new JButton("Ingresar pedido");
        btPedido.setToolTipText("Sumar al stock los productos recibidos en un pedido");
        btPedido.addActionListener(e -> {
            if (DialogPedido.mostrar(MinistoreDesktop.getMainFrame())) {
                refresh();
            }
        });
        cbCategoria.addActionListener(e -> filtrarSiNoCambia());
        cbProveedor.addActionListener(e -> filtrarSiNoCambia());
        cbAlerta.addActionListener(e -> filtrarSiNoCambia());
        btLimpiarFiltros.addActionListener(e -> mostrarAlerta(Alerta.TODOS));
        toolbar.add(Estilos.barra(jLabel2, tFiltro, chbActivos, chbInactivos, jButton1, btPedido, jButton2));
        toolbar.add(Estilos.barra(new JLabel("Mostrar:"), cbAlerta, cbCategoria, cbProveedor, btLimpiarFiltros));
        toolbar.add(Estilos.barra(jLabel3, cbOrden, rbAscendente, rbDescendente, null,
                jLabel1, txPageSize, lPagina, btPaginaAnterior, btPaginaSiguiente));

        removeAll();
        setLayout(new BorderLayout(0, Estilos.MARGEN));
        setBorder(BorderFactory.createEmptyBorder(Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN));
        add(toolbar, BorderLayout.NORTH);
        add(jScrollPane1, BorderLayout.CENTER);
    }

    /** Mismo criterio que el reporte de stock bajo. */
    static Estilos.Tono tonoStock(Map<String,Object> producto) {
        if (!(producto.get("stock") instanceof Number stock)) {
            return null;
        }
        if (stock.doubleValue() <= 0) {
            return Estilos.Tono.PELIGRO;
        }
        return producto.get("min_stock") instanceof Number min && stock.doubleValue() <= min.doubleValue()
                ? Estilos.Tono.ALERTA : null;
    }

    /** Rojo si ya venció; ámbar si vence en los próximos 6 meses, como en el reporte. */
    static Estilos.Tono tonoVencimiento(Object fecha) {
        LocalDate vence = Util.parseFecha(Util.formatFecha(fecha));
        if (vence == null) {
            return null;
        }
        LocalDate hoy = LocalDate.now();
        if (vence.isBefore(hoy)) {
            return Estilos.Tono.PELIGRO;
        }
        return vence.isAfter(hoy.plusMonths(6)) ? null : Estilos.Tono.ALERTA;
    }

    private void ordenarPorColumna(int columna) {
        ORDENES.forEach((texto, o) -> {
            if (o.columna() != columna) {
                return;
            }
            boolean misma = texto.equals(cbOrden.getSelectedItem());
            boolean ascendente = !misma || !rbAscendente.isSelected();
            (ascendente ? rbAscendente : rbDescendente).setSelected(true);
            if (misma) {
                filter();
            } else {
                cbOrden.setSelectedItem(texto); // dispara el filtro
            }
        });
    }
    
    
    @Override
    public void refresh(){
        MinistoreDesktop.runInThread("Actualizando inventario...",()->{
            _refresh();
        });
    }


    public void _refresh(){
        List<Map<String,Object>> categorias = new Categorias().list(1, 3000).getData();
        List<Map<String,Object>> proveedores = new Proveedores().list(1, 3000).getData();
        List<Map<String,Object>> productos = db.list(1, 10000).getData();
        productos.forEach(m->{ m.put("normalized", normalizeProducto(m));  });
        // La tabla solo se puede modificar desde el hilo de la interfaz
        SwingUtilities.invokeLater(() -> {
            this.categoriasCache = categorias;
            this.proveedoresCache = proveedores;
            this.allProducts = productos;
            llenarFiltro(cbCategoria, TODAS_LAS_CATEGORIAS, categorias);
            llenarFiltro(cbProveedor, TODOS_LOS_PROVEEDORES, proveedores);
            filter();
        });
    }
    
    
    /** Actualiza las opciones y conserva la elegida, si todavía existe. */
    private void llenarFiltro(JComboBox<ComboBoxItem> combo, ComboBoxItem todos, List<Map<String,Object>> datos){
        cambiandoFiltros = true;
        Object elegido = combo.getSelectedItem();
        combo.removeAllItems();
        combo.addItem(todos);
        datos.forEach(m -> combo.addItem(new ComboBoxItem(m.get("id"), m, valorTexto(m.get("nombre")))));
        combo.setSelectedItem(elegido);
        cambiandoFiltros = false;
    }

    private void filtrarSiNoCambia(){
        if(!cambiandoFiltros) filter();
    }

    /** Quita los demás filtros y muestra los productos activos que cumplen la alerta. */
    void mostrarAlerta(Alerta alerta){
        cambiandoFiltros = true;
        tFiltro.setText("");
        chbActivos.setSelected(true);
        chbInactivos.setSelected(false);
        cbCategoria.setSelectedIndex(0);
        cbProveedor.setSelectedIndex(0);
        cbAlerta.setSelectedItem(alerta);
        cambiandoFiltros = false;
        paginaActual = 1;
        filter();
    }

    private static boolean coincide(JComboBox<ComboBoxItem> filtro, Object id){
        ComboBoxItem elegido = (ComboBoxItem) filtro.getSelectedItem();
        return elegido == null || elegido.getId() == null
                || id != null && ((Number) id).longValue() == ((Number) elegido.getId()).longValue();
    }

    public void filter(){
        
        if(allProducts == null) return;
        
        String text = tFiltro.getText().trim();
        
        List data;
        String nt = Util.normalize(text);
        
        data = new ArrayList();
        for(Map<String,Object> p: allProducts){
            if(!Util.in((String)p.get("activo"), 
                    chbActivos.isSelected()?"Activo":"x", 
                    chbInactivos.isSelected()?"Inactivo":"x")) continue;
            
            String normalized = (String) p.get("normalized");
            if(!nt.isBlank() && (normalized == null || !normalized.contains(nt))) continue;
            if(!((Alerta) cbAlerta.getSelectedItem()).incluye(p)
                    || !coincide(cbCategoria, p.get("categoria_id"))
                    || !coincide(cbProveedor, p.get("proveedor_id"))) continue;
            agregarNombres(p);
            data.add(p);
        }
        
        orderProducts(data);
        
        setProducts(data);
    }
    
    
    
    public void setProducts(List<Map<String,Object>> products){
        this.filteredProducts = products;
        btLimpiarFiltros.setEnabled(!tFiltro.getText().isBlank() || !chbActivos.isSelected() || chbInactivos.isSelected()
                || cbAlerta.getSelectedIndex() > 0 || cbCategoria.getSelectedIndex() > 0 || cbProveedor.getSelectedIndex() > 0);
        
        if(this.filteredProducts != null && !this.filteredProducts.isEmpty()){
            
            int i=1;
            for(Map<String,Object> m: filteredProducts){
                m.put("#", i);
                i++;
            }
        }
        setPage(paginaActual);
    }
    
    
    private void agregarNombres(Map<String,Object> m){
        Map<String,Object> categoria = findInCacheById(categoriasCache, m.get("categoria_id"));
        Map<String,Object> proveedor = findInCacheById(proveedoresCache, m.get("proveedor_id"));
        m.put("categoria", categoria == null ? null : categoria.get("nombre"));
        m.put("proveedor", proveedor == null ? null : proveedor.get("nombre"));
    }

    private Map<String,Object> findInCacheById(List<Map<String,Object>> cache, Object id){
        
        if(id == null || cache == null) return null;
        
        int iid = ((Number) id).intValue();
        for(Map<String,Object> m : cache){
            Object mid = m.get("id");
            if(mid != null && iid == ((Number) mid).intValue()){
                return m;
            }
        }
        return null;
    }

    private void replaceInCache(Map<String,Object> cached, Map<String,Object> fresh){
        cached.clear();
        cached.putAll(fresh);
        cached.put("normalized", normalizeProducto(cached));
    }

    private static String normalizeProducto(Map<String,Object> m){
        return Util.normalize(
                valorTexto(m.get("nombre")) + " "
                + valorTexto(m.get("descripcion")) + " "
                + valorTexto(m.get("codigo")));
    }

    private static String valorTexto(Object value){
        return value == null ? "" : String.valueOf(value);
    }
    
    
    private void setPage(int page){   
        
        int pageSize = getPageSize();
        
        
        if(this.filteredProducts == null || this.filteredProducts.isEmpty()){
            this.lPagina.setText("Sin resultados");
            this.btPaginaAnterior.setEnabled(false);
            this.btPaginaSiguiente.setEnabled(false);
            mostrarPagina(new ArrayList<>());
            return;
        }
        
        
        int totalPages = getTotalPages();
        
        if(page > totalPages){
            page = totalPages;
        }
        
        
        int start = (page-1)*pageSize;
        int end = page*pageSize;
        
        
        this.lPagina.setText(page+"/"+totalPages +" ("+this.filteredProducts.size()+" productos)");
        this.btPaginaAnterior.setEnabled(page > 1);
        this.btPaginaSiguiente.setEnabled(page < totalPages);
        
        paginaActual = page;
        
        if(start >= filteredProducts.size()){
            return;
        }
        
        if(end > filteredProducts.size()){
            end = filteredProducts.size();
        }
        
        mostrarPagina(new ArrayList<>(this.filteredProducts.subList(start, end)));
    }

    private void mostrarPagina(List<Map<String,Object>> productos){
        Map<String,Object> anterior = getSeleccionado();
        Object idAnterior = anterior == null ? null : anterior.get("id");
        modelo.setRowCount(0);
        pagina = productos;
        int seleccion = 0;
        for(int i = 0; i < productos.size(); i++){
            Map<String,Object> m = productos.get(i);
            modelo.addRow(new Object[]{ m.get("#"), m.get("codigo"), m.get("categoria"), m.get("nombre"),
                m.get("stock"), m.get("min_stock"), monto(m.get("precio_compra")), monto(m.get("precio_venta")),
                m.get("fecha_vencimiento"), m.get("activo") });
            if(idAnterior != null && idAnterior.equals(m.get("id"))) seleccion = i;
        }
        if(!productos.isEmpty()){
            tabla.setRowSelectionInterval(seleccion, seleccion);
            tabla.scrollRectToVisible(tabla.getCellRect(seleccion, 0, true));
        }
        Orden o = ORDENES.get((String) cbOrden.getSelectedItem());
        orden.setSortKeys(o == null || o.columna() < 0 ? null : List.of(new RowSorter.SortKey(o.columna(),
                rbAscendente.isSelected() ? SortOrder.ASCENDING : SortOrder.DESCENDING)));
    }

    private static String monto(Object valor){
        return valor instanceof Number n ? Util.formatoMonto(n) : valorTexto(valor);
    }

    private Map<String,Object> getSeleccionado(){
        int fila = tabla.getSelectedRow();
        return fila < 0 || fila >= pagina.size() ? null : pagina.get(fila);
    }
    
    
    public void crearProducto(){
        Map<String,Object> prd = getSeleccionado();
        if(prd == null) return;
        int res = DialogProducto.getInst().showEditDialog(((Number)prd.get("id")).intValue());
        if(res == DialogProducto.UPDATED){
            Map<String,Object> cached = findInCacheById(allProducts, prd.get("id"));
            if(cached != null){
                replaceInCache(cached, db.findById(((Number) cached.get("id")).intValue()));
            }
            filter();
        }
        if(res == DialogProducto.DELETED){
            prd = findInCacheById(allProducts, prd.get("id"));
            if(prd!=null){
                allProducts.remove(prd);
            }
            filter();
        }
    }
    
    
    public int getTotalPages(){
        int pageSize = getPageSize();
        return (int)((double)filteredProducts.size()/(double)pageSize) + (filteredProducts.size()%pageSize > 0? 1: 0);
    }
    
    public int getPageSize(){
        try {
            return Integer.parseInt(txPageSize.getText());
        } catch (Exception e) {
            return 25;
        }
    }
    
    
    private void orderProducts(List<Map<String,Object>> productList){

        Orden o = ORDENES.get((String) this.cbOrden.getSelectedItem());
        String campo = o == null ? "id" : o.campo();
        // Los productos sin valor van siempre al final
        List<Map<String,Object>> sinValor = new ArrayList<>();
        productList.removeIf(m -> m.get(campo) == null && sinValor.add(m));
        Util.ordenarListMap(productList, campo, rbAscendente.isSelected());
        productList.addAll(sinValor);
    }
    
    
    @Override
    public String name() {
        return "inventario";
    }
    
    


    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        bgAsceDesc = new javax.swing.ButtonGroup();
        jScrollPane1 = new javax.swing.JScrollPane();
        panelProductItems = new javax.swing.JPanel();
        toolbar = new javax.swing.JPanel();
        jButton2 = new javax.swing.JButton();
        btPaginaAnterior = new javax.swing.JButton();
        btPaginaSiguiente = new javax.swing.JButton();
        txPageSize = new javax.swing.JTextField();
        jLabel1 = new javax.swing.JLabel();
        lPagina = new javax.swing.JLabel();
        tFiltro = new javax.swing.JTextField();
        jLabel2 = new javax.swing.JLabel();
        chbActivos = new javax.swing.JCheckBox();
        chbInactivos = new javax.swing.JCheckBox();
        jLabel3 = new javax.swing.JLabel();
        cbOrden = new javax.swing.JComboBox<>();
        rbDescendente = new javax.swing.JRadioButton();
        rbAscendente = new javax.swing.JRadioButton();
        jButton1 = new javax.swing.JButton();

        setBackground(new java.awt.Color(255, 255, 255));

        jScrollPane1.setBackground(new java.awt.Color(255, 255, 255));
        jScrollPane1.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));

        panelProductItems.setBackground(new java.awt.Color(255, 255, 255));

        javax.swing.GroupLayout panelProductItemsLayout = new javax.swing.GroupLayout(panelProductItems);
        panelProductItems.setLayout(panelProductItemsLayout);
        panelProductItemsLayout.setHorizontalGroup(
            panelProductItemsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 1138, Short.MAX_VALUE)
        );
        panelProductItemsLayout.setVerticalGroup(
            panelProductItemsLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 834, Short.MAX_VALUE)
        );

        jScrollPane1.setViewportView(panelProductItems);

        toolbar.setBackground(new java.awt.Color(255, 255, 255));

        jButton2.setIcon(new javax.swing.ImageIcon(getClass().getResource("/add.png"))); // NOI18N
        jButton2.setText("Agregar producto");
        jButton2.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        btPaginaAnterior.setBackground(new java.awt.Color(242, 242, 242));
        btPaginaAnterior.setIcon(new javax.swing.ImageIcon(getClass().getResource("/arrow_left.png"))); // NOI18N
        btPaginaAnterior.setToolTipText("Página anterior");
        btPaginaAnterior.setHorizontalTextPosition(javax.swing.SwingConstants.RIGHT);
        btPaginaAnterior.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btPaginaAnteriorActionPerformed(evt);
            }
        });

        btPaginaSiguiente.setBackground(new java.awt.Color(242, 242, 242));
        btPaginaSiguiente.setIcon(new javax.swing.ImageIcon(getClass().getResource("/arrow_right.png"))); // NOI18N
        btPaginaSiguiente.setToolTipText("Página siguiente");
        btPaginaSiguiente.setHorizontalTextPosition(javax.swing.SwingConstants.LEFT);
        btPaginaSiguiente.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btPaginaSiguienteActionPerformed(evt);
            }
        });

        txPageSize.setText("20");
        txPageSize.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                txPageSizeKeyReleased(evt);
            }
        });

        jLabel1.setText("Pag.");

        lPagina.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lPagina.setText("##");

        tFiltro.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                tFiltroKeyReleased(evt);
            }
        });

        jLabel2.setText("Buscar texto:");

        chbActivos.setSelected(true);
        chbActivos.setText("Activos");
        chbActivos.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chbActivosActionPerformed(evt);
            }
        });

        chbInactivos.setSelected(true);
        chbInactivos.setText("Inactivos");
        chbInactivos.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                chbInactivosActionPerformed(evt);
            }
        });

        jLabel3.setText("Ordenar:");

        cbOrden.setBackground(new java.awt.Color(242, 242, 242));
        cbOrden.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Ordenar por nombre", "Ordenar por stock", "Ordenar por categoría", "Ordenar por proveedor", "Ordenar por código", "Ordenar por precio de compra", "Ordenar por precio de venta", " " }));
        cbOrden.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cbOrdenActionPerformed(evt);
            }
        });

        bgAsceDesc.add(rbDescendente);
        rbDescendente.setText("Desc.");
        rbDescendente.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                rbDescendenteActionPerformed(evt);
            }
        });

        bgAsceDesc.add(rbAscendente);
        rbAscendente.setSelected(true);
        rbAscendente.setText("Asce.");
        rbAscendente.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                rbAscendenteActionPerformed(evt);
            }
        });

        jButton1.setBackground(new java.awt.Color(242, 242, 242));
        jButton1.setText("<html>Historial<br/>de cambios</html>");
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout toolbarLayout = new javax.swing.GroupLayout(toolbar);
        toolbar.setLayout(toolbarLayout);
        toolbarLayout.setHorizontalGroup(
            toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(toolbarLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jButton2)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(txPageSize, javax.swing.GroupLayout.PREFERRED_SIZE, 35, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(18, 18, 18)
                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel2)
                    .addComponent(tFiltro, javax.swing.GroupLayout.PREFERRED_SIZE, 151, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(chbActivos)
                    .addComponent(chbInactivos))
                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(toolbarLayout.createSequentialGroup()
                        .addGap(4, 4, 4)
                        .addComponent(jLabel3, javax.swing.GroupLayout.PREFERRED_SIZE, 81, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(18, 18, 18)
                        .addComponent(rbAscendente)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                        .addComponent(rbDescendente))
                    .addGroup(toolbarLayout.createSequentialGroup()
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(cbOrden, javax.swing.GroupLayout.PREFERRED_SIZE, 245, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(toolbarLayout.createSequentialGroup()
                        .addComponent(btPaginaAnterior, javax.swing.GroupLayout.PREFERRED_SIZE, 85, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btPaginaSiguiente, javax.swing.GroupLayout.PREFERRED_SIZE, 83, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(lPagina, javax.swing.GroupLayout.PREFERRED_SIZE, 174, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        toolbarLayout.setVerticalGroup(
            toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(toolbarLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jButton1)
                    .addComponent(jButton2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, toolbarLayout.createSequentialGroup()
                        .addGap(0, 0, Short.MAX_VALUE)
                        .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, toolbarLayout.createSequentialGroup()
                                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(jLabel1)
                                    .addComponent(jLabel2))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                                    .addComponent(tFiltro, javax.swing.GroupLayout.DEFAULT_SIZE, 29, Short.MAX_VALUE)
                                    .addComponent(txPageSize)))
                            .addComponent(lPagina, javax.swing.GroupLayout.Alignment.TRAILING)))
                    .addGroup(toolbarLayout.createSequentialGroup()
                        .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                            .addGroup(toolbarLayout.createSequentialGroup()
                                .addGap(3, 3, 3)
                                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                                    .addComponent(chbActivos)
                                    .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                                        .addComponent(jLabel3)
                                        .addComponent(rbAscendente)
                                        .addComponent(rbDescendente)))
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                                .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                                    .addComponent(cbOrden, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 22, javax.swing.GroupLayout.PREFERRED_SIZE)
                                    .addComponent(chbInactivos)))
                            .addGroup(toolbarLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                                .addComponent(btPaginaAnterior, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addComponent(btPaginaSiguiente, javax.swing.GroupLayout.Alignment.LEADING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                        .addGap(0, 0, Short.MAX_VALUE)))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 1150, Short.MAX_VALUE)
                .addContainerGap())
            .addComponent(toolbar, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(toolbar, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 794, Short.MAX_VALUE)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btPaginaAnteriorActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btPaginaAnteriorActionPerformed
        int pagina = paginaActual-1 < 1? 1 : paginaActual-1;
        setPage(pagina);
    }//GEN-LAST:event_btPaginaAnteriorActionPerformed

    private void btPaginaSiguienteActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btPaginaSiguienteActionPerformed
        int pagina = paginaActual + 1 > getTotalPages() ? getTotalPages() : paginaActual+1;
        setPage(pagina);
    }//GEN-LAST:event_btPaginaSiguienteActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        int res = DialogProducto.getInst().showNewDialog();

        if(res == DialogProducto.INSERTED){
            Integer id = DialogProducto.getInst().getIdProducto();
            
            if(id == null || allProducts == null) return;
            
            Map<String, Object> prd = findInCacheById(allProducts, id);
            if(prd != null){
                allProducts.remove(prd);
            }
            
            prd = db.findById(id);
            prd.put("normalized", normalizeProducto(prd));
            allProducts.add(prd);
            filter();
        }
    }//GEN-LAST:event_jButton2ActionPerformed

    private void txPageSizeKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_txPageSizeKeyReleased
        filter();
    }//GEN-LAST:event_txPageSizeKeyReleased

    private void tFiltroKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_tFiltroKeyReleased
        filter();
    }//GEN-LAST:event_tFiltroKeyReleased

    private void chbActivosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chbActivosActionPerformed
        filter();
    }//GEN-LAST:event_chbActivosActionPerformed

    private void chbInactivosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_chbInactivosActionPerformed
        filter();
    }//GEN-LAST:event_chbInactivosActionPerformed

    private void cbOrdenActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cbOrdenActionPerformed
        filter();
    }//GEN-LAST:event_cbOrdenActionPerformed

    private void rbAscendenteActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_rbAscendenteActionPerformed
        filter();
    }//GEN-LAST:event_rbAscendenteActionPerformed

    private void rbDescendenteActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_rbDescendenteActionPerformed
        filter();
    }//GEN-LAST:event_rbDescendenteActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        DialogHistoricoInventario.getInst().showDialog();
    }//GEN-LAST:event_jButton1ActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.ButtonGroup bgAsceDesc;
    private javax.swing.JButton btPaginaAnterior;
    private javax.swing.JButton btPaginaSiguiente;
    private javax.swing.JComboBox<String> cbOrden;
    private javax.swing.JCheckBox chbActivos;
    private javax.swing.JCheckBox chbInactivos;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JLabel lPagina;
    private javax.swing.JPanel panelProductItems;
    private javax.swing.JRadioButton rbAscendente;
    private javax.swing.JRadioButton rbDescendente;
    private javax.swing.JTextField tFiltro;
    private javax.swing.JPanel toolbar;
    private javax.swing.JTextField txPageSize;
    // End of variables declaration//GEN-END:variables
}



