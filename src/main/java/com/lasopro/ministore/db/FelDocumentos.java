package com.lasopro.ministore.db;

import com.lasopro.ministore.desktop.MinistoreDesktop;
import com.lasopro.ministore.util.DBUtils;
import com.lasopro.ministore.util.Resources;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Facturas electrónicas: una por venta y ambiente. El XML certificado es el
 * documento legal y debe conservarse.
 */
public class FelDocumentos {

    /** Se envió, o se iba a enviar, y no se registró respuesta. */
    public static final String PENDIENTE = "PENDIENTE";
    public static final String EMITIDO = "EMITIDO";
    /** Es seguro que no se emitió; se puede volver a intentar. */
    public static final String NO_EMITIDO = "NO_EMITIDO";
    /** Se pidió la anulación y no se registró respuesta. */
    public static final String ANULANDO = "ANULANDO";
    public static final String ANULADO = "ANULADO";

    private static final String SIN_ARCHIVOS = "id, venta_id, ambiente, estado, tipo_dte, numero_autorizacion, serie, numero, "
            + "fecha_emision, fecha_certificacion, id_receptor, nombre_receptor, direccion_receptor, correo_receptor, total, "
            + "fecha_solicitud, intentos, ultimo_error, fecha_anulacion, motivo_anulacion, fecha_creacion";

    private static volatile boolean tablaExiste;
    private static volatile Boolean columnaTipo;
    private final DBUtils db = new DBUtils(MinistoreDesktop.log);

    // ------------------------------------------------------------------
    // Estructura
    // ------------------------------------------------------------------

    /** Las bases creadas antes de FEL no tienen la tabla hasta que se habilita. */
    public boolean disponible() {
        if (!tablaExiste) {
            try (Connection cn = DBUtils.getConnection(Resources.getDsName())) {
                tablaExiste = existeTabla(cn);
            } catch (SQLException e) {
                throw new RuntimeException("No se pudo consultar la base de datos", e);
            }
        }
        return tablaExiste;
    }

    /** Si los productos pueden marcarse como bien o servicio. */
    public boolean hayTipoDeProducto() {
        if (columnaTipo == null) {
            try (Connection cn = DBUtils.getConnection(Resources.getDsName())) {
                columnaTipo = existeColumna(cn);
            } catch (SQLException e) {
                throw new RuntimeException("No se pudo consultar la base de datos", e);
            }
        }
        return columnaTipo;
    }

    /** Agrega a una base existente lo que FEL necesita. No modifica ningún dato. */
    public void prepararBase() {
        Path script = Paths.get("res", Resources.p("app.db.type").trim() + ".fel.sql");
        try (Connection cn = DBUtils.getConnection(Resources.getDsName())) {
            boolean tabla = existeTabla(cn);
            boolean columna = existeColumna(cn);
            if (!tabla || !columna) {
                for (String sql : Files.readString(script, StandardCharsets.UTF_8).split("\\[GO\\]")) {
                    String s = sql.replaceAll("(?m)^--.*$", "").trim();
                    boolean falta = s.startsWith("ALTER") ? !columna : !tabla;
                    if (!s.isEmpty() && falta) {
                        DBUtils.executeUpdate(cn, s);
                    }
                }
            }
            tablaExiste = true;
            columnaTipo = true;
        } catch (IOException | SQLException e) {
            throw new RuntimeException("No se pudo preparar la base de datos para FEL. Un administrador puede ejecutar "
                    + script + ". Detalle: " + e.getMessage(), e);
        }
    }

    private static boolean existeTabla(Connection cn) throws SQLException {
        return nombreTabla(cn, "fel_documento") != null;
    }

