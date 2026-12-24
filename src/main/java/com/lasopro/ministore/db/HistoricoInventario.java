package com.lasopro.ministore.db;

import com.lasopro.ministore.desktop.MinistoreDesktop;
import com.lasopro.ministore.util.DBUtils;
import com.lasopro.ministore.util.PaginedResult;
import com.lasopro.ministore.util.Resources;
import java.sql.Date;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 *
 * @author williams
 */
public class HistoricoInventario {

    private DBUtils db;

    public HistoricoInventario() {
        this.db = new DBUtils(MinistoreDesktop.log);
    }

    public Map<String, Object> findById(Integer id) {
        String sql = DBUtils.buildSimpleSqlSelect("historico_inventario", null, null, null, " id = ?");
        List<Map<String, Object>> l = db.queryAsMap(Resources.getDsName(), sql, id);
        if (!l.isEmpty()) {
            return l.get(0);
        }
        throw new RuntimeException("Registro historico con id= " + id + " no encontrado");
    }

    public PaginedResult list(Integer page, Integer limit) {
        Integer offset = (page - 1) * limit;
        PaginedResult pr = new PaginedResult();
        pr.setPage(page);
        pr.setPageSize(limit);
        pr.setTotal(0);

        int total = db.count(Resources.getDsName(), "historico_inventario");
        pr.setTotal(total);
        pr.setTotalPages((int) Math.floor((double) total / (double) limit) + (total % limit == 0 ? 0 : 1));

        String sql = DBUtils.buildSimpleSqlSelect("historico_inventario", "id desc", limit.toString(), offset.toString(), null);
        pr.setData(db.queryAsMap(Resources.getDsName(), sql));
        return pr;
    }

    public List<Map<String, Object>> listByProductoId(Integer productoId) {
        String sql = DBUtils.buildSimpleSqlSelect("historico_inventario", "id desc", null, null, " producto_id = ?");
        return db.queryAsMap(Resources.getDsName(), sql, productoId);
    }

    public void insert(Map<String, Object> info) {
        db.execute(Resources.getDsName(), Resources.p("query.historico-inventario.insert"), parametros(info));
    }

    /**
     * Suma al stock los productos de un pedido y deja su registro en el
     * historial. Si algo falla no se guarda ningún producto.
     *
     * @param pedido proveedor_id, numero_pedido y fecha_pedido
     * @param cantidades cantidad recibida por id de producto
     */
    public void registrarPedido(Map<String, Object> pedido, Map<Object, Double> cantidades) {
        String sql = Resources.p("query.historico-inventario.insert");
        String user = MinistoreDesktop.getCurrentUser().getUser();
        db.runInTransaction(Resources.getDsName(), conn -> {
            for (Map.Entry<Object, Double> e : cantidades.entrySet()) {
                // Se actualiza antes de leer para que otra caja no cambie el stock en medio
                int filas = DBUtils.executeUpdate(conn,
                        "UPDATE productos SET stock = (coalesce(stock, 0) + ?) WHERE id = ?", e.getValue(), e.getKey());
                if (filas == 0) {
                    throw new java.sql.SQLException("Uno de los productos ya no existe (id=" + e.getKey() + ")");
                }
                double nuevo = ((Number) DBUtils.queryScalar(conn,
                        "SELECT stock FROM productos WHERE id = ?", e.getKey())).doubleValue();
                Map<String, Object> info = new java.util.HashMap<>(pedido);
                info.put("accion", "INGRESO_PEDIDO");
                info.put("user", user);
                info.put("stock_actual", nuevo - e.getValue());
                info.put("nuevo_stock", nuevo);
                info.put("producto_id", e.getKey());
                DBUtils.executeUpdate(conn, sql, parametros(info));
            }
        });
    }

    private static Object[] parametros(Map<String, Object> info) {
        Object[] params = new Object[9];
        params[0] = info.get("fecha") != null ? info.get("fecha") : new Date(Calendar.getInstance().getTimeInMillis());
        params[1] = info.get("proveedor_id");
        params[2] = info.get("numero_pedido");
        params[3] = info.get("accion");
        params[4] = info.get("user");
        params[5] = info.get("stock_actual");
        params[6] = info.get("nuevo_stock");
        params[7] = info.get("producto_id");
        params[8] = info.get("fecha_pedido");
        return params;
    }
}
