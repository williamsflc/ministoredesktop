package com.lasopro.ministore.desktop;

import com.lasopro.ministore.util.DBUtils;
import com.lasopro.ministore.util.Log;
import com.lasopro.ministore.util.Resources;
import com.lasopro.ministore.util.Util;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 *
 * @author williams
 */
public class MinistoreDesktop {
    
    public static Log log;
    public static Image logo;
    private static MainFrame frame;
    private static User user;
    

    public static void main(String[] args) throws Exception {
        log = new Log();
        Estilos.instalar();

        if (Resources.needsInitialSetup()) {
            boolean[] setupCompleted = {false};
            SwingUtilities.invokeAndWait(() -> {
                DialogInitialSetup setup = new DialogInitialSetup(null);
                setupCompleted[0] = setup.showWizard();
            });
            if (!setupCompleted[0]) {
                return;
            }
        }

        startStorage();
        
        SwingUtilities.invokeLater(() -> {
            frame = new MainFrame();
            //set logo
            try {
                logo = ImageIO.read(new File(Resources.p("app.logo")));
                frame.setIconImage(logo);
                frame.setLogo(logo);
            } catch (Exception e) {
                System.out.println("No se pudo obtener el logo: "+e.getMessage());
            }
            
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            GraphicsDevice gd = GraphicsEnvironment
                    .getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice();

            
            SwingUtilities.invokeLater(() -> {
                DialogLogin login = new DialogLogin(frame, true);
                login.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
                login.setLocationRelativeTo(frame);
                login.setLocationByPlatform(true);
                MinistoreDesktop.user = login.login();
                frame.setUsuario(MinistoreDesktop.user);
                frame.displayPanel(frame.panelInicial());
            });
            
            boolean fullscreen = Resources.p("app.fullscreen") == null || Resources.p("app.fullscreen").equalsIgnoreCase("true");
            if(fullscreen){ 
                gd.setFullScreenWindow(frame);
            }else{
                frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
                frame.setVisible(true);
            }
            
        });
        
        
        
        
        
    }
    
     public static void startStorage() throws IOException{
        boolean schemaExists = false;

        Connection cnn = null;

        try{
            cnn = DBUtils.getConnection(Resources.getDsName());
        }catch(Exception err){
            JOptionPane.showMessageDialog(
                frame, 
                "No se pudo establecer la conexión a la base de datos:\n"
                    +"  - "+Resources.getDsName()+": "+ Resources.p(Resources.getDsName()+".jdbc.url")+"\n"
                    +"  - Error: " +err.getMessage(),
                "Error al conectar a la base de datos",
                JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }


        try {
            cnn.createStatement().execute("SELECT * FROM APP");
            schemaExists  = true;
        } catch (SQLException e) {
            //do nothing
        } finally{
            //Force close
            try{ cnn.close(); }catch(Throwable err){}
        }
        
        
        if(!schemaExists){
            log.info("El almacenamiento no existe, se crearan las tablas");
            DBUtils db = new DBUtils(log);
            String sql = Util.readIS(Files.newInputStream(Paths.get("res",Resources.p("app.db.type")+".schema.sql")));
            db.execute(Resources.getDsName(), sql);
        }else{
            log.info("Las tablas ya existen en el almacenamiento");
            agregarColumnaFecha("productos", "fecha_vencimiento");
            agregarColumnaFecha("historico_inventario", "fecha_pedido");
        }
        
    }

    /**
     * Agrega una columna DATE opcional a las bases de datos creadas antes de que
     * existiera. La sentencia es válida en todos los motores soportados.
     */
    private static void agregarColumnaFecha(String tabla, String columna) {
        try (Connection cnn = DBUtils.getConnection(Resources.getDsName());
                Statement st = cnn.createStatement()) {
            try {
                st.executeQuery("SELECT " + columna + " FROM " + tabla + " WHERE 1 = 0").close();
                return;
            } catch (SQLException e) {
                log.info("Se agregará la columna " + tabla + "." + columna);
            }
            st.execute("ALTER TABLE " + tabla + " ADD " + columna + " DATE");
        } catch (SQLException e) {
            log.err("No se pudo agregar la columna " + tabla + "." + columna, e);
            JOptionPane.showMessageDialog(
                frame,
                "No se pudo agregar la columna '" + columna + "' a la tabla " + tabla + ":\n"
                    + e.getMessage() + "\n\n"
                    + "No se podrán guardar cambios en esa tabla hasta que se agregue la columna.",
                "Error al actualizar la base de datos",
                JOptionPane.WARNING_MESSAGE);
        }
    }

    public static User getCurrentUser() {
        return user;
    }

    static MainFrame getMainFrame() {
        return frame;
    }
    
    public static void runInThread(Runnable r){
        runInThread("Actualizando...",r);
         
    }
    

    public static void runInThread(String message, Runnable r){
        new Thread(() -> {
            try {
                SwingUtilities.invokeLater(() -> getMainFrame().setMessageInLabel(message, "MESSAGE"));
                r.run();
                SwingUtilities.invokeLater(() -> getMainFrame().setMessageInLabel("", "CLEAR"));
            } catch (Throwable e) {
                SwingUtilities.invokeLater(() -> getMainFrame().setMessageInLabel(e.getMessage(), "WARNING"));
            }
        }).start();
    }

    public static void runInThreadLock(Runnable r) {
        runInThreadLock("Procesando...", r);
    }

    public static void runInThreadLock(String message, Runnable r) {
        MainFrame mainFrame = getMainFrame();
        new Thread(() -> {
            DialogLoading dialog = new DialogLoading(mainFrame, message);
            try {
                SwingUtilities.invokeLater(() -> dialog.setVisible(true));
                r.run();
            } catch (Throwable e) {
                SwingUtilities.invokeLater(() -> mainFrame.setMessageInLabel(e.getMessage(), "WARNING"));
            } finally {
                SwingUtilities.invokeLater(dialog::dispose);
            }
        }).start();
    }
    
}
