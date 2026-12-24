package com.lasopro.ministore.desktop;


import com.formdev.flatlaf.FlatLaf;
import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import com.lasopro.ministore.util.Resources;
import com.lasopro.ministore.util.Util;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Cursor;
import java.awt.RenderingHints;
import java.io.File;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 *
 * @author williams
 */
public class MainFrame extends javax.swing.JFrame {
    
    private static final java.util.logging.Logger logger = java.util.logging.Logger.getLogger(MainFrame.class.getName());
    private static final String UI_FONT_SIZE_KEY = "app.ui.font.size";
    private static final int DEFAULT_UI_FONT_SIZE = 13;
    
    /*private PanelInventory inventario;
    private PanelVentas ventas;
    private PanelProveedores proveedores;
    private PanelCategoria categorias;
    private PanelClientes clientes;
    private PanelReportes reportes;
    private PanelUsuarios usuarios;
    private PanelConfig config;*/
    private Timer loadingTimer;
    private final SpinnerIcon loadingIcon = new SpinnerIcon();
    private Map<String,PanelInterface> panelMap;
    private Map<String,Boolean> panelStarted;
    private PanelInterface currentPanel;
    private User usuario;
    private final javax.swing.JToggleButton tbInicio = new javax.swing.JToggleButton("Inicio");
    private static final int MARGEN_MENU = 7;
    private static final String TEXTO_MENU = "textoMenu";
    
    
    
