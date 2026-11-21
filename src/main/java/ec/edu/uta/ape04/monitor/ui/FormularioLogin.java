package ec.edu.uta.ape04.monitor.ui;

import ec.edu.uta.ape04.monitor.api.ClienteApi;
import ec.edu.uta.ape04.monitor.api.ErrorApi;
import ec.edu.uta.ape04.monitor.modelo.Identidad;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Formulario de inicio de sesión reutilizable (pantalla de login y diálogo de sesión vencida).
 * Las credenciales solo existen en estos campos; la contraseña se borra después de enviarla.
 */
public class FormularioLogin extends VBox {
    private final TextField usuario = new TextField();
    private final PasswordField clave = new PasswordField();
    private final TextField claveVisible = new TextField();
    private final ToggleButton ver = new ToggleButton();
    private final Label errorUsuario = new Label(), errorClave = new Label();
    private final VBox aviso = new VBox();
    private final Button ingresar = new Button("Ingresar");
    private final ClienteApi api;
    private final Consumer<Identidad> alIngresar;
    private final Consumer<String> registrar;

    public FormularioLogin(ClienteApi api, String usuarioInicial, Consumer<Identidad> alIngresar, Consumer<String> registrar) {
        this.api = api; this.alIngresar = alIngresar; this.registrar = registrar;
        getStyleClass().add("formulario-login");
        setSpacing(14);

        usuario.setId("usuario");
        usuario.setPromptText("usuario_consulta");
        usuario.setAccessibleText("Usuario");
        if (usuarioInicial != null) usuario.setText(usuarioInicial);
        usuario.textProperty().addListener((o, a, n) -> {
            if (n.contains(" ")) usuario.setText(n.replace(" ", ""));
            marcar(usuario, errorUsuario, null, "Por ejemplo: usuario_consulta");
        });

        clave.setId("contrasena");
        clave.setAccessibleText("Contraseña");
        claveVisible.setAccessibleText("Contraseña visible");
        claveVisible.textProperty().bindBidirectional(clave.textProperty());
        claveVisible.setVisible(false);
        claveVisible.setManaged(false);
        clave.textProperty().addListener((o, a, n) -> marcar(clave, errorClave, null, "Distingue mayúsculas y minúsculas."));

        ver.setGraphic(Iconos.crear(Iconos.OJO, 16));
        ver.getStyleClass().add("btn-icono");
        ver.setAccessibleText("Mostrar contraseña");
        ver.setFocusTraversable(true);
        ver.selectedProperty().addListener((o, a, mostrar) -> {
            claveVisible.setVisible(mostrar); claveVisible.setManaged(mostrar);
            clave.setVisible(!mostrar); clave.setManaged(!mostrar);
            ver.setGraphic(Iconos.crear(mostrar ? Iconos.OJO_NO : Iconos.OJO, 16));
            ver.setAccessibleText(mostrar ? "Ocultar contraseña" : "Mostrar contraseña");
        });
        HBox.setHgrow(clave, Priority.ALWAYS);
        HBox.setHgrow(claveVisible, Priority.ALWAYS);
        HBox filaClave = new HBox(6, new StackPane(clave, claveVisible), ver);
        HBox.setHgrow(filaClave.getChildren().get(0), Priority.ALWAYS);
        filaClave.setAlignment(Pos.CENTER_LEFT);

        errorUsuario.getStyleClass().add("campo-ayuda");
        errorClave.getStyleClass().add("campo-ayuda");
        marcar(usuario, errorUsuario, null, "Por ejemplo: usuario_consulta");
        marcar(clave, errorClave, null, "Distingue mayúsculas y minúsculas.");

        ingresar.setId("ingresar");
        ingresar.getStyleClass().addAll("btn", "btn-primario");
        ingresar.setDefaultButton(true);
        ingresar.setMaxWidth(Double.MAX_VALUE);
        ingresar.setOnAction(e -> enviar());

        Label lUsuario = new Label("Usuario *"); lUsuario.setLabelFor(usuario); lUsuario.getStyleClass().add("campo-etiqueta");
        Label lClave = new Label("Contraseña *"); lClave.setLabelFor(clave); lClave.getStyleClass().add("campo-etiqueta");
        aviso.setManaged(false);
        getChildren().addAll(aviso,
                new VBox(4, lUsuario, usuario, errorUsuario),
                new VBox(4, lClave, filaClave, errorClave),
                ingresar);
    }

