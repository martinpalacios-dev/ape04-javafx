package ec.edu.uta.ape04.monitor.ui;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.ListView;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Registro de actividad: hora, petición y resultado. Nunca incluye el token ni la contraseña. */
final class RegistroActividad {
    private static final int MAXIMO = 300;
    private static final DateTimeFormatter H = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final ObservableList<String> items = FXCollections.observableArrayList();
    private final ListView<String> vista = new ListView<>(items);

    RegistroActividad() {
        vista.setPrefHeight(150);
        vista.getStyleClass().add("lista-actividad");
        vista.setAccessibleText("Registro de actividad, la entrada más reciente primero");
        vista.setPlaceholder(new javafx.scene.control.Label("Sin actividad todavía."));
    }

    void agregar(String texto) {
        items.add(0, H.format(LocalTime.now()) + "   " + texto);
        if (items.size() > MAXIMO) items.remove(MAXIMO, items.size());
    }

    ObservableList<String> items() { return items; }
    ListView<String> vista() { return vista; }
}
