package com.lasopro.ministore.fel;

import com.google.gson.JsonObject;
import com.lasopro.ministore.db.Config;
import com.lasopro.ministore.desktop.MinistoreDesktop;
import com.lasopro.ministore.util.CryptoUtils;
import com.lasopro.ministore.util.DBUtils;
import com.lasopro.ministore.util.Resources;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

/**
 * Configuración de la factura electrónica, guardada en la tabla config. Los
 * tokens se guardan cifrados y nunca se escriben en el log.
 */
public record FelConfig(String ambiente, String url, String nit, String establecimiento, String token, String tokenFel) {

    public static final String PRUEBAS = "PRUEBAS";
    public static final String PRODUCCION = "PRODUCCION";

    public static final String KEY_EMISION = "app.fel.emision";
    public static final String KEY_AMBIENTE = "app.fel.ambiente";
    public static final String KEY_NIT = "app.fel.nit";
    public static final String KEY_ESTABLECIMIENTO = "app.fel.establecimiento";
    public static final String KEY_URL = "app.fel.url";
    public static final String KEY_TOKEN_PRUEBAS = "app.fel.token.pruebas";
    public static final String KEY_TOKEN_PRODUCCION = "app.fel.token.produccion";
    public static final String KEY_TOKEN_FEL = "app.fel.token.fel";
    private static final String URL_PREDETERMINADA = "https://apifelcore.com/api";

    /** Solo controla si se pueden generar facturas nuevas; consultar y anular siempre es posible. */
    public static boolean emisionHabilitada() {
        return "Habilitado".equalsIgnoreCase(Resources.p(KEY_EMISION));
    }

    public static String ambienteActual() {
        return PRODUCCION.equals(Resources.p(KEY_AMBIENTE)) ? PRODUCCION : PRUEBAS;
    }

    public static FelConfig actual() {
        return de(ambienteActual());
    }

    /** Cada ambiente usa su propio token: un documento se anula donde se emitió. */
    public static FelConfig de(String ambiente) {
        String url = texto(KEY_URL);
        String establecimiento = texto(KEY_ESTABLECIMIENTO);
        return new FelConfig(ambiente, url.isEmpty() ? URL_PREDETERMINADA : url, texto(KEY_NIT),
                establecimiento.isEmpty() ? "1" : establecimiento,
                secreto(PRODUCCION.equals(ambiente) ? KEY_TOKEN_PRODUCCION : KEY_TOKEN_PRUEBAS), secreto(KEY_TOKEN_FEL));
    }

    public boolean esPruebas() {
        return !PRODUCCION.equals(ambiente);
    }

    public boolean completa() {
        return !nit.isEmpty() && !token.isEmpty();
    }

    public void validar() {
        if (nit.isEmpty()) {
            throw new FelException("Falta el NIT del emisor en Configuración.");
        }
        if (token.isEmpty()) {
            throw new FelException("Falta el token de " + (esPruebas() ? "pruebas" : "producción") + " en Configuración.");
        }
        if (!establecimiento.matches("\\d{1,6}")) {
            throw new FelException("El número de establecimiento de Configuración no es válido.");
        }
        URI u = URI.create(url);
        boolean local = "localhost".equals(u.getHost()) || "127.0.0.1".equals(u.getHost());
        if (!"https".equals(u.getScheme()) && !local) {
            throw new FelException("La dirección del API FEL debe usar https.");
        }
    }

    /** Datos que identifican al emisor en todas las operaciones. */
    JsonObject cuerpo() {
        JsonObject o = new JsonObject();
        o.addProperty("nit", nit);
        if (!tokenFel.isEmpty()) {
            o.addProperty("token_fel", tokenFel);
        }
        return o;
    }

    public static boolean hayToken(String clave) {
        return !secreto(clave).isEmpty();
    }

    /** Guarda la configuración; un token vacío conserva el que ya estaba guardado. */
    public static void guardar(Map<String, String> valores, Map<String, String> tokens) {
        Map<String, String> anteriores = new Config().listAsMap();
        Map<String, String> cambios = new HashMap<>(valores);
        tokens.forEach((clave, token) -> {
            if (!token.isBlank()) {
                cambios.put(clave, CryptoUtils.encrypt(limpiarToken(token)));
            }
        });
        // Sin pasar por Config.update, que escribe los valores en el log
        new DBUtils(MinistoreDesktop.log).runInTransaction(Resources.getDsName(), cn -> {
            for (Map.Entry<String, String> e : cambios.entrySet()) {
                if (anteriores.containsKey(e.getKey())) {
                    DBUtils.executeUpdate(cn, "UPDATE config SET valor = ? WHERE nombre = ?", e.getValue(), e.getKey());
                } else {
                    DBUtils.executeUpdate(cn, "INSERT INTO config (nombre, valor) VALUES (?, ?)", e.getKey(), e.getValue());
                }
            }
        });
        Resources.reload();
    }

    public static String limpiarToken(String token) {
        return token.trim().replaceFirst("(?i)^Bearer\\s+", "");
    }

    private static String texto(String clave) {
        String v = Resources.p(clave);
        return v == null ? "" : v.trim();
    }

    private static String secreto(String clave) {
        String v = texto(clave);
        if (v.isEmpty()) {
            return "";
        }
        try {
            return CryptoUtils.decrypt(v);
        } catch (RuntimeException e) {
            MinistoreDesktop.log.err("No se pudo descifrar " + clave, null);
            return "";
        }
    }

    /** Sin tokens, por si llega a un log. */
    @Override
    public String toString() {
        return "FelConfig[" + ambiente + ", " + nit + "]";
    }
}
