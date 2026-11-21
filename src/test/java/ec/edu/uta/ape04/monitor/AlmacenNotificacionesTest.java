package ec.edu.uta.ape04.monitor;

import ec.edu.uta.ape04.monitor.config.Configuracion;
import ec.edu.uta.ape04.monitor.logica.AlmacenNotificaciones;
import ec.edu.uta.ape04.monitor.logica.Retroceso;
import ec.edu.uta.ape04.monitor.modelo.Notificacion;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AlmacenNotificacionesTest {
    private static Notificacion n(long id) { return new Notificacion(id, null, id, 1L, "VENTA", "m" + id, "2026-11-21T06:00:00"); }

    @Test
    void primeraCargaCalculaMaxIdYOrdenaDeMasNuevaAMasAntigua() {
        var a = new AlmacenNotificaciones();
        List<Notificacion> nuevas = a.incorporar(List.of(n(10), n(12), n(11)));
        assertEquals(12, a.maxId());
        assertEquals(List.of(12L, 11L, 10L), nuevas.stream().map(Notificacion::id).toList());
    }

    @Test
    void deduplicaPorIdAunqueElServidorRepita() {
        var a = new AlmacenNotificaciones();
        a.incorporar(List.of(n(1), n(2)));
        List<Notificacion> nuevas = a.incorporar(List.of(n(2), n(3), n(3)));
        assertEquals(List.of(3L), nuevas.stream().map(Notificacion::id).toList());
        assertEquals(3, a.total());
        assertEquals(3, a.maxId());
    }

    @Test
    void loteVacioNoCambiaMaxId() {
        var a = new AlmacenNotificaciones();
        a.incorporar(List.of(n(7)));
        assertTrue(a.incorporar(List.of()).isEmpty());
        assertTrue(a.incorporar(null).isEmpty());
        assertEquals(7, a.maxId());
    }

    @Test
    void retrocesoExponencialDe4A30() {
        assertEquals(4, Retroceso.segundos(1, 4));
        assertEquals(8, Retroceso.segundos(2, 4));
        assertEquals(16, Retroceso.segundos(3, 4));
        assertEquals(30, Retroceso.segundos(4, 4));
        assertEquals(30, Retroceso.segundos(50, 4));
    }

    @Test
    void elSondeoSeLimitaEntre3Y5Segundos() {
        assertEquals(3, Configuracion.limitarSondeo(1));
        assertEquals(4, Configuracion.limitarSondeo(4));
        assertEquals(5, Configuracion.limitarSondeo(60));
    }
}