    public void enfocar() {
        Platform.runLater(() -> (usuario.getText().isBlank() ? usuario : clave).requestFocus());
    }

    public void mostrarAviso(String titulo, String mensaje, String tipo) {
        aviso.getChildren().setAll(Avisos.crear(titulo, mensaje, tipo));
        aviso.setManaged(true);
        aviso.setVisible(true);
    }

    private void ocultarAviso() { aviso.getChildren().clear(); aviso.setManaged(false); }

    private static void marcar(javafx.scene.control.Control c, Label ayuda, String error, String normal) {
        c.getStyleClass().remove("con-error");
        ayuda.getStyleClass().remove("ayuda-error");
        if (error != null) {
            c.getStyleClass().add("con-error");
            ayuda.getStyleClass().add("ayuda-error");
            ayuda.setText("⚠ " + error);
        } else {
            ayuda.setText(normal);
        }
    }

    private void enviar() {
        if (ingresar.isDisabled()) return; // sin doble envío
        String u = usuario.getText().trim();
        boolean faltaU = u.isEmpty(), faltaC = clave.getText().isEmpty();
        marcar(usuario, errorUsuario, faltaU ? "Escriba su usuario." : null, "Por ejemplo: usuario_consulta");
        marcar(clave, errorClave, faltaC ? "Escriba su contraseña." : null, "Distingue mayúsculas y minúsculas.");
        if (faltaU) { usuario.requestFocus(); return; }
        if (faltaC) { clave.requestFocus(); return; }

        char[] c = clave.getText().toCharArray();
        clave.clear(); // la contraseña no permanece en el campo
        ocupado(true);
        ocultarAviso();
        Task<Identidad> t = new Task<>() {
            @Override protected Identidad call() throws Exception {
                try { return api.iniciarSesion(u, c); } finally { Arrays.fill(c, '\0'); }
            }
        };
        t.setOnSucceeded(e -> {
            ocupado(false);
            registrar.accept("POST /oauth/token → 200 · GET /api/identidad → 200 (" + u + ")");
            alIngresar.accept(t.getValue());
        });
        t.setOnFailed(e -> {
            ocupado(false);
            Throwable ex = t.getException();
            ErrorApi err = ex instanceof ErrorApi ea ? ea : new ErrorApi(ErrorApi.Tipo.DESCONOCIDO, 0, "Error inesperado: " + ex.getMessage(), null, null);
            registrar.accept("POST /oauth/token → " + err.resumenTecnico());
            mostrarAviso(err.titulo(), err.getMessage(), "error");
            if (err.tipo() == ErrorApi.Tipo.NO_AUTENTICADO) marcar(clave, errorClave, "Verifique el usuario y la contraseña.", "");
            clave.requestFocus();
        });
        Thread hilo = new Thread(t, "login");
        hilo.setDaemon(true);
        hilo.start();
    }

    private void ocupado(boolean si) {
        usuario.setDisable(si); clave.setDisable(si); claveVisible.setDisable(si); ver.setDisable(si);
        ingresar.setDisable(si);
        if (si) {
            ProgressIndicator p = new ProgressIndicator();
            p.setPrefSize(16, 16);
            p.getStyleClass().add("spinner");
            ingresar.setGraphic(p);
            ingresar.setText("Verificando credenciales…");
        } else {
            ingresar.setGraphic(null);
            ingresar.setText("Ingresar");
        }
    }
}