    private static boolean existeColumna(Connection cn) throws SQLException {
        String productos = nombreTabla(cn, "productos");
        try (ResultSet rs = cn.getMetaData().getColumns(cn.getCatalog(), esquema(cn), productos, null)) {
            while (rs.next()) {
                if ("bien_servicio".equalsIgnoreCase(rs.getString("COLUMN_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Nombre con las mayúsculas que usa cada motor, o null si no existe. */
    private static String nombreTabla(Connection cn, String nombre) throws SQLException {
        DatabaseMetaData md = cn.getMetaData();
        try (ResultSet rs = md.getTables(cn.getCatalog(), esquema(cn), null, new String[]{"TABLE"})) {
            while (rs.next()) {
                if (nombre.equalsIgnoreCase(rs.getString("TABLE_NAME"))) {
                    return rs.getString("TABLE_NAME");
                }
            }
        }
        return null;
    }

    private static String esquema(Connection cn) {
        try {
            return cn.getSchema();
        } catch (SQLException | AbstractMethodError e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Consultas
    // ------------------------------------------------------------------

    public List<Map<String, Object>> listarPorVenta(long ventaId) {
        return disponible() ? consultar("SELECT * FROM fel_documento WHERE venta_id = ?", ventaId) : new ArrayList<>();
    }

    public Map<String, Object> buscar(long ventaId, String ambiente) {
        for (Map<String, Object> d : listarPorVenta(ventaId)) {
            if (ambiente.equals(d.get("ambiente"))) {
                return d;
            }
        }
        return null;
    }

    /** Sin los XML, para mostrar en pantalla. */
    public List<Map<String, Object>> listar(Date desde) {
        return disponible() ? consultar("SELECT " + SIN_ARCHIVOS
                + " FROM fel_documento WHERE fecha_creacion >= ? OR estado IN ('PENDIENTE', 'ANULANDO') ORDER BY id DESC", desde)
                : new ArrayList<>();
    }

    public boolean autorizacionRegistrada(String autorizacion) {
        return !consultar("SELECT id FROM fel_documento WHERE numero_autorizacion = ?", autorizacion).isEmpty();
    }

    private List<Map<String, Object>> consultar(String sql, Object... params) {
        List<Map<String, Object>> r = new ArrayList<>();
        for (Map<String, Object> fila : db.queryAsMap(Resources.getDsName(), sql, params)) {
            Map<String, Object> m = new LinkedHashMap<>();
            // Oracle devuelve los nombres en mayúsculas y los CLOB como bytes
            fila.forEach((k, v) -> m.put(k.toLowerCase(Locale.ROOT),
                    v instanceof byte[] b ? new String(b, StandardCharsets.UTF_8) : v));
            r.add(m);
        }
        return r;
    }

    // ------------------------------------------------------------------
    // Cambios. Van por executeUpdate para no escribir los XML en el log
    // ------------------------------------------------------------------

    /**
     * Reserva la venta antes de enviarla, para que dos cajas no la facturen a la vez.
     *
     * @return false si otra caja ya la reservó o la emitió
     */
    public boolean reservar(long ventaId, String ambiente, Map<String, Object> datos) {
        Map<String, Object> actual = buscar(ventaId, ambiente);
        Map<String, Object> d = new LinkedHashMap<>(datos);
        d.put("estado", PENDIENTE);
        d.put("ultimo_error", null);
        if (actual != null) {
            d.put("intentos", ((Number) actual.get("intentos")).intValue() + 1);
            return actualizar(((Number) actual.get("id")).longValue(), NO_EMITIDO, d);
        }
        d.put("venta_id", ventaId);
        d.put("ambiente", ambiente);
        d.put("intentos", 1);
        d.put("fecha_creacion", new Date());
        d.put("usuario_creo", MinistoreDesktop.getCurrentUser().getUser());
        String sql = "INSERT INTO fel_documento (" + String.join(", ", d.keySet()) + ") VALUES ("
                + "?, ".repeat(d.size() - 1) + "?)";
        try {
            db.runInTransaction(Resources.getDsName(), cn -> DBUtils.executeUpdate(cn, sql, d.values().toArray()));
            return true;
        } catch (RuntimeException e) {
            if (buscar(ventaId, ambiente) != null) {
                return false;
            }
            throw e;
        }
    }

    /** Solo cambia el documento si sigue en el estado esperado. */
    public boolean actualizar(long id, String estadoEsperado, Map<String, Object> cambios) {
        List<Object> params = new ArrayList<>(cambios.values());
        params.add(id);
        params.add(estadoEsperado);
        int[] filas = new int[1];
        db.runInTransaction(Resources.getDsName(), cn -> filas[0] = DBUtils.executeUpdate(cn,
                "UPDATE fel_documento SET " + String.join(" = ?, ", cambios.keySet()) + " = ? WHERE id = ? AND estado = ?",
                params.toArray()));
        return filas[0] == 1;
    }
}
