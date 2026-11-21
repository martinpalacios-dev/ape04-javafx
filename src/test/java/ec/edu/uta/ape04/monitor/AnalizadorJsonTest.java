package ec.edu.uta.ape04.monitor;

import ec.edu.uta.ape04.monitor.api.ClienteApi;
import ec.edu.uta.ape04.monitor.api.ErrorApi;
import ec.edu.uta.ape04.monitor.api.LectorErrores;
import ec.edu.uta.ape04.monitor.modelo.Notificacion;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalizadorJsonTest {

    @Test
    void analizaVentaYNotificacionHttpSinEventoNiVenta() throws Exception {
        String json = """
            [{"id":58,"eventoId":"9fc01415-ba82-4dc9-9c3f-70282c8b6b34","ventaId":42,"vehiculoId":102,"tipo":"VENTA","mensaje":"Venta 42 registrada","fechaUtc":"2026-11-21T06:12:01"},
             {"id":57,"eventoId":null,"ventaId":null,"vehiculoId":102,"tipo":"ACTUALIZACION","mensaje":"Vehículo actualizado","fechaUtc":"2026-11-21T06:00:00.123456","extra":"se ignora"}]
            """;
        List<Notificacion> l = ClienteApi.analizar(json);
        assertEquals(2, l.size());
        assertTrue(l.get(0).esVenta());
        assertEquals(42L, l.get(0).ventaId());
        assertNull(l.get(1).ventaId());
        assertFalse(l.get(1).esVenta());
    }

    @Test
    void fechaUtcSinZSeConvierteAHoraDeEcuador() throws Exception {
        Notificacion n = ClienteApi.analizar("[{\"id\":1,\"tipo\":\"VENTA\",\"fechaUtc\":\"2026-11-21T06:12:01\"}]").get(0);
        var local = n.fechaLocal(ZoneId.of("America/Guayaquil"));
        assertEquals(1, local.getHour());   // 06:12 UTC = 01:12 en Ecuador (UTC-5)
        assertEquals(12, local.getMinute());
        assertNull(new Notificacion(2, null, null, null, "VENTA", "", "no-es-fecha").fechaLocal());
    }

    @Test
    void lectorDeErroresToleraLosFormatosReales() {
        ErrorApi e401 = LectorErrores.leer(401, "{\"title\":\"No autenticado\",\"status\":401}", false);
        assertEquals(ErrorApi.Tipo.NO_AUTENTICADO, e401.tipo());
        assertFalse(e401.recuperable());

        ErrorApi e502 = LectorErrores.leer(502, "<html><body>502 Bad Gateway</body></html>", false);
        assertEquals(ErrorApi.Tipo.SERVICIO_NO_DISPONIBLE, e502.tipo());
        assertTrue(e502.recuperable());

        ErrorApi login = LectorErrores.leer(400, "{\"error\":\"invalid_grant\"}", true);
        assertEquals("Usuario o contraseña incorrectos.", login.getMessage());

        ErrorApi e404 = LectorErrores.leer(404, "{\"detail\":\"No existe\",\"status\":404,\"codigo\":\"X\",\"traceId\":\"ab12\"}", false);
        assertEquals("No existe", e404.getMessage());
        assertEquals("HTTP 404 · X · traceId ab12", e404.resumenTecnico());
    }
}
