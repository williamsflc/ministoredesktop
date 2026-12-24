package com.lasopro.ministore.desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Aviso breve dentro de la ventana principal: no hay que aceptarlo, se cierra
 * solo (o con un clic) y no interrumpe lo que se está haciendo.
 */
final class Aviso extends JPanel {

    private static final int DURACION_MS = 7000;
    private static Aviso actual;
    private final Timer cierre = new Timer(DURACION_MS, e -> cerrar());

    private Aviso(String titulo, String detalle, Estilos.Tono tono) {
        super(new BorderLayout(0, 2));
        setBackground(tono.fondo);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(tono.texto),
                BorderFactory.createEmptyBorder(12, 18, 12, 18)));
        add(etiqueta(titulo, detalle == null ? "font:bold" : "font:+0", tono.texto), BorderLayout.NORTH);
        if (detalle != null) {
            add(etiqueta(detalle, "font:bold +8", tono.texto), BorderLayout.CENTER);
        }
        setToolTipText("Clic para cerrar");
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                cerrar();
            }
        });
        cierre.setRepeats(false);
    }

    private static JLabel etiqueta(String texto, String estilo, Color color) {
        JLabel l = new JLabel(texto);
        Estilos.estilo(l, estilo);
        l.setForeground(color);
        return l;
    }

    static void exito(String titulo, String detalle) {
        mostrar(titulo, detalle, Estilos.Tono.EXITO);
    }

    static void info(String titulo) {
        mostrar(titulo, null, Estilos.Tono.INFO);
    }

    /** Se puede llamar desde cualquier hilo. */
    private static void mostrar(String titulo, String detalle, Estilos.Tono tono) {
        SwingUtilities.invokeLater(() -> {
            MainFrame ventana = MinistoreDesktop.getMainFrame();
            if (ventana == null) {
                return;
            }
            if (actual != null) {
                actual.cerrar();
            }
            actual = new Aviso(titulo, detalle, tono);
            JLayeredPane capas = ventana.getLayeredPane();
            capas.add(actual, JLayeredPane.POPUP_LAYER);
            Dimension d = actual.getPreferredSize();
            // Abajo, por encima de la barra de estado: no tapa títulos ni botones
            actual.setBounds(Math.max(0, (capas.getWidth() - d.width) / 2),
                    Math.max(0, capas.getHeight() - d.height - 64), d.width, d.height);
            actual.validate();
            actual.repaint();
            actual.cierre.start();
        });
    }

    private void cerrar() {
        cierre.stop();
        if (getParent() instanceof JLayeredPane capas) {
            capas.remove(this);
            capas.repaint(getBounds());
        }
        if (actual == this) {
            actual = null;
        }
    }
}
