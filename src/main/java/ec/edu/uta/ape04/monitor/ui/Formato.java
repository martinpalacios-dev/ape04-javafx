package ec.edu.uta.ape04.monitor.ui;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

final class Formato {
    static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private Formato() { }

    static String fecha(ZonedDateTime f) { return f == null ? "—" : FECHA_HORA.format(f); }
    static String hora(ZonedDateTime f) { return f == null ? "—" : HORA.format(f); }
    static String id(Long v) { return v == null ? "—" : "#" + v; }
}
