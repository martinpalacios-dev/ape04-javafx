package ec.edu.uta.ape04.monitor;

/** Punto de entrada sin herencia de Application (permite ejecutar el JAR sin module-path). */
public final class Launcher {
    private Launcher() { }

    public static void main(String[] args) { App.main(args); }
}
