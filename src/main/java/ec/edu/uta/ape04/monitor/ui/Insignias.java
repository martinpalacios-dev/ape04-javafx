package ec.edu.uta.ape04.monitor.ui;

import javafx.scene.control.Label;

/** Insignias con color, ícono Y texto (la información nunca depende solo del color). */
public final class Insignias {
    private Insignias() { }

    public static Label tipo(String tipo) {
        String t = tipo == null ? "—" : tipo.toUpperCase();
        String texto, clase, icono;
        switch (t) {
            case "VENTA" -> { texto = "Venta"; clase = "insignia-exito"; icono = Iconos.VENTA; }
            case "REGISTRO" -> { texto = "Registro"; clase = "insignia-info"; icono = Iconos.REGISTRO; }
            case "ACTUALIZACION" -> { texto = "Actualización"; clase = "insignia-advertencia"; icono = Iconos.EDITAR; }
            case "ELIMINACION" -> { texto = "Eliminación"; clase = "insignia-error"; icono = Iconos.ELIMINAR; }
            default -> { texto = t; clase = "insignia-neutro"; icono = Iconos.INFO; }
        }
        Label l = new Label(texto, Iconos.crear(icono, 13));
        l.getStyleClass().addAll("insignia", clase);
        l.setAccessibleText("Tipo " + texto);
        return l;
    }
}
