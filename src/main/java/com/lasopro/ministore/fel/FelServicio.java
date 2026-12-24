package com.lasopro.ministore.fel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.lasopro.ministore.db.FelDocumentos;
import com.lasopro.ministore.db.VentaDetalle;
import com.lasopro.ministore.db.Ventas;
import com.lasopro.ministore.desktop.MinistoreDesktop;
import com.lasopro.ministore.util.Util;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static com.lasopro.ministore.db.FelDocumentos.*;

/**
 * Emisión, verificación y anulación de facturas electrónicas.
 *
 * Regla principal: antes de enviar se guarda PENDIENTE, y mientras no se sepa el
 * resultado nunca se vuelve a enviar sin consultar; así no se factura dos veces.
 * Las operaciones usan la red: no deben llamarse desde el hilo de la interfaz.
 */
public class FelServicio {

    public static final BigDecimal LIMITE_CF = new BigDecimal("2500");
    private static final int MAX_ITEMS = 100;
    private static final int DIAS_ATRAS = 5;
    private static final DateTimeFormatter DIA_CONSULTA = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    /** Tokens de pruebas ya comprobados en esta sesión. */
    private static final Set<String> PRUEBAS_COMPROBADAS = ConcurrentHashMap.newKeySet();

    public record Receptor(String documento, String direccion, String correo) {
    }

    private final FelDocumentos dao = new FelDocumentos();

    // ------------------------------------------------------------------
    // Emisión
    // ------------------------------------------------------------------

    /**
     * Genera la factura de una venta finalizada.
     *
     * @return aviso para el usuario, o null si todo quedó en orden
     */
    public String emitir(long ventaId, Receptor receptor) {
        if (!FelConfig.emisionHabilitada()) {
            throw new FelException("La generación de FEL está deshabilitada en Configuración.");
        }
        FelConfig config = FelConfig.actual();
        FelCliente api = new FelCliente(config);
        Map<String, Object> venta = new Ventas().findById(ventaId);
        if (!"Finalizada".equalsIgnoreCase(String.valueOf(venta.get("estado")))) {
            throw new FelException("Solo se puede facturar una venta finalizada.");
        }
        for (Map<String, Object> d : dao.listarPorVenta(ventaId)) {
            boolean mismo = config.ambiente().equals(d.get("ambiente"));
            if ((mismo || esProduccion(d)) && !NO_EMITIDO.equals(d.get("estado"))) {
                throw new FelException("Esta venta ya tiene una FEL (" + d.get("estado") + ").");
            }
        }
        BigDecimal total = dinero(venta.get("total_a_pagar"));
        String documento = Util.normalizarDocumento(receptor.documento());
        validarReceptor(documento, total);

        JsonObject cuerpo = config.cuerpo();
        cuerpo.addProperty(Util.esCui(documento) ? "cui_receptor" : "nit_receptor", documento);
        cuerpo.addProperty("direccion_receptor", receptor.direccion().isBlank() ? "Ciudad" : receptor.direccion().trim());
        if (!receptor.correo().isBlank()) {
            cuerpo.addProperty("correo_receptor", receptor.correo().trim());
        }
        cuerpo.addProperty("establecimiento", Integer.valueOf(config.establecimiento()));
        cuerpo.add("items", items(new VentaDetalle().findByVentaId(ventaId), total));
        LocalDate fecha = fechaFactura((Date) venta.get("fecha"));
        if (!fecha.equals(LocalDate.now())) {
            cuerpo.addProperty("fecha_emision", fecha.toString());
        }
        if (config.esPruebas()) {
            comprobarTokenDePruebas(api, config);
        }

        JsonObject registrada = cuerpo.deepCopy();
        registrada.remove("token_fel");
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("id_receptor", documento);
        datos.put("nombre_receptor", null);
        datos.put("direccion_receptor", FelCliente.texto(cuerpo, "direccion_receptor"));
        datos.put("correo_receptor", receptor.correo().trim());
        datos.put("total", total.doubleValue());
        datos.put("solicitud_json", registrada.toString());
        datos.put("fecha_solicitud", new Date());
        if (!dao.reservar(ventaId, config.ambiente(), datos)) {
            throw new FelException("Otra caja está generando la FEL de esta venta.");
        }
        long id = id(dao.buscar(ventaId, config.ambiente()));

        FelCliente.Respuesta r;
        try {
            r = api.post("/fel/emitir-factura", cuerpo);
        } catch (FelException e) {
            anotar(id, PENDIENTE, e.esIndeterminado() ? PENDIENTE : NO_EMITIDO, e.getMessage());
            throw e;
        }
        JsonObject d = r.data();
        String autorizacion = FelCliente.texto(d, "numero_autorizacion");
        if (!config.esPruebas() && r.pruebas()) {
            String m = "El token guardado como de producción es de pruebas: la factura no tiene validez.";
            anotar(id, PENDIENTE, NO_EMITIDO, m);
            throw new FelException(m);
        }
        if (autorizacion.isEmpty()) {
            String m = "El servicio FEL respondió sin número de autorización.";
            anotar(id, PENDIENTE, PENDIENTE, m);
            throw new FelException(FelException.Resultado.INDETERMINADO, m, null);
        }
        Map<String, Object> emitida = new LinkedHashMap<>();
        emitida.put("numero_autorizacion", autorizacion);
        emitida.put("serie", FelCliente.texto(d, "serie"));
        emitida.put("numero", FelCliente.texto(d, "numero"));
        emitida.put("numero_acceso", FelCliente.texto(d, "numero_acceso"));
        emitida.put("fecha_emision", fecha(FelCliente.texto(d, "fecha_emision")));
        emitida.put("fecha_certificacion", fecha(FelCliente.texto(d, "fecha_certificacion")));
        emitida.put("nombre_receptor", FelCliente.texto(d, "nombre_receptor"));
        return registrarEmitida(id, emitida, FelXml.decodificar(FelCliente.texto(d, "xml")), total);
    }

