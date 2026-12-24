package com.lasopro.ministore.desktop;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.ObjIntConsumer;
import java.util.Map;
import javax.swing.JComponent;

/**
 * Botones − y + a la izquierda de cada producto del comprobante. Van en una
 * columna aparte del texto, por lo que no salen en la impresión.
 */
final class BotonesCantidad extends JComponent {

    private static final int ANCHO = 20;
    private static final int SEPARACION = 3;
    private final MapListTextPane comprobante;
    private int filaActiva = -1;
    private int botonActivo = -1;

    /** @param alCambiar recibe el producto y -1 o +1 */
    BotonesCantidad(MapListTextPane comprobante, ObjIntConsumer<Map<String, Object>> alCambiar) {
        this.comprobante = comprobante;
        comprobante.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                actualizar();
            }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                activar(e);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                filaActiva = -1;
                botonActivo = -1;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                activar(e);
                if (filaActiva >= 0) {
                    alCambiar.accept(comprobante.getData().get(filaActiva), botonActivo == 0 ? -1 : 1);
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        setToolTipText("");
    }

    void actualizar() {
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(2 * ANCHO + 3 * SEPARACION, comprobante.getHeight());
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        return filaActiva < 0 ? null : botonActivo == 0 ? "Quitar una unidad" : "Agregar una unidad";
    }

    private Rectangle boton(int fila, int boton) {
        Rectangle r = comprobante.lineaDeProducto(fila);
        return r == null ? null
                : new Rectangle(SEPARACION + boton * (ANCHO + SEPARACION), r.y, ANCHO, r.height - 1);
    }

    private void activar(MouseEvent e) {
        filaActiva = -1;
        botonActivo = -1;
        for (int i = 0; i < comprobante.getData().size(); i++) {
            for (int b = 0; b < 2; b++) {
                Rectangle r = boton(i, b);
                if (r != null && r.contains(e.getPoint())) {
                    filaActiva = i;
                    botonActivo = b;
                }
            }
        }
        setCursor(Cursor.getPredefinedCursor(filaActiva >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(Estilos.FONDO);
        g.fillRect(0, 0, getWidth(), getHeight());
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i = 0; i < comprobante.getData().size(); i++) {
            for (int b = 0; b < 2; b++) {
                Rectangle r = boton(i, b);
                if (r == null) {
                    continue;
                }
                boolean activo = i == filaActiva && b == botonActivo;
                g2.setColor(activo ? Estilos.PRIMARIO : Estilos.PRIMARIO_SUAVE);
                g2.fillRoundRect(r.x, r.y, r.width, r.height, 6, 6);
                g2.setColor(activo ? Estilos.FONDO : Estilos.PRIMARIO_OSCURO);
                int cx = r.x + r.width / 2;
                int cy = r.y + r.height / 2;
                g2.fillRect(cx - 4, cy, 9, 1);
                if (b == 1) {
                    g2.fillRect(cx, cy - 4, 1, 9);
                }
            }
        }
        g2.dispose();
    }
}
