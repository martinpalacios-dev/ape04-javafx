package ec.edu.uta.ape04.monitor;

import ec.edu.uta.ape04.monitor.api.ClienteApi;
import ec.edu.uta.ape04.monitor.config.Configuracion;
import ec.edu.uta.ape04.monitor.modelo.Identidad;
import ec.edu.uta.ape04.monitor.ui.FormularioLogin;
import ec.edu.uta.ape04.monitor.ui.Iconos;
import ec.edu.uta.ape04.monitor.ui.MonitorVista;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/** Monitor de notificaciones de venta (JavaFX). Solo consume GET /api/notificaciones por NGINX. */
public class App extends Application {
    private Stage ventana;
    private Scene escena;
    private Configuracion cfg;
    private ClienteApi api;
    private MonitorVista monitor;

    @Override
    public void start(Stage stage) {
        ventana = stage;
        cfg = Configuracion.cargar();
        api = new ClienteApi(cfg.urlBase());
        escena = new Scene(new StackPane(), 1200, 760);
        escena.getStylesheets().add(getClass().getResource("/ec/edu/uta/ape04/monitor/estilos.css").toExternalForm());
        stage.setScene(escena);
        stage.setTitle("AutoGestión · Monitor de notificaciones");
        stage.setMinWidth(960);
        stage.setMinHeight(600);
        stage.setOnCloseRequest(e -> { if (monitor != null) monitor.detener(); api.cerrarSesion(); Platform.exit(); });
        mostrarLogin(null);
        stage.show();
    }

    private void mostrarLogin(String usuario) {
        monitor = null;
        FormularioLogin form = new FormularioLogin(api, usuario, this::mostrarMonitor, linea -> { });
        StackPane logo = new StackPane(Iconos.crear(Iconos.CAMPANA, 30));
        logo.getStyleClass().add("logo-grande");
        Label marca = new Label("AutoGestión");
        marca.getStyleClass().add("marca-nombre");
        Label lema = new Label("Monitor de notificaciones de venta");
        lema.getStyleClass().add("texto-secundario");
        Label titulo = new Label("Iniciar sesión");
        titulo.getStyleClass().add("titulo-login");
        Label pista = new Label("Use su cuenta (por ejemplo, usuario_consulta). Cualquier usuario válido puede ver las notificaciones.");
        pista.setWrapText(true);
        pista.getStyleClass().add("texto-secundario");
        Label pie = new Label("Conexión a través de NGINX (" + cfg.urlBase() + ") · la sesión se guarda solo en memoria.");
        pie.setWrapText(true);
        pie.getStyleClass().add("login-pie");
        VBox tarjeta = new VBox(14, titulo, pista, form, pie);
        tarjeta.getStyleClass().addAll("tarjeta", "login-tarjeta");
        tarjeta.setMaxWidth(440);
        VBox columna = new VBox(18, new VBox(6, logo, marca, lema), tarjeta);
        columna.setAlignment(Pos.CENTER);
        ((VBox) columna.getChildren().get(0)).setAlignment(Pos.CENTER);
        columna.setMaxWidth(440);
        StackPane centro = new StackPane(columna);
        centro.getStyleClass().add("login");
        ScrollPane sp = new ScrollPane(centro);
        sp.setFitToWidth(true);
        sp.setFitToHeight(true);
        sp.getStyleClass().addAll("sin-borde", "login-scroll");
        cambiar(sp);
        form.enfocar();
    }

    private void mostrarMonitor(Identidad identidad) {
        monitor = new MonitorVista(ventana, api, cfg, identidad, () -> mostrarLogin(identidad.usuario()));
        cambiar(monitor);
        monitor.instalar(escena);
    }

    private void cambiar(Parent raiz) {
        escena.getAccelerators().clear();
        escena.setRoot(raiz);
    }

    public static void main(String[] args) { launch(args); }
}
