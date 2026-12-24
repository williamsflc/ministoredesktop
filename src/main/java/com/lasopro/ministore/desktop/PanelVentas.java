package com.lasopro.ministore.desktop;

import com.lasopro.ministore.db.FelDocumentos;
import com.lasopro.ministore.db.Ventas;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/**
 *
 * @author williams
 */
public class PanelVentas extends javax.swing.JPanel implements PanelInterface {

    
    Ventas db = new Ventas();
    private final List<PanelVenta.VentaEnEspera> enEspera = new ArrayList<>();
    private final JButton btEspera = new JButton("Poner en espera [F6]");
    private final JButton btFel = new JButton("Facturas FEL");
    private static final int MAX_VISIBLES = 1000;
    private final JTextField tBuscar = new JTextField();
    private final JLabel lResultado = new JLabel();
    /** Todas las ventas del período elegido; la lista muestra las que coinciden con la búsqueda. */
    private List<Venta> ventasPeriodo = new ArrayList<>();
    private final JPanel panelEspera = new JPanel(new GridLayout(0, 2, 8, 6));
    /** Se está cargando una venta del histórico; mientras tanto no se cambia de venta. */
    private boolean cargando;
    
    
    /**
     * Creates new form PanelVentas
     */
    public PanelVentas() {
        initComponents();
        aplicarEstilo();
        configurarAtajoNuevaVenta();
        this.panelVenta1.setParent(PanelVentas.this);
        this.panelVenta1.setVisible(false);
    }

    private void aplicarEstilo() {
        Estilos.normalizar(panelVentasDia);
        Estilos.normalizar(btNuevaVenta);
        Estilos.normalizar(lTituloVenta);
        Estilos.principal(btNuevaVenta);
        Estilos.estilo(lTituloVenta, "font:bold +5");
        jList1.setCellRenderer(new FilaVenta());
        jScrollPane1.setBorder(null);
        jScrollPane1.updateUI();

        panelVentasDia.removeAll();
        panelVentasDia.setLayout(new BorderLayout(0, 8));
        Estilos.ayuda(tBuscar, "Buscar por venta, NIT o total");
        tBuscar.putClientProperty("JTextField.showClearButton", true);
        tBuscar.setToolTipText("Busca solo en las ventas del período elegido arriba");
        tBuscar.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                filtrarHistorico();
            }