    private static boolean esProduccion(Map<String, Object> doc) {
        return FelConfig.PRODUCCION.equals(doc.get("ambiente"));
    }

    private String registrarEmitida(long id, Map<String, Object> emitida, String xml, BigDecimal total) {
        String aviso = null;
        emitida.put("estado", EMITIDO);
        emitida.put("xml", xml);
        try {
            FelXml x = new FelXml(xml);
            emitida.put("tipo_dte", x.atributo("DatosGenerales", "Tipo"));
            if (x.granTotal().subtract(total).abs().compareTo(new BigDecimal("0.01")) > 0) {
                aviso = "El total de la FEL (" + Util.formatoMonto(x.granTotal()) + ") no coincide con el de la venta ("
                        + Util.formatoMonto(total) + "). Revísela y, si corresponde, anúlela.";
            }
        } catch (IllegalArgumentException e) {
            aviso = "La factura se emitió, pero su XML no se pudo leer. Ábrala para descargarla de nuevo.";
        }
        emitida.put("ultimo_error", aviso);
        try {
            if (dao.actualizar(id, PENDIENTE, emitida)) {
                return aviso;
            }
        } catch (RuntimeException e) {
            MinistoreDesktop.log.err("FEL emitida sin guardar: " + emitida.get("numero_autorizacion"), e);
        }
        throw new FelException(FelException.Resultado.INDETERMINADO, "La factura se emitió con autorización "
                + emitida.get("numero_autorizacion") + ", pero no se pudo guardar. Use \"Verificar FEL\" para recuperarla.", null);
    }

    public static void validarReceptor(String documento, BigDecimal total) {
        boolean cf = "CF".equals(documento);
        if (!cf && !Util.esCui(documento) && !documento.matches("\\d+[0-9K]")) {
            throw new FelException("Ingrese un NIT válido, un CUI (DPI) de 13 dígitos o CF.");
        }
        if (cf && total.compareTo(LIMITE_CF) >= 0) {
            throw new FelException("Desde " + Util.formatoMonto(LIMITE_CF) + " la factura necesita NIT o CUI (DPI); no se permite CF.");
        }
    }

