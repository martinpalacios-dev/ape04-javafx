package ec.edu.uta.ape04.monitor.ui;

import ec.edu.uta.ape04.monitor.config.Configuracion;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

/** Ayuda (F1) y Acerca de: qué muestra la pantalla y qué significa cada estado de conexión. */
public final class AyudaDialogo {
    public enum Pestana { AYUDA, ACERCA }
    private AyudaDialogo() { }

    public static void mostrar(Stage duena, Configuracion cfg, Pestana pestana) {
        Stage d = new Stage();
        d.initOwner(duena);
        d.initModality(Modality.WINDOW_MODAL);
        d.setTitle("Ayuda · Monitor de notificaciones");

        VBox ayuda = new VBox(12,
                parrafo("Qué muestra esta pantalla", "Las notificaciones que genera la arquitectura: las de VENTA llegan por RabbitMQ cuando se registra una venta desde la app móvil; las de REGISTRO, ACTUALIZACION y ELIMINACION las envía la API Java por HTTP. Por defecto se ven solo las de venta; use el filtro «Tipo» para ver todas."),
                parrafo("Actualización automática", "Cada " + cfg.sondeoSegundos() + " s se consultan solo las notificaciones nuevas (GET /api/notificaciones?desdeId=…). Las nuevas entran arriba resaltadas y el contador «N nuevas» lleva al inicio. Su selección y su posición en la tabla se conservan."),
                estado("● Conectado (verde)", "La última consulta respondió bien. Se muestra la hora de la respuesta."),
                estado("● Reconectando (ámbar)", "Falló la red, hubo un 502/503 o se agotó el tiempo. Se reintenta con espera creciente: 4, 8, 16 y 30 s."),
                estado("● Sin conexión (rojo)", "Varios intentos seguidos fallaron. Revise NGINX y los servicios; use «Reintentar ahora». Lo ya cargado se conserva."),
                estado("● Sesión vencida", "El servidor respondió 401. El sondeo se pausa, la tabla se conserva y se pide iniciar sesión otra vez."),
                estado("Lista vacía", "«Aún no hay notificaciones de venta» significa que el servicio respondió bien pero sin datos: no es un error."),
                parrafo("Buscar", "Escriba un número para encontrar esa venta, ese vehículo o esa notificación (por ejemplo 42), o una palabra del mensaje. La búsqueda se combina con el filtro de tipo; Esc la limpia."),
                parrafo("Atajos de teclado", "F5 actualizar ahora · Ctrl+F buscar · F1 esta ayuda · Ctrl+L cerrar sesión · Esc quitar la selección y cerrar el detalle · Tab recorre los controles · Flechas recorren la tabla."));
        ayuda.setPadding(new Insets(16));

        VBox acerca = new VBox(12,
                parrafo("AutoGestión · Monitor de notificaciones", "Cliente JavaFX de la Guía Práctica 4 (arquitectura multicanal de vehículos, ventas y notificaciones). Solo lee GET /api/notificaciones a través de NGINX; no accede a RabbitMQ ni a MySQL."),
                parrafo("Configuración en uso", "URL base: " + cfg.urlBase() + "\nIntervalo de sondeo: " + cfg.sondeoSegundos() + " s\nOrigen: " + cfg.origen() + "\nEl token se guarda solo en memoria y se borra al cerrar sesión."),
                parrafo("Componentes", "OpenJFX 21 (GPL + Classpath Exception) · Jackson Databind (Apache 2.0) · íconos de trazo al estilo Lucide (ISC), dibujados con SVGPath."),
                parrafo("Versión", "1.0.0 · Java " + System.getProperty("java.version") + " · JavaFX " + System.getProperty("javafx.runtime.version", "—")));
        acerca.setPadding(new Insets(16));

        TabPane tabs = new TabPane(new Tab("Ayuda", desplazable(ayuda)), new Tab("Acerca de", desplazable(acerca)));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().select(pestana == Pestana.ACERCA ? 1 : 0);
        VBox.setVgrow(tabs, Priority.ALWAYS);
        Button cerrar = new Button("Cerrar");
        cerrar.getStyleClass().addAll("btn", "btn-primario");
        cerrar.setDefaultButton(true);
        cerrar.setCancelButton(true);
        cerrar.setOnAction(e -> d.close());
        HBox pie = new HBox(cerrar);
        pie.setPadding(new Insets(0, 16, 16, 16));
        pie.setStyle("-fx-alignment: center-right;");
        VBox raiz = new VBox(tabs, pie);
        raiz.getStyleClass().add("dialogo-ayuda");
        Scene s = new Scene(raiz, 620, 560);
        s.getStylesheets().addAll(duena.getScene().getStylesheets());
        s.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE || e.getCode() == KeyCode.F1) d.close(); });
        d.setScene(s);
        d.show();
    }

    private static ScrollPane desplazable(Node n) {
        ScrollPane sp = new ScrollPane(n);
        sp.setFitToWidth(true);
        sp.getStyleClass().add("sin-borde");
        return sp;
    }

    private static VBox parrafo(String titulo, String texto) {
        Label t = new Label(titulo);
        t.getStyleClass().add("ayuda-titulo");
        Label x = new Label(texto);
        x.setWrapText(true);
        x.getStyleClass().add("ayuda-texto");
        return new VBox(4, t, x);
    }

    private static VBox estado(String titulo, String texto) {
        VBox v = parrafo(titulo, texto);
        v.getStyleClass().add("ayuda-estado");
        return v;
    }
}
