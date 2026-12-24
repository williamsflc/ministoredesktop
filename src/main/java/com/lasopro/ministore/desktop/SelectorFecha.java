package com.lasopro.ministore.desktop;

import com.formdev.flatlaf.FlatClientProperties;
import com.lasopro.ministore.util.Util;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

/**
 * Agrega a un campo de fecha un botón que abre un calendario. La fecha se puede
 * seguir escribiendo; Alt+Abajo también abre el calendario.
 */
final class SelectorFecha {

    private static final String[] MESES = {"Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"};
    private static final String[] DIAS = {"Lu", "Ma", "Mi", "Ju", "Vi", "Sá", "Do"};

    private final JTextField campo;
    private final JPopupMenu popup = new JPopupMenu();
    private final JLabel titulo = new JLabel("", SwingConstants.CENTER);
    private final JPanel dias = new JPanel(new GridLayout(0, 7, 2, 2));
    private YearMonth mes;

    /** Debe llamarse después de Estilos.normalizar. */
    static void instalar(JTextField campo) {
        new SelectorFecha(campo);
    }

    private SelectorFecha(JTextField campo) {
        this.campo = campo;
        JButton abrir = new JButton(new NavigationIcon(NavigationIcon.Type.CALENDAR));
        abrir.setToolTipText("Elegir en el calendario");
        abrir.setFocusable(false);
        abrir.addActionListener(e -> mostrar());
        campo.putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, abrir);
        campo.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, InputEvent.ALT_DOWN_MASK), "calendario");
        campo.getActionMap().put("calendario", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                mostrar();
            }
        });

        JPanel norte = new JPanel(new BorderLayout(4, 0));
        norte.setOpaque(false);
        norte.add(grupo(boton("«", "Año anterior", () -> mover(-12)), boton("‹", "Mes anterior", () -> mover(-1))), BorderLayout.WEST);
        norte.add(titulo, BorderLayout.CENTER);
        norte.add(grupo(boton("›", "Mes siguiente", () -> mover(1)), boton("»", "Año siguiente", () -> mover(12))), BorderLayout.EAST);
        Estilos.estilo(titulo, "font:bold");
        dias.setOpaque(false);

        JPanel sur = new JPanel(new BorderLayout());
        sur.setOpaque(false);
        sur.add(boton("Hoy", null, () -> elegir(LocalDate.now())), BorderLayout.WEST);
        sur.add(boton("Borrar", null, () -> elegir(null)), BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(Estilos.FONDO);
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(norte, BorderLayout.NORTH);
        panel.add(dias, BorderLayout.CENTER);
        panel.add(sur, BorderLayout.SOUTH);
        popup.setBorder(BorderFactory.createLineBorder(Estilos.BORDE));
        popup.add(panel);
    }

    private static JPanel grupo(JButton... botones) {
        JPanel p = new JPanel(new GridLayout(1, 0, 2, 0));
        p.setOpaque(false);
        for (JButton b : botones) {
            p.add(b);
        }
        return p;
    }

    private static JButton boton(String texto, String ayuda, Runnable accion) {
        JButton b = new JButton(texto);
        b.setToolTipText(ayuda);
        b.setFocusable(false);
        b.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        b.addActionListener(e -> accion.run());
        return b;
    }

    private LocalDate fechaDelCampo() {
        try {
            return Util.parseFecha(campo.getText());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private void mostrar() {
        if (!campo.isEnabled() || !campo.isEditable()) {
            return;
        }
        LocalDate actual = fechaDelCampo();
        mes = YearMonth.from(actual == null ? LocalDate.now() : actual);
        llenar();
        popup.show(campo, 0, campo.getHeight());
    }

    private void mover(int meses) {
        mes = mes.plusMonths(meses);
        llenar();
        popup.pack();
    }

    private void elegir(LocalDate fecha) {
        popup.setVisible(false);
        campo.setText(fecha == null ? "" : Util.formatFecha(fecha));
        campo.requestFocusInWindow();
    }

    private void llenar() {
        titulo.setText(MESES[mes.getMonthValue() - 1] + " " + mes.getYear());
        dias.removeAll();
        for (String d : DIAS) {
            JLabel l = new JLabel(d, SwingConstants.CENTER);
            l.setForeground(Estilos.TEXTO_SUAVE);
            dias.add(l);
        }
        LocalDate elegida = fechaDelCampo();
        LocalDate hoy = LocalDate.now();
        LocalDate dia = mes.atDay(1).minusDays(mes.atDay(1).getDayOfWeek().getValue() - 1);
        // Siempre 6 semanas, para que el calendario no cambie de alto
        for (int i = 0; i < 42; i++, dia = dia.plusDays(1)) {
            LocalDate fecha = dia;
            JButton b = boton(String.valueOf(dia.getDayOfMonth()), null, () -> elegir(fecha));
            if (dia.equals(elegida)) {
                b.putClientProperty(FlatClientProperties.BUTTON_TYPE, null);
                Estilos.estilo(b, "margin:0,0,0,0;minimumWidth:0;borderWidth:0;foreground:#FFFFFF;background:"
                        + Estilos.hex(Estilos.PRIMARIO) + ";hoverBackground:" + Estilos.hex(Estilos.PRIMARIO_OSCURO));
            } else {
                Estilos.estilo(b, "toolbar.margin:0,0,0,0;foreground:"
                        + Estilos.hex(dia.equals(hoy) ? Estilos.PRIMARIO
                                : YearMonth.from(dia).equals(mes) ? Estilos.TEXTO : Estilos.TEXTO_SUAVE)
                        + (dia.equals(hoy) ? ";font:bold" : YearMonth.from(dia).equals(mes) ? "" : ";font:-2"));
            }
            int lado = Math.round(32 * Estilos.escalaLetra());
            b.setPreferredSize(new Dimension(lado, Math.round(26 * Estilos.escalaLetra())));
            dias.add(b);
        }
        dias.revalidate();
        dias.repaint();
    }
}
