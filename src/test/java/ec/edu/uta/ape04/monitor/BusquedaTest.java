package ec.edu.uta.ape04.monitor;

import ec.edu.uta.ape04.monitor.modelo.Notificacion;
import ec.edu.uta.ape04.monitor.ui.Busqueda;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BusquedaTest {
    private final Notificacion venta42 = new Notificacion(11, "e", 42L, 102L, "VENTA", "Venta 42 completada (vehículo 102)", "2026-11-21T06:12:02");
    private final Notificacion registro = new Notificacion(3, null, null, 42L, "REGISTRO", "Vehículo registrado", "2026-11-18T10:00:00");

    @Test
    void numeroBuscaVentaVehiculoOId() {
        assertTrue(Busqueda.predicado("42").test(venta42));      // ventaId
        assertTrue(Busqueda.predicado("#42").test(registro));    // vehiculoId
        assertTrue(Busqueda.predicado("11").test(venta42));      // id de la notificación
        assertFalse(Busqueda.predicado("4").test(venta42));      // no por coincidencia parcial
    }

    @Test
    void textoSinTildesNiMayusculas() {
        assertTrue(Busqueda.predicado("VEHICULO 102").test(venta42));
        assertTrue(Busqueda.predicado("registro").test(registro));
        assertFalse(Busqueda.predicado("eliminado").test(venta42));
    }

    @Test
    void vacioNoFiltra() {
        assertTrue(Busqueda.predicado("  ").test(venta42));
        assertTrue(Busqueda.predicado(null).test(registro));
    }
}
