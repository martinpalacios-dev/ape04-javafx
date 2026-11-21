package ec.edu.uta.ape04.monitor.logica;

/** Retroceso exponencial ante fallos recuperables: 4, 8, 16, 30, 30… segundos. */
public final class Retroceso {
    public static final int MAXIMO_S = 30;
    /** A partir de este intento el estado pasa de "Reconectando" a "Sin conexión". */
    public static final int INTENTOS_ANTES_DE_SIN_CONEXION = 4;

    private Retroceso() { }

    public static int segundos(int intento, int base) {
        if (intento <= 0) return base;
        long s = (long) base << Math.min(intento - 1, 10);
        return (int) Math.min(MAXIMO_S, s);
    }
}