    /**
     * Creates new form MainFrame
     */
    public MainFrame() {
        setUIStyles();
        initComponents();
        configurarIconosNavegacion();
        construirVentana();
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                ajustarMenu();
            }
        });
        this.panelMap = new HashMap<>();
        mostrarNombreAplicacion(false);
        this.setTitle(Resources.p("app.name"));
        panelvisible.setLayout(new BoxLayout(panelvisible,BoxLayout.Y_AXIS));
        iniciarHora();
        configurarLabelUsuario();
    }

    private void configurarIconosNavegacion() {
        bgTop.add(tbInicio);
        tbInicio.addActionListener(e -> displayPanel("inicio"));
        setNavigationIcon(tbInicio, NavigationIcon.Type.HOME);
        setNavigationIcon(tbInventory, NavigationIcon.Type.INVENTORY);
        setNavigationIcon(tbVentas, NavigationIcon.Type.SALES);
        setNavigationIcon(tbProveedores, NavigationIcon.Type.SUPPLIERS);
        setNavigationIcon(tbCategorias, NavigationIcon.Type.CATEGORIES);
        setNavigationIcon(tbClientes, NavigationIcon.Type.CLIENTS);
        setNavigationIcon(tbReportes, NavigationIcon.Type.REPORTS);
        setNavigationIcon(tbUsuarios, NavigationIcon.Type.USERS);
        setNavigationIcon(tbConfig, NavigationIcon.Type.CONFIG);
        lUsuario.setIcon(new NavigationIcon(NavigationIcon.Type.PROFILE));
        setNavigationIcon(jButton2, NavigationIcon.Type.CALCULATOR);
        setNavigationIcon(jButton1, NavigationIcon.Type.EXIT);
    }

    private void setNavigationIcon(AbstractButton button, NavigationIcon.Type type) {
        button.setIcon(new NavigationIcon(type));
    }

    /**
     * Menú lateral a la izquierda, contenido al centro y barra de estado abajo.
     * Se hace fuera de initComponents para no interferir con el editor de NetBeans.
     */
    private void construirVentana() {
        AbstractButton[] opciones = {tbInicio, tbInventory, tbVentas, tbProveedores, tbCategorias,
            tbClientes, tbReportes, tbUsuarios, tbConfig};

        jPanel1.removeAll();
        jPanel1.setLayout(new BoxLayout(jPanel1, BoxLayout.Y_AXIS));
        jPanel1.setPreferredSize(null);
        jPanel1.setBackground(Estilos.MENU);
        jPanel1.setBorder(BorderFactory.createEmptyBorder(16, 10, 10, 10));

        Estilos.normalizar(lbTopMessage);
        Estilos.estilo(lbTopMessage, "font:bold +3;foreground:#FFFFFF");
        lbTopMessage.setIconTextGap(10);
        lbTopMessage.setHorizontalAlignment(SwingConstants.LEFT);
        lbTopMessage.setAlignmentX(0f);
        jPanel1.add(lbTopMessage);
        jPanel1.add(Box.createVerticalStrut(16));
        for (AbstractButton b : opciones) {
            agregarAlMenu(b);
        }
        jPanel1.add(Box.createVerticalGlue());

        Estilos.normalizar(lUsuario);
        lUsuario.setOpaque(false);
        lUsuario.setHorizontalAlignment(SwingConstants.LEFT);
        lUsuario.setIconTextGap(10);
        lUsuario.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        Estilos.estilo(lUsuario, "foreground:" + Estilos.hex(Estilos.MENU_TEXTO));
        lUsuario.setAlignmentX(0f);
        jPanel1.add(lUsuario);
        jButton2.setText("Calculadora");
        agregarAlMenu(jButton2);
        agregarAlMenu(jButton1);

        Estilos.normalizar(lHora);
        Estilos.normalizar(labelMessage);
        Estilos.normalizar(btRefresh);
        btRefresh.setText("Actualizar");
        btRefresh.setIcon(new NavigationIcon(NavigationIcon.Type.REFRESH));
        labelMessage.setMinimumSize(new java.awt.Dimension(0, 0));
        JPanel estado = Estilos.barra(labelMessage, null, lHora, btRefresh);
        estado.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Estilos.BORDE),
                BorderFactory.createEmptyBorder(6, Estilos.MARGEN, 6, Estilos.MARGEN)));

        panelvisible.setBorder(null);
        panelvisible.setBackground(Estilos.FONDO);
        getContentPane().removeAll();
        getContentPane().setLayout(new BorderLayout());
        getContentPane().setBackground(Estilos.FONDO);
        getContentPane().add(jPanel1, BorderLayout.WEST);
        getContentPane().add(panelvisible, BorderLayout.CENTER);
        getContentPane().add(estado, BorderLayout.SOUTH);
    }

    /** En ventanas angostas el menú muestra solo iconos; en ventanas bajas, filas más juntas. */
    private void ajustarMenu() {
        boolean angosto = getWidth() < 1200 * Estilos.escalaLetra();
        AbstractButton[] botones = {tbInicio, tbInventory, tbVentas, tbProveedores, tbCategorias,
            tbClientes, tbReportes, tbUsuarios, tbConfig, jButton2, jButton1};
        for (AbstractButton b : botones) {
            if (b.getClientProperty(TEXTO_MENU) == null) {
                b.putClientProperty(TEXTO_MENU, b.getText());
            }
            String texto = (String) b.getClientProperty(TEXTO_MENU);
            b.setText(angosto ? "" : texto);
            b.setToolTipText(angosto ? texto : null);
            Estilos.deMenu(b, MARGEN_MENU);
        }
        mostrarNombreAplicacion(angosto);
        lUsuario.setText(angosto || usuario == null ? "" : usuario.getNombre());
        if (jPanel1.getPreferredSize().height > getContentPane().getHeight() - 45) {
            for (AbstractButton b : botones) {
                Estilos.deMenu(b, 2);
            }
        }
        jPanel1.revalidate();
        jPanel1.repaint();
    }

    private void agregarAlMenu(AbstractButton b) {
        Estilos.normalizar(b);
        Estilos.deMenu(b, MARGEN_MENU);
        jPanel1.add(b);
        jPanel1.add(Box.createVerticalStrut(2));
    }

    private void mostrarNombreAplicacion(boolean soloLogo) {
        String nombre = Resources.p("app.name");
        lbTopMessage.setToolTipText(soloLogo ? nombre : null);
        if (soloLogo) {
            lbTopMessage.setText("");
            return;
        }
        this.lbTopMessage.setText("<html>" + (nombre == null ? "" : nombre)
                + "<br><span style='font-weight:normal;font-size:80%'>MiniStore by Lasopro</span></html>");
    }
    
    
    public void displayPanel(String name){
        
        PanelInterface panel = panelMap.get(name);
        
        if(panel == null){
            switch(name){
                case "inicio" -> {
                    panel = new PanelInicio();
                }case "inventario" -> {
                    panel = new PanelInventory();
                }case "ventas" -> { 
                    panel = new PanelVentas();
                }case "proveedores" -> {
                    panel = new PanelProveedores();
                }case "categorias" -> {
                    panel = new PanelCategoria();
                }case "clientes" -> {
                    panel = new PanelClientes();
                }case "reportes" -> {
                    panel = new PanelReportes();
                }case "usuarios" -> {
                    panel = new PanelUsuarios();
                }case "config" -> {
                    panel = new PanelConfig();
                }default -> {
                    throw new RuntimeException("Panel no soportado");
                }
            }
        }

        currentPanel = panel;
        opcionDeMenu(name).setSelected(true);
        
        //Los datos se actualizan cada vez que aparece el panel. En configuración
        //no, para no perder los cambios que aún no se han guardado
        boolean nuevo = panelMap.put(name, panel) == null;
        if(nuevo || !"config".equals(name)){
            refreshPanel(name);
        }
        
        this.panelvisible.removeAll();
        this.panelvisible.add((JComponent)panel);
        this.panelvisible.repaint();
        this.panelvisible.updateUI();
        
    }
    
    
    PanelInterface getPanel(String name){
        return panelMap.get(name);
    }

    private boolean esAdministrador(){
        return usuario != null && "Administrador".equalsIgnoreCase(usuario.getTipo());
    }

    /** Primera pantalla después de iniciar sesión, según el rol. */
    String panelInicial(){
        return esAdministrador() ? "inicio" : "ventas";
    }

    /** Avisa si al cerrar se perdería una venta sin finalizar. */
    private boolean hayVentasPendientes(){
        if(panelMap == null || !(panelMap.get("ventas") instanceof PanelVentas ventas) || !ventas.hayVentasPendientes()){
            return false;
        }
        JOptionPane.showMessageDialog(this,"Hay ventas en curso o en espera, por favor finalícelas o abórtelas antes de cerrar la aplicación.");
        return true;
    }

    @Override
    protected void processWindowEvent(java.awt.event.WindowEvent e){
        if(e.getID() == java.awt.event.WindowEvent.WINDOW_CLOSING && hayVentasPendientes()){
            return;
        }
        super.processWindowEvent(e);
    }

    private AbstractButton opcionDeMenu(String panel) {
        return switch (panel) {
            case "inicio" -> tbInicio;
            case "inventario" -> tbInventory;
            case "proveedores" -> tbProveedores;
            case "categorias" -> tbCategorias;
            case "clientes" -> tbClientes;
            case "reportes" -> tbReportes;
            case "usuarios" -> tbUsuarios;
            case "config" -> tbConfig;
            default -> tbVentas;
        };
    }

    private void configurarLabelUsuario() {
        lUsuario.setCursor(new Cursor(Cursor.HAND_CURSOR));
        lUsuario.setToolTipText("Clic para cambiar contraseña");
        lUsuario.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                abrirDialogoCambiarPassword();
            }
        });
    }

    private void abrirDialogoCambiarPassword() {
        if (MinistoreDesktop.getCurrentUser() == null) {
            return;
        }
        DialogCambiarPassword dialog = new DialogCambiarPassword(this);
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }
    
    
    public static final void setUIStyles() {
        Estilos.aplicarFuente(getUIFontSize());
    }

    private static int getUIFontSize() {
        String configuredSize = Resources.p(UI_FONT_SIZE_KEY);
        if (configuredSize == null || configuredSize.isBlank()) {
            return DEFAULT_UI_FONT_SIZE;
        }
        try {
            int size = Integer.parseInt(configuredSize.trim());
            return size > 0 ? size : DEFAULT_UI_FONT_SIZE;
        } catch (NumberFormatException e) {
            logger.warning("Tamaño de fuente de interfaz inválido: " + configuredSize);
            return DEFAULT_UI_FONT_SIZE;
        }
    }
    
    
    public void setUsuario(User user){
        this.usuario = user;
        ajustarMenu();
        setMode(user.getTipo());
    }
    
    
    public void setMode(String mode){
        this.tbInicio.setVisible(mode.equalsIgnoreCase("Administrador"));
        if(mode.equalsIgnoreCase("Administrador")){
            this.tbCategorias.setVisible(true);
            this.tbClientes.setVisible(true);
            this.tbInventory.setVisible(true);
            this.tbProveedores.setVisible(true);
            this.tbVentas.setVisible(true);
            this.tbReportes.setVisible(true);
            this.tbUsuarios.setVisible(true);
            this.tbConfig.setVisible(true);
        }else{
            this.tbCategorias.setVisible(false);
            this.tbClientes.setVisible(true);
            this.tbInventory.setVisible(false);
            this.tbProveedores.setVisible(false);
            this.tbVentas.setVisible(true);
            this.tbReportes.setVisible(false);
            this.tbUsuarios.setVisible(false);
            this.tbConfig.setVisible(false);
        }
    }
    
    
    public void refreshAll(){
        panelMap.forEach((k,v)->{ refreshPanel(k); });
    }
    
    public void refreshPanel(String panelName) {
        PanelInterface panel = this.panelMap.get(panelName);
        if (panel != null) {
            panel.refresh();
        }
    }
   
    
    
    public void setLogo(Image logo){
        if(logo == null) return;
        ImageIcon imagen = new ImageIcon(logo.getScaledInstance(38, 38, Image.SCALE_SMOOTH));
        // Sobre un recuadro claro para que se distinga en el menú oscuro
        lbTopMessage.setIcon(new Icon() {
            @Override
            public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Estilos.FONDO);
                g2.fillRoundRect(x, y, 46, 46, 14, 14);
                imagen.paintIcon(c, g2, x + 4, y + 4);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return 46;
            }

            @Override
            public int getIconHeight() {
                return 46;
            }
        });
    }

    public void refreshAppConfig() {
        setUIStyles();
        FlatLaf.updateUI();
        // Los paneles que no están a la vista no pertenecen a ninguna ventana
        panelMap.values().forEach(p -> SwingUtilities.updateComponentTreeUI((JComponent) p));
        construirVentana();
        revalidate();
        repaint();
        ajustarMenu();
        try {
            setLogo(ImageIO.read(new File(Resources.p("app.logo"))));
        } catch (Exception e) {
            System.out.println("No se pudo obtener el logo: " + e.getMessage());
        }
        refreshPanel("ventas");
        refreshPanel("inventario");
    }
    
    private final void iniciarHora(){
        new Timer(1000,(e)->{
            StringBuilder sb = new StringBuilder("<html>");
            Calendar c = Calendar.getInstance();
            int dow = c.get(Calendar.DAY_OF_WEEK);
            switch(dow){
                case 1 -> sb.append("Domingo");
                case 2 -> sb.append("Lunes");
                case 3 -> sb.append("Martes");
                case 4 -> sb.append("Miércoles");
                case 5 -> sb.append("Jueves");
                case 6 -> sb.append("Viernes");
                case 7 -> sb.append("Sábado");
            }
            sb.append(" ");
            sb.append(c.get(Calendar.DAY_OF_MONTH));
            sb.append(" de ");
            
            switch(c.get(Calendar.MONTH)){
                case 0  -> sb.append("Enero");
                case 1  -> sb.append("Febrero");
                case 2  -> sb.append("Marzo");
                case 3  -> sb.append("Abril");
                case 4  -> sb.append("Mayo");
                case 5  -> sb.append("Junio");
                case 6  -> sb.append("Julio");
                case 7  -> sb.append("Agosto");
                case 8  -> sb.append("Septiembre");
                case 9 -> sb.append("Octubre");
                case 10 -> sb.append("Noviembre");
                case 11 -> sb.append("Diciembre");
            }
            sb.append(" de ");
            sb.append(c.get(Calendar.YEAR));
            sb.append("  <b>");
            sb.append(Util.dateTimeToInternalFormat(c.getTime()).substring(11));
            sb.append("</b></html>");
            lHora.setText(sb.toString());
            
        }).start();
    }

    /**
     * 
     * @param message
     * @param type ERROR, MESSAGE, WARNING, CLEAR
     */
    public void setMessageInLabel(String message, String type){
        labelMessage.setForeground("WARNING".equals(type) ? Estilos.PELIGRO : Estilos.TEXTO_SUAVE);
        switch (type) {
            case "MESSAGE" -> startLoadingMessage(message);
            case "CLEAR" -> stopLoadingMessage();
            case "WARNING" -> {
                stopLoadingMessage();
                labelMessage.setText(message);
            }
            default -> {
                stopLoadingMessage();
                labelMessage.setText(message);
            }
        }
    }

    private void startLoadingMessage(String message) {
        stopLoadingMessage();
        labelMessage.setIcon(loadingIcon);
        labelMessage.setText(" " + message);
        loadingTimer = new Timer(80, e -> {
            loadingIcon.advance();
            labelMessage.repaint();
        });
        loadingTimer.start();
    }

    private void stopLoadingMessage() {
        if (loadingTimer != null) {
            loadingTimer.stop();
            loadingTimer = null;
        }
        labelMessage.setIcon(null);
        labelMessage.setText("");
    }

    private static final class SpinnerIcon implements Icon {
        private static final int SIZE = 18;
        private static final Color COLOR = Estilos.PRIMARIO;
        private int angle;

        void advance() {
            angle = (angle + 35) % 360;
        }

        @Override
        public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(COLOR);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawArc(x + 2, y + 2, SIZE - 4, SIZE - 4, angle, 270);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return SIZE;
        }

        @Override
        public int getIconHeight() {
            return SIZE;
        }
    }
    

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        bgTop = new javax.swing.ButtonGroup();
        panelvisible = new javax.swing.JPanel();
        jPanel1 = new javax.swing.JPanel();
        lbTopMessage = new javax.swing.JLabel();
        tbVentas = new javax.swing.JToggleButton();
        tbInventory = new javax.swing.JToggleButton();
        jButton1 = new javax.swing.JButton();
        tbProveedores = new javax.swing.JToggleButton();
        tbCategorias = new javax.swing.JToggleButton();
        tbClientes = new javax.swing.JToggleButton();
        lUsuario = new javax.swing.JLabel();
        jButton2 = new javax.swing.JButton();
        tbReportes = new javax.swing.JToggleButton();
        tbUsuarios = new javax.swing.JToggleButton();
        tbConfig = new javax.swing.JToggleButton();
        lHora = new javax.swing.JLabel();
        labelMessage = new javax.swing.JLabel();
        btRefresh = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setBackground(new java.awt.Color(255, 255, 255));

        panelvisible.setBackground(new java.awt.Color(255, 255, 255));
        panelvisible.setBorder(new javax.swing.border.LineBorder(new java.awt.Color(135, 170, 206), 1, true));
        panelvisible.setAlignmentX(0.0F);
        panelvisible.setAlignmentY(0.0F);
        panelvisible.setMinimumSize(new java.awt.Dimension(0, 40));

        javax.swing.GroupLayout panelvisibleLayout = new javax.swing.GroupLayout(panelvisible);
        panelvisible.setLayout(panelvisibleLayout);
        panelvisibleLayout.setHorizontalGroup(
            panelvisibleLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        panelvisibleLayout.setVerticalGroup(
            panelvisibleLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 794, Short.MAX_VALUE)
        );

        jPanel1.setBackground(new java.awt.Color(255, 255, 255));
        jPanel1.setAlignmentX(0.0F);
        jPanel1.setAlignmentY(0.0F);
        jPanel1.setMinimumSize(new java.awt.Dimension(0, 45));
        jPanel1.setPreferredSize(new java.awt.Dimension(1040, 45));

        lbTopMessage.setFont(new java.awt.Font("Segoe UI", 0, 18)); // NOI18N
        lbTopMessage.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lbTopMessage.setText("MINISTORE");

        tbVentas.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbVentas);
        tbVentas.setForeground(new java.awt.Color(50, 50, 50));
        tbVentas.setSelected(true);
        tbVentas.setText("Ventas");
        tbVentas.setToolTipText("Ventas");
        tbVentas.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbVentas.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbVentas.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbVentasActionPerformed(evt);
            }
        });

        tbInventory.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbInventory);
        tbInventory.setForeground(new java.awt.Color(50, 50, 50));
        tbInventory.setText("Inventario");
        tbInventory.setToolTipText("Inventario");
        tbInventory.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbInventory.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbInventory.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbInventoryActionPerformed(evt);
            }
        });

        jButton1.setBackground(new java.awt.Color(255, 0, 0));
        jButton1.setForeground(new java.awt.Color(255, 255, 255));
        jButton1.setText("Salir");
        jButton1.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        jButton1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton1ActionPerformed(evt);
            }
        });

        tbProveedores.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbProveedores);
        tbProveedores.setForeground(new java.awt.Color(50, 50, 50));
        tbProveedores.setText("Proveedores");
        tbProveedores.setToolTipText("Proveedores");
        tbProveedores.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbProveedores.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbProveedores.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbProveedoresActionPerformed(evt);
            }
        });

        tbCategorias.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbCategorias);
        tbCategorias.setForeground(new java.awt.Color(50, 50, 50));
        tbCategorias.setText("Categorías");
        tbCategorias.setToolTipText("Categorías");
        tbCategorias.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbCategorias.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbCategorias.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbCategoriasActionPerformed(evt);
            }
        });

        tbClientes.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbClientes);
        tbClientes.setForeground(new java.awt.Color(50, 50, 50));
        tbClientes.setText("Clientes");
        tbClientes.setToolTipText("Clientes");
        tbClientes.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbClientes.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbClientes.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbClientesActionPerformed(evt);
            }
        });

        lUsuario.setBackground(new java.awt.Color(196, 216, 236));
        lUsuario.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lUsuario.setText("Usuario");
        lUsuario.setOpaque(true);

        jButton2.setBackground(new java.awt.Color(196, 216, 236));
        jButton2.setFont(new java.awt.Font("Noto Sans", 0, 18)); // NOI18N
        jButton2.setIcon(new javax.swing.ImageIcon(getClass().getResource("/keys.png"))); // NOI18N
        jButton2.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 1, 1, 1));
        jButton2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jButton2ActionPerformed(evt);
            }
        });

        tbReportes.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbReportes);
        tbReportes.setForeground(new java.awt.Color(50, 50, 50));
        tbReportes.setText("Reportes");
        tbReportes.setToolTipText("Reportes");
        tbReportes.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbReportes.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbReportes.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbReportesActionPerformed(evt);
            }
        });

        tbUsuarios.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbUsuarios);
        tbUsuarios.setForeground(new java.awt.Color(50, 50, 50));
        tbUsuarios.setText("Usuarios");
        tbUsuarios.setToolTipText("Usuarios");
        tbUsuarios.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbUsuarios.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbUsuarios.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbUsuariosActionPerformed(evt);
            }
        });

        tbConfig.setBackground(new java.awt.Color(135, 170, 206));
        bgTop.add(tbConfig);
        tbConfig.setForeground(new java.awt.Color(50, 50, 50));
        tbConfig.setText("Configuración");
        tbConfig.setToolTipText("Configuración");
        tbConfig.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tbConfig.setMargin(new java.awt.Insets(0, 0, 0, 0));
        tbConfig.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                tbConfigActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addComponent(tbInventory, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(tbVentas, javax.swing.GroupLayout.PREFERRED_SIZE, 94, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(tbProveedores, javax.swing.GroupLayout.PREFERRED_SIZE, 91, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(tbCategorias, javax.swing.GroupLayout.PREFERRED_SIZE, 91, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(tbClientes, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(tbReportes, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(tbUsuarios, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(tbConfig, javax.swing.GroupLayout.PREFERRED_SIZE, 90, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbTopMessage, javax.swing.GroupLayout.DEFAULT_SIZE, 164, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lUsuario, javax.swing.GroupLayout.PREFERRED_SIZE, 119, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton2, javax.swing.GroupLayout.PREFERRED_SIZE, 48, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jButton1)
                .addContainerGap())
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(tbProveedores, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(tbCategorias, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(tbClientes, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jButton1, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(jButton2, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(tbReportes, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(tbUsuarios, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(tbConfig, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, jPanel1Layout.createSequentialGroup()
                .addGap(2, 2, 2)
                .addComponent(lbTopMessage, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
            .addComponent(lUsuario, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(tbVentas, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(tbInventory, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );

        lHora.setFont(new java.awt.Font("Noto Sans", 0, 14)); // NOI18N
        lHora.setText("Hora");

        labelMessage.setText("--");

        btRefresh.setIcon(new javax.swing.ImageIcon(getClass().getResource("/refresh.png"))); // NOI18N
        btRefresh.setToolTipText("Actualizar");
        btRefresh.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                btRefreshActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addGap(14, 14, 14)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(labelMessage, javax.swing.GroupLayout.PREFERRED_SIZE, 510, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(lHora, javax.swing.GroupLayout.PREFERRED_SIZE, 364, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(btRefresh))
                    .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, 1160, Short.MAX_VALUE)
                    .addComponent(panelvisible, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(16, 16, 16))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGap(12, 12, 12)
                .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 43, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelvisible, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                    .addComponent(btRefresh, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(labelMessage, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(lHora, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addGap(3, 3, 3))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void tbInventoryActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbInventoryActionPerformed
        displayPanel("inventario");
    }//GEN-LAST:event_tbInventoryActionPerformed

    private void tbVentasActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbVentasActionPerformed
        displayPanel("ventas");
    }//GEN-LAST:event_tbVentasActionPerformed

    private void jButton1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton1ActionPerformed
        
        if(hayVentasPendientes()){
            return;
        }
        
        
        int res = JOptionPane.showConfirmDialog(this, "¿Desea cerrar la aplicación?", "Confirmación cerrar", JOptionPane.YES_NO_OPTION);
        
        if(res == JOptionPane.YES_OPTION){
            System.exit(0);
        }
        
        
    }//GEN-LAST:event_jButton1ActionPerformed

    private void tbProveedoresActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbProveedoresActionPerformed
        displayPanel("proveedores");
    }//GEN-LAST:event_tbProveedoresActionPerformed

    private void tbCategoriasActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbCategoriasActionPerformed
        displayPanel("categorias");
    }//GEN-LAST:event_tbCategoriasActionPerformed

    private void tbClientesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbClientesActionPerformed
        displayPanel("clientes");
    }//GEN-LAST:event_tbClientesActionPerformed

    private void jButton2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jButton2ActionPerformed
        Calc.showCalc();
    }//GEN-LAST:event_jButton2ActionPerformed

    private void tbReportesActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbReportesActionPerformed
        displayPanel("reportes");
    }//GEN-LAST:event_tbReportesActionPerformed

    private void tbUsuariosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbUsuariosActionPerformed
        displayPanel("usuarios");
    }//GEN-LAST:event_tbUsuariosActionPerformed

    private void tbConfigActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_tbConfigActionPerformed
        displayPanel("config");
    }//GEN-LAST:event_tbConfigActionPerformed

    private void btRefreshActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_btRefreshActionPerformed
        if(currentPanel!=null) refreshPanel(currentPanel.name());
    }//GEN-LAST:event_btRefreshActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.ButtonGroup bgTop;
    private javax.swing.JButton btRefresh;
    private javax.swing.JButton jButton1;
    private javax.swing.JButton jButton2;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JLabel lHora;
    private javax.swing.JLabel lUsuario;
    private javax.swing.JLabel labelMessage;
    private javax.swing.JLabel lbTopMessage;
    private javax.swing.JPanel panelvisible;
    private javax.swing.JToggleButton tbCategorias;
    private javax.swing.JToggleButton tbClientes;
    private javax.swing.JToggleButton tbConfig;
    private javax.swing.JToggleButton tbInventory;
    private javax.swing.JToggleButton tbProveedores;
    private javax.swing.JToggleButton tbReportes;
    private javax.swing.JToggleButton tbUsuarios;
    private javax.swing.JToggleButton tbVentas;
    // End of variables declaration//GEN-END:variables





}
