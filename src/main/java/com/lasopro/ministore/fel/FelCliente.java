package com.lasopro.ministore.fel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lasopro.ministore.fel.FelException.Resultado;
import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;
import javax.net.ssl.SSLHandshakeException;

/** Comunicación con APIFELCORE. Traduce cada fallo a "no se realizó" o "no se sabe". */
class FelCliente {

    /** Rechazos en los que la documentación asegura que no se emitió ni anuló nada. */
    private static final Set<Integer> RECHAZOS = Set.of(400, 401, 403, 404, 422, 429);
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    record Respuesta(JsonObject json, boolean pruebas) {

        JsonObject data() {
            return json.has("data") && json.get("data").isJsonObject() ? json.getAsJsonObject("data") : new JsonObject();
        }
    }

    private final FelConfig config;

    FelCliente(FelConfig config) {
        config.validar();
        this.config = config;
    }

    Respuesta post(String ruta, JsonObject cuerpo) {
        HttpResponse<String> r;
        try {
            HttpRequest solicitud = HttpRequest.newBuilder(URI.create(config.url().replaceAll("/+$", "") + ruta))
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + config.token())
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo.toString(), StandardCharsets.UTF_8))
                    .build();
            r = HTTP.send(solicitud, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            // El mensaje original puede contener el token
            throw new FelException("El token o la dirección del API tienen caracteres no válidos.");
        } catch (HttpConnectTimeoutException | ConnectException | SSLHandshakeException e) {
            throw new FelException(Resultado.NO_REALIZADA, "No hay conexión con el servicio FEL. Revise el internet.", e);
        } catch (IOException e) {
            throw new FelException(Resultado.INDETERMINADO, "Se perdió la comunicación con el servicio FEL.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FelException(Resultado.INDETERMINADO, "Se interrumpió la comunicación con el servicio FEL.", e);
        }

        JsonObject json = null;
        try {
            JsonElement e = JsonParser.parseString(r.body());
            json = e.isJsonObject() ? e.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            // Respuesta que no es JSON: se trata según el código HTTP
        }
        boolean ok = r.statusCode() / 100 == 2;
        if (ok && json != null && verdadero(json, "success")) {
            return new Respuesta(json, verdadero(json, "sandbox")
                    || r.headers().firstValue("X-FEL-Sandbox").map("true"::equalsIgnoreCase).orElse(false));
        }
        JsonObject error = json != null && json.has("error") && json.get("error").isJsonObject()
                ? json.getAsJsonObject("error") : new JsonObject();
        // En validar_receptor todavía no se ha firmado nada, aunque la SAT no responda
        boolean noRealizada = !verdadero(error, "resultado_indeterminado")
                && (RECHAZOS.contains(r.statusCode()) || "validar_receptor".equals(texto(error, "step")));
        throw new FelException(noRealizada ? Resultado.NO_REALIZADA : Resultado.INDETERMINADO,
                mensaje(r.statusCode(), json, error), null);
    }

    private static String mensaje(int estado, JsonObject json, JsonObject error) {
        String m = json == null ? "" : texto(json, "message");
        if (m.isEmpty()) {
            m = texto(error, "message");
        }
        if (m.isEmpty()) {
            m = switch (estado) {
                case 401 -> "El token no es válido o fue revocado.";
                case 403 -> "El plan está inactivo o llegó a su límite.";
                case 429 -> "Demasiadas solicitudes. Espere un momento.";
                default -> "El servicio FEL respondió con un error.";
            };
        }
        // Laravel devuelve el detalle de los campos inválidos en "errors"
        JsonElement campos = json == null ? null : json.get("errors");
        String detalle = campos == null || campos.isJsonNull() ? "" : " " + campos;
        String completo = m + detalle + " (HTTP " + estado + ")";
        return completo.length() > 600 ? completo.substring(0, 600) : completo;
    }

    static String texto(JsonObject o, String campo) {
        JsonElement e = o.get(campo);
        return e == null || !e.isJsonPrimitive() ? "" : e.getAsString().trim();
    }

    private static boolean verdadero(JsonObject o, String campo) {
        return "true".equalsIgnoreCase(texto(o, campo));
    }
}