    /** Fecha de la venta si aún la acepta el servicio; si ya pasó el plazo, hoy. */
    public static LocalDate fechaFactura(Date fechaVenta) {
        LocalDate f = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(fechaVenta.getTime()), ZoneId.systemDefault()).toLocalDate();
        LocalDate hoy = LocalDate.now();
        return f.isAfter(hoy) || f.isBefore(hoy.minusDays(DIAS_ATRAS)) ? hoy : f;
    }

    /**
     * Líneas de la factura. El descuento sobre el total se reparte entre los
     * productos, porque la factura solo admite descuentos por línea.
     */
    static JsonArray items(List<Map<String, Object>> detalle, BigDecimal totalVenta) {
        if (detalle.isEmpty() || detalle.size() > MAX_ITEMS) {
            throw new FelException("Una FEL debe tener entre 1 y " + MAX_ITEMS + " productos distintos.");
        }
        List<BigDecimal> brutos = new ArrayList<>();
        List<BigDecimal> descuentos = new ArrayList<>();
        BigDecimal neto = BigDecimal.ZERO;
        for (Map<String, Object> m : detalle) {
            BigDecimal cantidad = numero(m.get("cantidad"));
            if (cantidad.compareTo(new BigDecimal("0.01")) < 0) {
                throw new FelException("La cantidad mínima por producto en una FEL es 0.01.");
            }
            BigDecimal bruto = numero(m.get("precio")).multiply(cantidad);
            BigDecimal propio = numero(m.get("descuento")).multiply(cantidad).setScale(2, RoundingMode.HALF_UP);
            brutos.add(bruto);
            descuentos.add(propio);
            neto = neto.add(bruto).subtract(propio);
        }
        BigDecimal global = neto.subtract(totalVenta).setScale(2, RoundingMode.HALF_UP);
        if (global.compareTo(new BigDecimal("-0.01")) < 0) {
            throw new FelException("El detalle de la venta no cuadra con su total; no se puede facturar.");
        }
        BigDecimal pendiente = global.max(BigDecimal.ZERO);
        BigDecimal netoPendiente = neto;
        for (int i = 0; i < brutos.size() && pendiente.signum() > 0; i++) {
            BigDecimal netoLinea = brutos.get(i).subtract(descuentos.get(i));
            // Cada línea absorbe su parte de lo que falta; la última se queda con el resto
            BigDecimal parte = i == brutos.size() - 1 || netoPendiente.signum() <= 0 ? pendiente
                    : pendiente.multiply(netoLinea).divide(netoPendiente, 2, RoundingMode.HALF_UP);
            parte = parte.min(pendiente).min(netoLinea.max(BigDecimal.ZERO));
            descuentos.set(i, descuentos.get(i).add(parte));
            pendiente = pendiente.subtract(parte);
            netoPendiente = netoPendiente.subtract(netoLinea);
        }
        if (pendiente.compareTo(new BigDecimal("0.01")) > 0) {
            throw new FelException("El descuento no se pudo repartir entre los productos; no se puede facturar.");
        }

        JsonArray items = new JsonArray();
        for (int i = 0; i < detalle.size(); i++) {
            Map<String, Object> m = detalle.get(i);
            JsonObject o = new JsonObject();
            String nombre = String.valueOf(m.get("nombre_producto")).trim();
            o.addProperty("cantidad", simple(numero(m.get("cantidad"))));
            o.addProperty("descripcion", nombre.length() > 255 ? nombre.substring(0, 255) : nombre);
            o.addProperty("tipo", "S".equals(m.get("bien_servicio")) ? "S" : "B");
            o.addProperty("precio", simple(numero(m.get("precio"))));
            if (descuentos.get(i).signum() > 0) {
                o.addProperty("descuento", simple(descuentos.get(i)));
            }
            items.add(o);
        }
        return items;
    }

    /** Evita facturar de verdad por haber guardado el token de producción como de pruebas. */
    private void comprobarTokenDePruebas(FelCliente api, FelConfig config) {
        String clave = config.url() + " " + config.token();
        if (PRUEBAS_COMPROBADAS.contains(clave)) {
            return;
        }
        if (!consultarReceptor(api, config, "CF").pruebas()) {
            throw new FelException("El token guardado como de pruebas no es de pruebas. No se generó ninguna factura.");
        }
        PRUEBAS_COMPROBADAS.add(clave);
    }

    // ------------------------------------------------------------------
    // Consultas al servicio
    // ------------------------------------------------------------------

    private static FelCliente.Respuesta consultarReceptor(FelCliente api, FelConfig config, String documento) {
        JsonObject o = config.cuerpo();
        o.addProperty(Util.esCui(documento) ? "cui_receptor" : "nit_receptor", documento);
        try {
            return api.post("/fel/nombre-receptor", o);
        } catch (FelException e) {
            // Es solo una consulta: nunca deja una factura en duda
            throw new FelException(e.getMessage());
        }
    }

    /** Nombre registrado en la SAT. */
    public static String nombreReceptor(String documento) {
        FelConfig config = FelConfig.actual();
        return FelCliente.texto(consultarReceptor(new FelCliente(config), config, Util.normalizarDocumento(documento)).data(), "nombre");
    }

    /** @return resultado de la prueba, para mostrarlo en Configuración */
    public static String probarConexion(FelConfig config) {
        boolean pruebas = consultarReceptor(new FelCliente(config), config, "CF").pruebas();
        if (pruebas != config.esPruebas()) {
            throw new FelException("La conexión funciona, pero el token es de " + (pruebas ? "pruebas" : "producción")
                    + " y está guardado como de " + (config.esPruebas() ? "pruebas" : "producción") + ".");
        }
        return "Conexión correcta en ambiente de " + (pruebas ? "pruebas (sin validez fiscal)." : "producción.");
    }

    private List<JsonObject> consultarEmitidos(FelCliente api, FelConfig config, Map<String, Object> doc, String estado) {
        LocalDate hoy = LocalDate.now();
        LocalDate desde = dia(doc.get("fecha_emision") == null ? doc.get("fecha_solicitud") : doc.get("fecha_emision"));
        // fecha_emision puede ser anterior a la solicitud
        desde = desde.minusDays(doc.get("fecha_emision") == null ? DIAS_ATRAS : 1);
        LocalDate hasta = dia(doc.get("fecha_emision") == null ? doc.get("fecha_solicitud") : doc.get("fecha_emision")).plusDays(1);
        JsonObject o = config.cuerpo();
        o.addProperty("tipo_operacion", "EMITIDOS");
        o.addProperty("fecha_inicio", desde.format(DIA_CONSULTA));
        o.addProperty("fecha_fin", (hasta.isAfter(hoy) ? hoy : hasta).format(DIA_CONSULTA));
        o.addProperty("estado_dte", estado);
        o.addProperty("nit_receptor", String.valueOf(doc.get("id_receptor")));
        o.addProperty("exigir_completo", true);
        JsonObject json;
        try {
            json = api.post("/fel/consultar-documentos", o).json();
        } catch (FelException e) {
            throw new FelException(FelException.Resultado.INDETERMINADO, "No se pudo consultar el estado de la FEL: " + e.getMessage(), e);
        }
        if (!"true".equalsIgnoreCase(FelCliente.texto(json, "completo")) || !json.has("data") || !json.get("data").isJsonArray()) {
            throw new FelException(FelException.Resultado.INDETERMINADO, "La consulta de facturas llegó incompleta. Intente más tarde.", null);
        }
        List<JsonObject> r = new ArrayList<>();
        for (JsonElement e : json.getAsJsonArray("data")) {
            r.add(e.getAsJsonObject());
        }
        return r;
    }

    private String descargarXml(FelCliente api, FelConfig config, String autorizacion, Object receptor) {
        JsonObject o = config.cuerpo();
        o.addProperty("nit_receptor", String.valueOf(receptor));
        o.addProperty("numero_autorizacion", autorizacion);
        return FelXml.decodificar(FelCliente.texto(api.post("/fel/descargar-xml", o).data(), "xml"));
    }

    public byte[] descargarPdf(Map<String, Object> doc) {
        FelConfig config = FelConfig.de(String.valueOf(doc.get("ambiente")));
        JsonObject o = config.cuerpo();
        o.addProperty("nit_receptor", String.valueOf(doc.get("id_receptor")));
        o.addProperty("numero_autorizacion", String.valueOf(doc.get("numero_autorizacion")));
        byte[] pdf = Base64.getMimeDecoder().decode(
                FelCliente.texto(new FelCliente(config).post("/fel/descargar-pdf", o).data(), "base64"));
        if (pdf.length < 5 || pdf[0] != '%' || pdf[1] != 'P' || pdf[2] != 'D' || pdf[3] != 'F') {
            throw new FelException("El servicio FEL no devolvió un PDF.");
        }
        return pdf;
    }

    /** Vuelve a descargar el XML de una factura que se guardó sin él. */
    public String recuperarXml(Map<String, Object> doc) {
        FelConfig config = FelConfig.de(String.valueOf(doc.get("ambiente")));
        String xml = descargarXml(new FelCliente(config), config, String.valueOf(doc.get("numero_autorizacion")), doc.get("id_receptor"));
        new FelXml(xml);
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("xml", xml);
        c.put("ultimo_error", null);
        dao.actualizar(id(doc), String.valueOf(doc.get("estado")), c);
        return xml;
    }

    // ------------------------------------------------------------------
    // Verificación de operaciones sin respuesta
    // ------------------------------------------------------------------

    /**
     * Averigua qué pasó con una factura PENDIENTE o ANULANDO. Nunca emite.
     *
     * @return lo que se averiguó, para mostrarlo
     */
    public String verificar(Map<String, Object> doc) {
        FelConfig config = FelConfig.de(String.valueOf(doc.get("ambiente")));
        FelCliente api = new FelCliente(config);
        if (ANULANDO.equals(doc.get("estado"))) {
            return verificarAnulacion(api, config, doc)
                    ? "La FEL está anulada." : "La FEL sigue vigente. Puede volver a anular la venta.";
        }
        if (!PENDIENTE.equals(doc.get("estado"))) {
            return "La FEL no tiene operaciones pendientes.";
        }
        List<FelXml.Item> enviados = itemsEnviados(doc);
        List<JsonObject> iguales = new ArrayList<>();
        List<String> xmls = new ArrayList<>();
        for (JsonObject d : consultarEmitidos(api, config, doc, "VIGENTE")) {
            String autorizacion = FelCliente.texto(d, "numero_autorizacion");
            BigDecimal monto = new BigDecimal(FelCliente.texto(d, "monto").isEmpty() ? "0" : FelCliente.texto(d, "monto"));
            if (monto.subtract(dinero(doc.get("total"))).abs().compareTo(new BigDecimal("0.01")) > 0
                    || dao.autorizacionRegistrada(autorizacion)) {
                continue;
            }
            String xml;
            try {
                xml = descargarXml(api, config, autorizacion, doc.get("id_receptor"));
                if (mismosItems(enviados, new FelXml(xml).items())) {
                    iguales.add(d);
                    xmls.add(xml);
                }
            } catch (FelException | IllegalArgumentException e) {
                throw new FelException(FelException.Resultado.INDETERMINADO,
                        "No se pudo revisar la factura " + autorizacion + ". Intente más tarde.", e);
            }
        }
        if (iguales.size() > 1) {
            String m = "Hay " + iguales.size() + " facturas iguales sin registrar. Revíselas en el portal del servicio FEL.";
            anotar(id(doc), PENDIENTE, PENDIENTE, m);
            throw new FelException(FelException.Resultado.INDETERMINADO, m, null);
        }
        if (iguales.size() == 1) {
            JsonObject d = iguales.get(0);
            FelXml x = new FelXml(xmls.get(0));
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("numero_autorizacion", FelCliente.texto(d, "numero_autorizacion"));
            e.put("serie", FelCliente.texto(d, "serie"));
            e.put("numero", FelCliente.texto(d, "numero_documento"));
            e.put("fecha_emision", fecha(FelCliente.texto(d, "fecha_emision")));
            e.put("fecha_certificacion", fecha(x.texto("FechaHoraCertificacion")));
            e.put("nombre_receptor", FelCliente.texto(d, "nombre_receptor"));
            String aviso = registrarEmitida(id(doc), e, xmls.get(0), dinero(doc.get("total")));
            return aviso == null ? "La FEL sí se había emitido y quedó registrada." : aviso;
        }
        long minutos = ChronoUnit.MINUTES.between(((Date) doc.get("fecha_solicitud")).toInstant(), java.time.Instant.now());
        if (minutos < 3) {
            throw new FelException(FelException.Resultado.INDETERMINADO,
                    "La factura aún no aparece. Espere unos minutos y vuelva a verificar.", null);
        }
        anotar(id(doc), PENDIENTE, NO_EMITIDO, "Se verificó que no se emitió.");
        return "La FEL no se emitió. Puede generarla de nuevo.";
    }

    private static List<FelXml.Item> itemsEnviados(Map<String, Object> doc) {
        List<FelXml.Item> r = new ArrayList<>();
        for (JsonElement e : com.google.gson.JsonParser.parseString(String.valueOf(doc.get("solicitud_json")))
                .getAsJsonObject().getAsJsonArray("items")) {
            JsonObject o = e.getAsJsonObject();
            r.add(new FelXml.Item(o.get("descripcion").getAsString(), o.get("cantidad").getAsBigDecimal()));
        }
        return r;
    }

    private static boolean mismosItems(List<FelXml.Item> a, List<FelXml.Item> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).cantidad().compareTo(b.get(i).cantidad()) != 0
                    || !espacios(a.get(i).descripcion()).equalsIgnoreCase(espacios(b.get(i).descripcion()))) {
                return false;
            }
        }
        return true;
    }

    private static String espacios(String s) {
        return s.trim().replaceAll("\\s+", " ");
    }

    // ------------------------------------------------------------------
    // Anulación
    // ------------------------------------------------------------------

    /** Termina sin error solo si la factura quedó anulada. */
    public void anular(Map<String, Object> doc, String motivo) {
        FelConfig config = FelConfig.de(String.valueOf(doc.get("ambiente")));
        FelCliente api = new FelCliente(config);
        if (ANULANDO.equals(doc.get("estado")) && verificarAnulacion(api, config, doc)) {
            return;
        }
        long id = id(doc);
        String m = motivo.trim().length() > 255 ? motivo.trim().substring(0, 255) : motivo.trim();
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("estado", ANULANDO);
        c.put("motivo_anulacion", m);
        c.put("usuario_anulo", MinistoreDesktop.getCurrentUser().getUser());
        if (!dao.actualizar(id, EMITIDO, c)) {
            throw new FelException("Otra caja está anulando esta FEL.");
        }
        JsonObject o = config.cuerpo();
        o.addProperty("numero_autorizacion", String.valueOf(doc.get("numero_autorizacion")));
        o.addProperty("nit_receptor", String.valueOf(doc.get("id_receptor")));
        o.addProperty("observacion", m);
        JsonObject d;
        try {
            d = api.post("/fel/anular-documento", o).data();
        } catch (FelException e) {
            anotar(id, ANULANDO, e.esIndeterminado() ? ANULANDO : EMITIDO, e.getMessage());
            throw e;
        }
        String estado = FelCliente.texto(d, "estado");
        // "I": la SAT indica que ya no estaba vigente
        if (!"ANULADO".equalsIgnoreCase(estado) && !"I".equalsIgnoreCase(estado)) {
            String error = "El servicio FEL no confirmó la anulación.";
            anotar(id, ANULANDO, ANULANDO, error);
            throw new FelException(FelException.Resultado.INDETERMINADO, error, null);
        }
        registrarAnulada(id, FelXml.decodificar(FelCliente.texto(d, "xml")));
    }

    private boolean verificarAnulacion(FelCliente api, FelConfig config, Map<String, Object> doc) {
        String autorizacion = String.valueOf(doc.get("numero_autorizacion"));
        if (contiene(consultarEmitidos(api, config, doc, "ANULADO"), autorizacion)) {
            registrarAnulada(id(doc), null);
            return true;
        }
        if (contiene(consultarEmitidos(api, config, doc, "VIGENTE"), autorizacion)) {
            anotar(id(doc), ANULANDO, EMITIDO, null);
            return false;
        }
        throw new FelException(FelException.Resultado.INDETERMINADO,
                "La FEL no aparece en la consulta. Espere unos minutos y vuelva a verificar.", null);
    }

    private static boolean contiene(List<JsonObject> docs, String autorizacion) {
        return docs.stream().anyMatch(d -> autorizacion.equalsIgnoreCase(FelCliente.texto(d, "numero_autorizacion")));
    }

    private void registrarAnulada(long id, String xml) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("estado", ANULADO);
        c.put("fecha_anulacion", new Date());
        c.put("ultimo_error", null);
        if (xml != null && !xml.isEmpty()) {
            c.put("xml_anulacion", xml);
        }
        if (!dao.actualizar(id, ANULANDO, c)) {
            throw new FelException("Otra caja cambió esta FEL. Actualice y revise su estado.");
        }
    }

    // ------------------------------------------------------------------

    private void anotar(long id, String actual, String nuevo, String error) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("estado", nuevo);
        c.put("ultimo_error", error);
        dao.actualizar(id, actual, c);
    }

    private static long id(Map<String, Object> doc) {
        return ((Number) doc.get("id")).longValue();
    }

    private static LocalDate dia(Object fecha) {
        return new java.sql.Timestamp(((Date) fecha).getTime()).toLocalDateTime().toLocalDate();
    }

    /**
     * El servicio entrega hora de Guatemala, a veces rotulada como UTC ("Z"); por
     * eso se toma la hora tal como viene escrita, sin convertirla.
     */
    static Date fecha(String iso) {
        try {
            return java.sql.Timestamp.valueOf(LocalDateTime.parse(iso.substring(0, 19)));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static BigDecimal numero(Object v) {
        return v instanceof Number n ? new BigDecimal(n.toString()) : BigDecimal.ZERO;
    }

    private static BigDecimal dinero(Object v) {
        return numero(v).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal simple(BigDecimal v) {
        BigDecimal s = v.stripTrailingZeros();
        return s.scale() < 0 ? s.setScale(0) : s;
    }
}
