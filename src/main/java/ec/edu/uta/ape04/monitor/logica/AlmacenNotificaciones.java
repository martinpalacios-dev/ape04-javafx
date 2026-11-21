package ec.edu.uta.ape04.monitor.logica;

import ec.edu.uta.ape04.monitor.modelo.Notificacion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lógica pura (sin JavaFX) del monitor: deduplicación por id y cálculo de maxId.
 * Así el sondeo con desdeId nunca repite ni pierde notificaciones.
 */
public class AlmacenNotificaciones {
    private final Set<Long> ids = new HashSet<>();
    private long maxId = 0;

    /**
     * Incorpora un lote (en cualquier orden) y devuelve SOLO las notificaciones nuevas,
     * ordenadas de la más nueva a la más antigua (como se muestran en la tabla).
     */
    public List<Notificacion> incorporar(List<Notificacion> lote) {
        List<Notificacion> nuevas = new ArrayList<>();
        if (lote == null) return nuevas;
        for (Notificacion n : lote) {
            if (n != null && ids.add(n.id())) {
                nuevas.add(n);
                if (n.id() > maxId) maxId = n.id();
            }
        }
        nuevas.sort(Comparator.comparingLong(Notificacion::id).reversed());
        return nuevas;
    }

    public long maxId() { return maxId; }
    public int total() { return ids.size(); }
    public boolean contiene(long id) { return ids.contains(id); }

    public void limpiar() { ids.clear(); maxId = 0; }
}
