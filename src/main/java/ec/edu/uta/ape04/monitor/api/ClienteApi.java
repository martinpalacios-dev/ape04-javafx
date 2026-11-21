package ec.edu.uta.ape04.monitor.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ec.edu.uta.ape04.monitor.modelo.Identidad;
import ec.edu.uta.ape04.monitor.modelo.Notificacion;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Cliente HTTP de solo lectura contra NGINX.
 * - Login: POST /oauth/token (form-urlencoded) SIN Authorization; NGINX agrega las credenciales del cliente.
 * - El token vive solo en memoria (este objeto); nunca se escribe en disco ni en el registro.
 */
public class ClienteApi {
    private static final Duration TIEMPO = Duration.ofSeconds(10);
    private static final ObjectMapper JSON = new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /** Resultado de una petición para el registro de actividad (sin datos sensibles). */
    public record Respuesta<T>(T datos, int status, String ruta, long milisegundos) { }

    private final HttpClient http;
    private final String base;
    private volatile String token;
    private volatile Instant expiraEn;

    public ClienteApi(String urlBase) {
        this.base = urlBase;
        this.http = HttpClient.newBuilder().connectTimeout(TIEMPO).version(HttpClient.Version.HTTP_1_1).build();
    }

    public String urlBase() { return base; }
    public boolean tieneSesion() { return token != null; }
    public Instant expiraEn() { return expiraEn; }
    public void cerrarSesion() { token = null; expiraEn = null; }

    /** POST /oauth/token y luego GET /api/identidad. La contraseña no se guarda. */
    public Identidad iniciarSesion(String usuario, char[] contrasena) throws ErrorApi {
        String cuerpo = "grant_type=password&username=" + url(usuario) + "&password=" + url(new String(contrasena));
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/oauth/token"))
                .timeout(TIEMPO)
                .header("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> r = enviar(req);
        if (r.statusCode() != 200) throw LectorErrores.leer(r.statusCode(), r.body(), true);
        try {
            JsonNode j = JSON.readTree(r.body());
            String t = j.path("access_token").asText(null);
            if (t == null || t.isBlank()) throw new ErrorApi(ErrorApi.Tipo.DESCONOCIDO, 200, "El servidor no devolvió un token.", null, null);
            long segundos = j.path("expires_in").asLong(3600);
            token = t;
            expiraEn = Instant.now().plusSeconds(segundos);
        } catch (IOException e) {
            throw new ErrorApi(ErrorApi.Tipo.DESCONOCIDO, 200, "La respuesta del login no es válida.", null, null);
        }
        try {
            return obtener("/api/identidad", new TypeReference<Identidad>() { }).datos();
        } catch (ErrorApi e) {
            cerrarSesion();
            throw e;
        }
    }

    /** Primera carga: GET /api/notificaciones?limit=50 (las más nuevas primero). */
    public Respuesta<List<Notificacion>> ultimas(int limit) throws ErrorApi {
        return obtener("/api/notificaciones?limit=" + limit, new TypeReference<List<Notificacion>>() { });
    }

    /** Sondeo: GET /api/notificaciones?desdeId=N&limit=M (solo id &gt; N, ascendente). */
    public Respuesta<List<Notificacion>> desde(long desdeId, int limit) throws ErrorApi {
        return obtener("/api/notificaciones?desdeId=" + desdeId + "&limit=" + limit, new TypeReference<List<Notificacion>>() { });
    }

    private <T> Respuesta<T> obtener(String ruta, TypeReference<T> tipo) throws ErrorApi {
        String t = token;
        if (t == null) throw new ErrorApi(ErrorApi.Tipo.NO_AUTENTICADO, 401, "Su sesión venció o no es válida. Inicie sesión de nuevo.", null, null);
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + ruta))
                .timeout(TIEMPO)
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + t)
                .GET().build();
        long inicio = System.nanoTime();
        HttpResponse<String> r = enviar(req);
        long ms = (System.nanoTime() - inicio) / 1_000_000;
        if (r.statusCode() != 200) throw LectorErrores.leer(r.statusCode(), r.body(), false);
        try {
            return new Respuesta<>(JSON.readValue(r.body(), tipo), r.statusCode(), ruta, ms);
        } catch (IOException e) {
            throw new ErrorApi(ErrorApi.Tipo.DESCONOCIDO, r.statusCode(), "La respuesta del servidor no tiene el formato esperado.", null, null);
        }
    }

    private HttpResponse<String> enviar(HttpRequest req) throws ErrorApi {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw LectorErrores.tiempoAgotado();
        } catch (ConnectException e) {
            throw LectorErrores.sinConexion();
        } catch (IOException e) {
            throw LectorErrores.sinConexion();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErrorApi(ErrorApi.Tipo.DESCONOCIDO, 0, "La operación fue cancelada.", null, null);
        }
    }

    /** Analiza una lista JSON de notificaciones (usado también por las pruebas). */
    public static List<Notificacion> analizar(String json) throws IOException {
        return JSON.readValue(json, new TypeReference<List<Notificacion>>() { });
    }

    private static String url(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
}
