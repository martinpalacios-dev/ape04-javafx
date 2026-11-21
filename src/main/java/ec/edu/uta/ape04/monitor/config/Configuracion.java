package ec.edu.uta.ape04.monitor.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Configuración sin credenciales. Orden de prioridad:
 * 1) variables de entorno APE04_API_URL y APE04_SONDEO_S,
 * 2) config.properties en la carpeta de trabajo,
 * 3) valores por defecto (NGINX en 127.0.0.1:8090, sondeo cada 4 s).
 */
public final class Configuracion {
    public static final String URL_POR_DEFECTO = "http://127.0.0.1:8090";
    public static final int SONDEO_MIN = 3, SONDEO_MAX = 5, SONDEO_POR_DEFECTO = 4;

    private final String urlBase;
    private final int sondeoSegundos;
    private final String origen;

    public Configuracion(String urlBase, int sondeoSegundos, String origen) {
        this.urlBase = normalizarUrl(urlBase);
        this.sondeoSegundos = limitarSondeo(sondeoSegundos);
        this.origen = origen;
    }

    public static Configuracion cargar() {
        Properties p = new Properties();
        String origen = "valores por defecto";
        Path archivo = Path.of("config.properties");
        if (Files.isRegularFile(archivo)) {
            try (Reader r = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
                p.load(r);
                origen = "config.properties";
            } catch (IOException e) {
                origen = "valores por defecto (no se pudo leer config.properties)";
            }
        } else {
            try (InputStream in = Configuracion.class.getResourceAsStream("/config.properties")) {
                if (in != null) { p.load(in); origen = "config.properties (recurso)"; }
            } catch (IOException ignored) { /* se usan los valores por defecto */ }
        }
        String url = p.getProperty("api.url", URL_POR_DEFECTO);
        String sondeo = p.getProperty("sondeo.segundos", String.valueOf(SONDEO_POR_DEFECTO));
        String envUrl = System.getenv("APE04_API_URL");
        String envSondeo = System.getenv("APE04_SONDEO_S");
        if (envUrl != null && !envUrl.isBlank()) { url = envUrl; origen = "variables de entorno"; }
        if (envSondeo != null && !envSondeo.isBlank()) { sondeo = envSondeo; origen = "variables de entorno"; }
        int s;
        try { s = Integer.parseInt(sondeo.trim()); } catch (NumberFormatException e) { s = SONDEO_POR_DEFECTO; }
        return new Configuracion(url, s, origen);
    }

    /** El sondeo nunca es más rápido que cada 3 s ni más lento que cada 5 s. */
    public static int limitarSondeo(int segundos) {
        return Math.max(SONDEO_MIN, Math.min(SONDEO_MAX, segundos));
    }

    static String normalizarUrl(String url) {
        String u = (url == null || url.isBlank()) ? URL_POR_DEFECTO : url.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    public String urlBase() { return urlBase; }
    public int sondeoSegundos() { return sondeoSegundos; }
    public String origen() { return origen; }
}
