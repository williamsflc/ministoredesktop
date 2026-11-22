package com.lasopro.ministore.desktop;

import com.lasopro.ministore.util.Resources;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.atomic.AtomicLong;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingWorker;

/**
 * Carga de forma asíncrona la imagen de un producto (CODIGO.png / .jpg / .jpeg)
 * desde la ruta configurada en app.ruta.imagen.producto, que puede ser una URL
 * (http/https) o una carpeta local.
 *
 * @author williams
 */
public final class ProductImageLoader {

    public static final String KEY_RUTA_IMAGEN_PRODUCTO = "app.ruta.imagen.producto";

    /** Extensiones buscadas, en orden de prioridad. */
    private static final String[] EXTENSIONES = {".png", ".jpg", ".jpeg"};
    private static final int TIMEOUT_MS = 5000;
    private static final String REQUEST_KEY = "ProductImageLoader.request";
    private static final AtomicLong SEQ = new AtomicLong();

    private ProductImageLoader() {
    }

    /**
     * Indica si hay una ruta de imágenes configurada.
     */
    public static boolean isConfigured() {
        String ruta = Resources.p(KEY_RUTA_IMAGEN_PRODUCTO);
        return ruta != null && !ruta.isBlank();
    }

    /**
     * Inicia la carga de la imagen del producto en el label indicado, sin
     * bloquear la interfaz. Si llega una carga posterior para el mismo label, el
     * resultado de la anterior se descarta.
     *
     * @return false si no hay ruta configurada o no hay código (el label queda
     * vacío y el llamador puede ocultar el espacio de la imagen).
     */
    public static boolean load(JLabel label, String codigo, int maxWidth, int maxHeight) {
        final Long requestId = SEQ.incrementAndGet();
        label.putClientProperty(REQUEST_KEY, requestId);
        String ruta = Resources.p(KEY_RUTA_IMAGEN_PRODUCTO);

        if (ruta == null || ruta.isBlank() || codigo == null || codigo.isBlank()) {
            label.setIcon(null);
            label.setText(null);
            return false;
        }

        final String base = ruta.trim();
        final String nombre = codigo.trim();
        label.setIcon(null);
        label.setText("Cargando imagen...");

        new SwingWorker<ImageIcon, Void>() {
            @Override
            protected ImageIcon doInBackground() throws Exception {
                BufferedImage img = null;
                for (String ext : EXTENSIONES) {
                    img = leerImagen(base, nombre + ext);
                    if (img != null) {
                        break;
                    }
                }
                return img == null ? null : new ImageIcon(escalar(img, maxWidth, maxHeight));
            }

            @Override
            protected void done() {
                if (!requestId.equals(label.getClientProperty(REQUEST_KEY))) {
                    return; // ya se pidió la imagen de otro producto
                }
                ImageIcon icon = null;
                try {
                    icon = get();
                } catch (Exception e) {
                    MinistoreDesktop.log.err("No se pudo cargar la imagen del producto " + nombre, e);
                }
                if (icon != null) {
                    label.setText(null);
                    label.setIcon(icon);
                } else {
                    label.setIcon(null);
                    label.setText("Sin imagen");
                }
            }
        }.execute();
        return true;
    }

    private static BufferedImage leerImagen(String base, String archivo) throws IOException {
        if (base.toLowerCase().startsWith("http")) {
            String url = base.endsWith("/") ? base : base + "/";
            url += URLEncoder.encode(archivo, StandardCharsets.UTF_8).replace("+", "%20");
            URLConnection conn = URI.create(url).toURL().openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            try (InputStream in = conn.getInputStream()) {
                return ImageIO.read(in);
            } catch (java.io.FileNotFoundException e) {
                return null; // HTTP 404
            }
        }
        Path path = Paths.get(base, archivo);
        if (!Files.isRegularFile(path)) {
            return null;
        }
        return ImageIO.read(path.toFile());
    }

    /**
     * Reduce la imagen para que quepa en maxWidth x maxHeight manteniendo la
     * proporción. Nunca la agranda, para no perder nitidez.
     */
    private static Image escalar(BufferedImage img, int maxWidth, int maxHeight) {
        double escala = Math.min(1.0, Math.min(
                (double) maxWidth / img.getWidth(),
                (double) maxHeight / img.getHeight()));
        if (escala >= 1.0) {
            return img;
        }
        int w = Math.max(1, (int) Math.round(img.getWidth() * escala));
        int h = Math.max(1, (int) Math.round(img.getHeight() * escala));
        return img.getScaledInstance(w, h, Image.SCALE_SMOOTH);
    }
}