            @Override
            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                filtrarHistorico();
            }

            @Override
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
            }
        });
        tBuscar.registerKeyboardAction(e -> tBuscar.setText(""), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_FOCUSED);
        lResultado.setVisible(false);
        JPanel filtros = new JPanel(new BorderLayout(0, 8));
        filtros.setOpaque(false);
        filtros.add(cbMostrarHis, BorderLayout.NORTH);
        filtros.add(tBuscar, BorderLayout.CENTER);
        filtros.add(lResultado, BorderLayout.SOUTH);
        panelVentasDia.add(filtros, BorderLayout.NORTH);
        panelVentasDia.add(jScrollPane1, BorderLayout.CENTER);
        panelVentasDia.add(btFel, BorderLayout.SOUTH);
        btFel.setVisible(false);
        btFel.setToolTipText("Ver las facturas generadas y verificar las que quedaron sin confirmar");
        btFel.addActionListener(e -> new DialogFelLista(this::abrirVenta).setVisible(true));
        Runnable ajustarAncho = () -> jScrollPane1.setPreferredSize(
                new Dimension(new FilaVenta().getPreferredSize().width + 16, 0));
        ajustarAncho.run();
        jScrollPane1.addPropertyChangeListener("font", e -> ajustarAncho.run());
        java.awt.event.ComponentAdapter alCambiar = new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                mostrarHistoricoSiCabe();
            }

            @Override
            public void componentShown(java.awt.event.ComponentEvent e) {
                mostrarHistoricoSiCabe();
            }

            @Override
            public void componentHidden(java.awt.event.ComponentEvent e) {
                mostrarHistoricoSiCabe();
            }
        };
        addComponentListener(alCambiar);
        panelVenta1.addComponentListener(alCambiar);

        JPanel titulo = new JPanel(new BorderLayout(Estilos.MARGEN, 0));
        titulo.setOpaque(false);
        titulo.add(lTituloVenta, BorderLayout.CENTER);
        titulo.add(Estilos.barra(btEspera, btNuevaVenta), BorderLayout.EAST);
        btEspera.setVisible(false);
        btEspera.setToolTipText("Guarda esta venta para atender a otro cliente o consultar el histórico");
        btEspera.addActionListener(e -> ponerEnEspera());
        panelEspera.setOpaque(false);
        panelEspera.setVisible(false);
        titulo.setPreferredSize(new Dimension(0, btNuevaVenta.getPreferredSize().height));
        JPanel derecha = new JPanel(new BorderLayout(0, Estilos.MARGEN));
        derecha.setOpaque(false);
        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);
        norte.add(titulo, BorderLayout.NORTH);
        norte.add(panelEspera, BorderLayout.CENTER);
        derecha.add(norte, BorderLayout.NORTH);
        derecha.add(panelVenta1, BorderLayout.CENTER);

        removeAll();
        setBackground(Estilos.FONDO);
        setLayout(new BorderLayout(Estilos.MARGEN * 2, 0));
        setBorder(BorderFactory.createEmptyBorder(Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN, Estilos.MARGEN));
        add(panelVentasDia, BorderLayout.WEST);
        add(derecha, BorderLayout.CENTER);
    }

    /**
     * En ventanas angostas el histórico cede su espacio al comprobante mientras
     * hay una venta en curso (al ponerla en espera vuelve a aparecer).
     */
    private void mostrarHistoricoSiCabe() {
        boolean cabe = getWidth() >= 1080 * Estilos.escalaLetra();
        panelVentasDia.setVisible(cabe || !isVentaEnCurso() || !panelVenta1.isVisible());
    }

    /** Fecha, monto y estado de cada venta del histórico. */
    private static class FilaVenta extends JPanel implements ListCellRenderer<Venta> {
        private final JLabel fecha = new JLabel("00/00/0000 00:00");
        private final JLabel monto = new JLabel("000000.00", SwingConstants.RIGHT);
        private final Estilos.Etiqueta estado = new Estilos.Etiqueta();

        FilaVenta() {
            super(new BorderLayout(8, 0));
            setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            estado.mostrar("Finalizada", Estilos.Tono.EXITO);
            estado.setPreferredSize(estado.getPreferredSize());
            add(fecha, BorderLayout.WEST);
            add(monto, BorderLayout.CENTER);
            add(estado, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Venta> list, Venta v, int index,
                boolean isSelected, boolean cellHasFocus) {
            setBackground(isSelected ? list.getSelectionBackground()
                    : index % 2 == 1 ? Estilos.FONDO_ALTERNO : list.getBackground());
            for (JLabel l : new JLabel[]{fecha, monto, estado}) {
                l.setFont(list.getFont());
            }
            estado.setPreferredSize(null);
            estado.mostrar("Finalizada", Estilos.Tono.EXITO);
            estado.setPreferredSize(estado.getPreferredSize());
            fecha.setText(v.fecha());
            monto.setText(v.monto());
            estado.mostrar(v.estado(), Estilos.tonoEstado(v.estado()));
            return this;
        }
    }

    private void configurarAtajoNuevaVenta() {
        btNuevaVenta.setText("Nueva venta [F5]");
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "nuevaVenta");
        getActionMap().put("nuevaVenta", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (btNuevaVenta.isVisible() && btNuevaVenta.isEnabled()) {
                    btNuevaVenta.doClick();
                }
            }
        });
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), "ventaEnEspera");
        getActionMap().put("ventaEnEspera", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (btEspera.isVisible()) {
                    btEspera.doClick();
                }
            }
        });
    }

    /** Muestra una venta que puede no estar en el histórico visible. */
    private void abrirVenta(long id) {
        if (!ponerEnEspera()) {
            return;
        }
        jList1.clearSelection();
        cargando = true;
        MinistoreDesktop.runInThread("Cargando datos de venta seleccionada...", () -> {
            try {
                mostrarVentaFinalizada(db.findById(id));
            } finally {
                SwingUtilities.invokeLater(() -> cargando = false);
            }
        });
    }

    void nuevaVenta() {
        if (isVentaEnCurso() || !puedeCambiarDeVenta()) {
            return;
        }
        this.panelVenta1.iniciarNuevaVenta();
        mostrarVentaEnCurso("Nueva venta");
    }

    private void mostrarVentaEnCurso(String titulo) {
        this.jList1.clearSelection();
        this.panelVenta1.setVisible(true);
        this.lTituloVenta.setText(titulo);
        actualizarBotones();
        this.panelVenta1.focusOnInputText();
    }

    /** Mientras se guarda o se carga una venta no se debe reemplazar la que está en pantalla. */
    private boolean puedeCambiarDeVenta() {
        return !cargando && !panelVenta1.isProcesando();
    }

    /** @return false si en este momento no se puede dejar la venta en curso */
    private boolean ponerEnEspera() {
        if (!puedeCambiarDeVenta()) {
            return false;
        }
        if (isVentaEnCurso()) {
            PanelVenta.VentaEnEspera venta = panelVenta1.ponerEnEspera();
            if (venta != null) {
                enEspera.add(venta);
            }
            lTituloVenta.setText("");
        }
        actualizarBotones();
        return true;
    }

    /** Si hay otra venta en curso, esa pasa a quedar en espera. */
    private void continuar(PanelVenta.VentaEnEspera venta) {
        if (!ponerEnEspera()) {
            return;
        }
        enEspera.remove(venta);
        panelVenta1.continuar(venta);
        mostrarVentaEnCurso("Venta en curso");
    }

    /** Se puede llamar desde cualquier hilo. */
    private void actualizarBotones() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::actualizarBotones);
            return;
        }
        btNuevaVenta.setVisible(!isVentaEnCurso());
        btEspera.setVisible(isVentaEnCurso());
        panelEspera.removeAll();
        for (PanelVenta.VentaEnEspera venta : enEspera) {
            JButton b = new JButton("Continuar  " + venta.descripcion());
            b.setToolTipText("Continuar esta venta en espera");
            b.addActionListener(e -> continuar(venta));
            panelEspera.add(b);
        }
        panelEspera.setVisible(!enEspera.isEmpty());
        panelEspera.revalidate();
        panelEspera.repaint();
        mostrarHistoricoSiCabe();
    }

    boolean hayVentasPendientes() {
        return isVentaEnCurso() || !enEspera.isEmpty();
    }
    
    
    
    
    public void llenarHistoricoVentas(){
        
        String mostrar = (String)cbMostrarHis.getSelectedItem();
        
        if(mostrar == null) mostrar = "Hoy";
        
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        List<Map<String,Object>> list;
        switch(mostrar){
            case "Hoy": 
                list = db.listByDate(new java.sql.Date(c.getTimeInMillis()));
                break;
            case "Últimos 7 días": 
                c.add(Calendar.DAY_OF_MONTH, -7);
                list = db.listByDate(new java.sql.Date(c.getTimeInMillis()));
                break;
            case "Últimos 30 días": 
                c.add(Calendar.DAY_OF_MONTH, -30);
                list = db.listByDate(new java.sql.Date(c.getTimeInMillis()));
                break;
            case "Últimos 6 meses": 
                c.add(Calendar.MONTH, -6);
                list = db.listByDate(new java.sql.Date(c.getTimeInMillis()));
                break;
            default:
                list = db.listByDate(new java.sql.Date(c.getTimeInMillis()));
                break;
        }
        
        if(list.size() > MAX_VISIBLES){
            Aviso.info("Se encontraron "+list.size()+" ventas, se muestran las últimas "+MAX_VISIBLES+". Use el buscador para encontrar las demás.");
        }
        
        // La FEL puede haberse emitido a un NIT distinto del de la venta
        Map<Long,String> nitFel = new HashMap<>();
        try {
            for (Map<String,Object> d : new FelDocumentos().listar(c.getTime())) {
                if (d.get("numero_autorizacion") != null) {
                    nitFel.merge(((Number) d.get("venta_id")).longValue(), String.valueOf(d.get("id_receptor")), (a, b) -> a + " " + b);
                }
            }
        } catch (RuntimeException e) {
            MinistoreDesktop.log.err("No se pudieron consultar los NIT de las FEL", e);
        }
        List<Venta> ventas = new ArrayList<>();
        for(Map<String,Object> m : list){
            ventas.add(new Venta(m, nitFel.get(((Number) m.get("id")).longValue())));
        }
        SwingUtilities.invokeLater(() -> {
            ventasPeriodo = ventas;
            filtrarHistorico();
        });
        
    }

    /** Muestra las ventas del período que coinciden con lo escrito. */
    private void filtrarHistorico() {
        String texto = normalizarBusqueda(tBuscar.getText());
        DefaultListModel<Venta> model = new DefaultListModel<>();
        int coincidencias = 0;
        int exactas = 0;
        for (Venta v : ventasPeriodo) {
            if (!v.coincide(texto)) {
                continue;
            }
            coincidencias++;
            // El número de venta exacto va primero, para no perderlo entre NIT y totales
            if (texto.equals(v.id())) {
                model.add(exactas++, v);
            } else if (model.size() < MAX_VISIBLES) {
                model.addElement(v);
            }
        }
        jList1.setModel(model);
        lResultado.setText(coincidencias == 0 ? "Ninguna venta coincide en este período"
                : coincidencias + " de " + ventasPeriodo.size() + " ventas");
        lResultado.setVisible(!texto.isEmpty());
    }

    /** Sin guiones, espacios ni separadores de miles. */
    private static String normalizarBusqueda(String texto) {
        return Util.normalizarDocumento(texto).replace(",", "");
    }
    
    
    public boolean isVentaEnCurso(){
        return this.panelVenta1.isVentaEnCurso();
    }
    
    
    @Override
    public String name() {
        return "ventas";
    }
    

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        panelVentasDia = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        jList1 = new javax.swing.JList<>();
        cbMostrarHis = new javax.swing.JComboBox<>();
        btNuevaVenta = new javax.swing.JButton();
        lTituloVenta = new javax.swing.JLabel();
        panelVenta1 = new com.lasopro.ministore.desktop.PanelVenta();

        setBackground(new java.awt.Color(255, 255, 255));

        panelVentasDia.setBackground(new java.awt.Color(255, 255, 255));
        panelVentasDia.setBorder(javax.swing.BorderFactory.createTitledBorder("Histórico de ventas"));

        jScrollPane1.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));

        jList1.addListSelectionListener(new javax.swing.event.ListSelectionListener() {
            public void valueChanged(javax.swing.event.ListSelectionEvent evt) {
                jList1ValueChanged(evt);
            }
        });
        jScrollPane1.setViewportView(jList1);

        cbMostrarHis.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Hoy", "Últimos 7 días", "Últimos 30 días", "Últimos 6 meses" }));
        cbMostrarHis.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        cbMostrarHis.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cbMostrarHisActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout panelVentasDiaLayout = new javax.swing.GroupLayout(panelVentasDia);
        panelVentasDia.setLayout(panelVentasDiaLayout);
        panelVentasDiaLayout.setHorizontalGroup(
            panelVentasDiaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(jScrollPane1)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, panelVentasDiaLayout.createSequentialGroup()
                .addContainerGap(16, Short.MAX_VALUE)
                .addComponent(cbMostrarHis, javax.swing.GroupLayout.PREFERRED_SIZE, 256, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
        panelVentasDiaLayout.setVerticalGroup(
            panelVentasDiaLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, panelVentasDiaLayout.createSequentialGroup()
                .addContainerGap()
                .addComponent(cbMostrarHis, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane1, javax.swing.GroupLayout.DEFAULT_SIZE, 798, Short.MAX_VALUE))
        );

        btNuevaVenta.setBackground(new java.awt.Color(0, 0, 153));
        btNuevaVenta.setFont(new java.awt.Font("Segoe UI", 0, 14)); // NOI18N
        btNuevaVenta.setForeground(new java.awt.Color(255, 255, 255));
        btNuevaVenta.setText("Nueva venta [+]");
        btNuevaVenta.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 5, 3, 5));
        btNuevaVenta.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btNuevaVentaActionPerformed(evt);
            }
        });

        lTituloVenta.setFont(new java.awt.Font("Noto Sans", 1, 18)); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(panelVentasDia, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(lTituloVenta, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btNuevaVenta, javax.swing.GroupLayout.PREFERRED_SIZE, 176, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(panelVenta1, javax.swing.GroupLayout.DEFAULT_SIZE, 950, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(panelVentasDia, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(btNuevaVenta)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(lTituloVenta, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                                .addGap(2, 2, 2)))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(panelVenta1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void btNuevaVentaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btNuevaVentaActionPerformed
        nuevaVenta();
    }//GEN-LAST:event_btNuevaVentaActionPerformed

    private void jList1ValueChanged(javax.swing.event.ListSelectionEvent evt) {//GEN-FIRST:event_jList1ValueChanged
        
        Venta venta = jList1.getSelectedValue();
        if(venta == null || evt.getValueIsAdjusting()){
            return;
        }
        
        int antes = enEspera.size();
        if(!ponerEnEspera()){
            return;
        }
        if(enEspera.size() > antes){
            Aviso.info("La venta en curso quedó en espera. Continúela con el botón de arriba.");
        }
        
        cargando = true;
        MinistoreDesktop.runInThread("Cargando datos de venta seleccionada...", ()->{
            try{
                this.panelVenta1.mostrarVenta(venta.info);
                this.lTituloVenta.setText(venta.titulo());
                this.panelVenta1.setVisible(true);
            }finally{
                SwingUtilities.invokeLater(() -> cargando = false);
            }
        });
    }//GEN-LAST:event_jList1ValueChanged

    private void cbMostrarHisActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cbMostrarHisActionPerformed
        llenarHistoricoVentas();
    }//GEN-LAST:event_cbMostrarHisActionPerformed


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btNuevaVenta;
    private javax.swing.JComboBox<String> cbMostrarHis;
    private javax.swing.JList<Venta> jList1;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JLabel lTituloVenta;
    private com.lasopro.ministore.desktop.PanelVenta panelVenta1;
    private javax.swing.JPanel panelVentasDia;
    // End of variables declaration//GEN-END:variables

    @Override
    public void refresh(){
        MinistoreDesktop.runInThread("Actualizando datos...",()->{
            _refresh();
        });
    }

    public void _refresh() {        
        this.panelVenta1.fullRefresh();
        actualizarBotones();
        this.llenarHistoricoVentas();
        boolean hayFel = false;
        try {
            hayFel = new FelDocumentos().disponible();
        } catch (RuntimeException e) {
            MinistoreDesktop.log.err("No se pudo consultar si hay FEL", e);
        }
        boolean mostrarFel = hayFel;
        SwingUtilities.invokeLater(() -> {
            btFel.setVisible(mostrarFel);
            this.panelVenta1.actualizarBotonFel();
        });
    }


    /**
     * Muestra una venta recién finalizada de la misma forma que al elegirla en
     * el histórico, para poder imprimirla con su número de recibo.
     */
    public void mostrarVentaFinalizada(Map<String,Object> info){
        this.panelVenta1.mostrarVenta(info);
        this.lTituloVenta.setText(new Venta(info).titulo());
        this.panelVenta1.setVisible(true);
        mostrarHistoricoSiCabe();
    }

    public void lightRefresh(){
        MinistoreDesktop.runInThread("Actualizando datos...",()->{
            this.panelVenta1.refresh();
            actualizarBotones();
            this.llenarHistoricoVentas();
        });
    }
    
    static class Venta{
        
        Map<String,Object> info;
        /** NIT o CUI de las FEL de la venta; null si no tiene. */
        private final String nitFel;
        
        Venta(Map<String,Object> info){
            this(info, null);
        }

        Venta(Map<String,Object> info, String nitFel){
            this.info = info;
            this.nitFel = nitFel;
        }

        String id() {
            return String.valueOf(info.get("id"));
        }

        /** El número de venta y el total se comparan desde el inicio; el NIT, en cualquier parte. */
        boolean coincide(String texto) {
            return texto.isEmpty() || id().startsWith(texto) || normalizarBusqueda(monto()).startsWith(texto)
                    || normalizarBusqueda(info.get("factura_nit") == null ? "" : info.get("factura_nit").toString()).contains(texto)
                    || nitFel != null && nitFel.contains(texto);
        }

        String fecha() {
            return info.get("fecha") instanceof Date d ? Util.formatFechaHora(d) : "";
        }

        String monto() {
            if (!(info.get("total") instanceof Number total)) {
                return "";
            }
            double descuento = info.get("descuento") instanceof Number d ? d.doubleValue() : 0;
            return Util.formatDecimal(total.doubleValue() - descuento);
        }

        String estado() {
            return info.get("estado") == null ? "" : info.get("estado").toString();
        }

        /** Encabezado de la venta que se está viendo. */
        String titulo() {
            Color color = Estilos.tonoEstado(estado()).texto;
            return "<html>Venta " + info.get("id") + " <span style='font-weight:normal;font-size:80%'>&nbsp;"
                    + fecha() + " &nbsp;<span style='color:" + Estilos.hex(color) + "'>" + estado()
                    + "</span></span></html>";
        }
        
    }
    
    
}
