package ec.edu.uta.ape04.monitor.ui;

import ec.edu.uta.ape04.monitor.modelo.Notificacion;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Búsqueda del monitor:
 * - Un número (con o sin "#") coincide con el número de venta, de vehículo o la id de la notificación.
 * - Un texto busca en el mensaje y el tipo, sin distinguir mayúsculas ni tildes.
 */
public final class Busqueda {
    private Busqueda() { }

    public static Predicate<Notificacion> predicado(String texto) {
        String t = texto == null ? "" : texto.trim().replaceFirst("^#", "").trim();
        if (t.isEmpty()) return n -> true;
        if (t.matches("\\d{1,18}")) {
            long num = Long.parseLong(t);
            return n -> n.id() == num || igual(n.ventaId(), num) || igual(n.vehiculoId(), num);
        }
        String buscado = normalizar(t);
        return n -> normalizar(n.mensaje()).contains(buscado) || normalizar(n.tipo()).contains(buscado);
    }

    private static boolean igual(Long a, long b) { return a != null && a == b; }

    static String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
