package ec.edu.uta.ape04.monitor.modelo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;

/**
 * Notificación tal como la entrega GET /api/notificaciones.
 * fechaUtc llega SIN "Z" pero está en UTC (por ejemplo "2026-11-21T06:12:01").
 * Las notificaciones REGISTRO, ACTUALIZACION y ELIMINACION llegan sin eventoId ni ventaId.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Notificacion(long id, String eventoId, Long ventaId, Long vehiculoId,
                           String tipo, String mensaje, String fechaUtc) {

    public boolean esVenta() { return "VENTA".equalsIgnoreCase(tipo); }

    /** Convierte fechaUtc (con o sin "Z", con o sin fracción de segundo) a la zona horaria local. */
    public ZonedDateTime fechaLocal(ZoneId zona) {
        if (fechaUtc == null || fechaUtc.isBlank()) return null;
        String t = fechaUtc.trim();
        try {
            if (t.endsWith("Z") || t.matches(".*[+-]\\d\\d:\\d\\d$")) {
                return java.time.OffsetDateTime.parse(t).atZoneSameInstant(zona);
            }
            return LocalDateTime.parse(t).atZone(ZoneOffset.UTC).withZoneSameInstant(zona);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public ZonedDateTime fechaLocal() { return fechaLocal(ZoneId.systemDefault()); }
}
