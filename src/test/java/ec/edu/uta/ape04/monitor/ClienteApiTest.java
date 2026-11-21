package ec.edu.uta.ape04.monitor;

import com.sun.net.httpserver.HttpServer;
import ec.edu.uta.ape04.monitor.api.ClienteApi;
import ec.edu.uta.ape04.monitor.api.ErrorApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Servidor simulado con el HttpServer del JDK: comprueba el contrato real del cliente. */
class ClienteApiTest {
    private HttpServer servidor;
    private String base;
    private final AtomicReference<String> authLogin = new AtomicReference<>("sin-llamar");
    private final AtomicReference<String> ultimaRuta = new AtomicReference<>();

    @BeforeEach
    void iniciar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/oauth/token", ex -> {
            authLogin.set(String.valueOf(ex.getRequestHeaders().getFirst("Authorization")));
            String cuerpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            boolean ok = cuerpo.contains("username=usuario_consulta") && cuerpo.contains("password=clave") && cuerpo.contains("grant_type=password");
            responder(ex, ok ? 200 : 400, ok ? "{\"access_token\":\"tok-prueba\",\"expires_in\":3600,\"token_type\":\"bearer\"}" : "{\"error\":\"invalid_grant\"}");
        });
        servidor.createContext("/api/identidad", ex -> {
            boolean ok = "Bearer tok-prueba".equals(ex.getRequestHeaders().getFirst("Authorization"));
            responder(ex, ok ? 200 : 401, ok ? "{\"usuario\":\"usuario_consulta\",\"roles\":[\"ROLE_CONSULTA\"]}" : "{\"title\":\"No autenticado\",\"status\":401}");
        });
        servidor.createContext("/api/notificaciones", ex -> {
            ultimaRuta.set(ex.getRequestURI().toString());
            if (!"Bearer tok-prueba".equals(ex.getRequestHeaders().getFirst("Authorization"))) { responder(ex, 401, "{\"title\":\"No autenticado\",\"status\":401}"); return; }
            String q = ex.getRequestURI().getQuery();
            if (q.contains("desdeId=60")) responder(ex, 200, "[]");
            else if (q.contains("desdeId=")) responder(ex, 502, "<html>502 Bad Gateway</html>");
            else responder(ex, 200, "[{\"id\":60,\"eventoId\":\"e\",\"ventaId\":42,\"vehiculoId\":102,\"tipo\":\"VENTA\",\"mensaje\":\"ok\",\"fechaUtc\":\"2026-11-21T06:12:01\"}]");
        });
        servidor.start();
        base = "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void detener() { servidor.stop(0); }

    private static void responder(com.sun.net.httpserver.HttpExchange ex, int status, String cuerpo) throws java.io.IOException {
        byte[] b = cuerpo.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }

    @Test
    void loginSinAuthorizationYConsultaConBearer() throws Exception {
        var c = new ClienteApi(base);
        var id = c.iniciarSesion("usuario_consulta", "clave".toCharArray());
        assertEquals("null", authLogin.get(), "el login no debe enviar Authorization (lo pone NGINX)");
        assertEquals("CONSULTA", id.rol());
        var r = c.ultimas(50);
        assertEquals("/api/notificaciones?limit=50", ultimaRuta.get());
        assertEquals(42L, r.datos().get(0).ventaId());
        assertTrue(c.desde(60, 100).datos().isEmpty(), "200 con [] es lista vacía, no error");
        assertEquals("/api/notificaciones?desdeId=60&limit=100", ultimaRuta.get());
    }

    @Test
    void loginInvalidoTieneMensajeClaro() {
        var c = new ClienteApi(base);
        ErrorApi e = assertThrows(ErrorApi.class, () -> c.iniciarSesion("usuario_consulta", "mala".toCharArray()));
        assertEquals("Usuario o contraseña incorrectos.", e.getMessage());
        assertFalse(c.tieneSesion());
    }

    @Test
    void erroresSeDistinguenDeListaVacia() throws Exception {
        var c = new ClienteApi(base);
        c.iniciarSesion("usuario_consulta", "clave".toCharArray());
        ErrorApi e502 = assertThrows(ErrorApi.class, () -> c.desde(5, 100));
        assertTrue(e502.recuperable());
        c.cerrarSesion();
        ErrorApi e401 = assertThrows(ErrorApi.class, () -> c.ultimas(50));
        assertEquals(ErrorApi.Tipo.NO_AUTENTICADO, e401.tipo());
    }

    @Test
    void servidorApagadoEsSinConexion() {
        var c = new ClienteApi("http://127.0.0.1:1");
        ErrorApi e = assertThrows(ErrorApi.class, () -> c.iniciarSesion("u", "c".toCharArray()));
        assertEquals(ErrorApi.Tipo.SIN_CONEXION, e.tipo());
    }
}
