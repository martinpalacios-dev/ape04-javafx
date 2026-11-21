package ec.edu.uta.ape04.monitor.ui;

import ec.edu.uta.ape04.monitor.api.ClienteApi;
import ec.edu.uta.ape04.monitor.modelo.Identidad;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.function.Consumer;

/** Diálogo modal para volver a iniciar sesión tras un 401 sin perder las notificaciones cargadas. */
final class ReautenticacionDialogo {
    private ReautenticacionDialogo() { }

    static void mostrar(Stage duena, ClienteApi api, String usuario, Consumer<String> registrar, Consumer<Identidad> alRenovar) {
        Stage d = new Stage();
        d.initOwner(duena);
        d.initModality(Modality.WINDOW_MODAL);
        d.setTitle("Sesión vencida");
        d.setResizable(false);
        FormularioLogin f = new FormularioLogin(api, usuario, id -> { d.close(); alRenovar.accept(id); }, registrar);
        f.mostrarAviso("Su sesión venció", "Inicie sesión de nuevo para reanudar el sondeo. Las notificaciones cargadas se conservan.", "advertencia");
        Label t = new Label("Volver a iniciar sesión");
        t.getStyleClass().add("titulo-login");
        Button cancelar = new Button("Ahora no");
        cancelar.getStyleClass().addAll("btn", "btn-secundario");
        cancelar.setMaxWidth(Double.MAX_VALUE);
        cancelar.setCancelButton(true);
        cancelar.setOnAction(e -> d.close());
        VBox raiz = new VBox(14, t, f, cancelar);
        raiz.getStyleClass().addAll("dialogo", "tarjeta");
        raiz.setPrefWidth(420);
        Scene s = new Scene(raiz);
        s.getStylesheets().addAll(duena.getScene().getStylesheets());
        s.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) d.close(); });
        d.setScene(s);
        d.setOnShown(e -> f.enfocar());
        d.show();
    }
}
