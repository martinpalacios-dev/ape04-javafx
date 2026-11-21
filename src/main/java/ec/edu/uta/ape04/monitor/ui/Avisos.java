package ec.edu.uta.ape04.monitor.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Avisos en línea (error, advertencia, información, éxito) con ícono, título y texto. */
final class Avisos {
    private Avisos() { }

    static HBox crear(String titulo, String mensaje, String tipo, Node... acciones) {
        String icono = switch (tipo) {
            case "error", "advertencia" -> Iconos.ALERTA;
            case "exito" -> Iconos.OK;
            default -> Iconos.INFO;
        };
        Label t = new Label(titulo);
        t.getStyleClass().add("aviso-titulo");
        Label m = new Label(mensaje);
        m.setWrapText(true);
        m.getStyleClass().add("aviso-texto");
        VBox textos = new VBox(2, t, m);
        textos.setMinWidth(0);
        HBox.setHgrow(textos, Priority.ALWAYS);
        HBox caja = new HBox(10, Iconos.crear(icono, 20), textos);
        for (Node accion : acciones) {
            // el botón del aviso nunca se recorta: el texto del mensaje es el que se ajusta
            if (accion instanceof javafx.scene.layout.Region r) r.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            caja.getChildren().add(accion);
        }
        caja.setAlignment(Pos.CENTER_LEFT);
        caja.getStyleClass().addAll("aviso", "aviso-" + tipo);
        caja.setAccessibleText(titulo + ". " + mensaje);
        return caja;
    }
}
