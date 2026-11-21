package ec.edu.uta.ape04.monitor.ui;

import ec.edu.uta.ape04.monitor.api.ClienteApi;
import ec.edu.uta.ape04.monitor.api.ErrorApi;
import ec.edu.uta.ape04.monitor.config.Configuracion;
import ec.edu.uta.ape04.monitor.logica.AlmacenNotificaciones;
import ec.edu.uta.ape04.monitor.logica.Retroceso;
import ec.edu.uta.ape04.monitor.modelo.Identidad;
import ec.edu.uta.ape04.monitor.modelo.Notificacion;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Pantalla principal del monitor de notificaciones. */
public class MonitorVista extends BorderPane implements Sondeo.Oyente {
    public enum Estado { CONECTANDO, CONECTADO, RECONECTANDO, SIN_CONEXION, SESION_VENCIDA, PAUSADO }

    private static final PseudoClass NUEVA = PseudoClass.getPseudoClass("nueva");
    private static final double ANCHO_DETALLE_LATERAL = 1180;

    private final Stage ventana;
    private final ClienteApi api;
    private final Configuracion cfg;
    private final Runnable alCerrarSesion;
    private Identidad identidad;

    private final AlmacenNotificaciones almacen = new AlmacenNotificaciones();
    private final ObservableList<Notificacion> base = FXCollections.observableArrayList();
    private final FilteredList<Notificacion> filtradas = new FilteredList<>(base, Notificacion::esVenta);
    private final Set<Long> recientes = new HashSet<>();
    private final TableView<Notificacion> tabla = new TableView<>(filtradas);
    private final Sondeo sondeo;
    private final RegistroActividad registro = new RegistroActividad();

    // Encabezado
    private final Label chipUsuario = new Label();
    private final Label indicador = new Label();
    private Button btnAyuda, btnSalir;
    private Label lblModulo, lblAtajos;
    // Tarjetas
    private final Label valorTotal = new Label("—"), subTotal = new Label();
    private final Label valorUltima = new Label("—"), subUltima = new Label("Aún sin ventas");
    private final Label valorConexion = new Label("Conectando…"), subConexion = new Label();
    private final Button reintentarTarjeta = new Button("Reintentar ahora");
    // Avisos, filtros y contador de nuevas
    private final VBox zonaAviso = new VBox();
    private final ComboBox<String> filtro = new ComboBox<>();
    private final TextField buscar = new TextField();
    private final Button nuevas = new Button();
    private final Label contador = new Label();
    // Detalle
    private final VBox detalle = new VBox(10);
    private final BorderPane zonaTabla = new BorderPane();
    // Barra inferior
    private final Label ultimaAct = new Label("Última actualización: —");
    private final Label proximo = new Label();
    private final Button pausar = new Button();

    private Estado estado = Estado.CONECTANDO;
    private ErrorApi ultimoError;
    private int nuevasSinVer;
    private ZonedDateTime ultimaActualizacion;
    private boolean huboExito;
    private Timeline reloj;
    private Scene escena;
    private javafx.event.EventHandler<javafx.scene.input.KeyEvent> filtroEsc;
    private javafx.beans.value.ChangeListener<Number> oyenteAncho;

    public MonitorVista(Stage ventana, ClienteApi api, Configuracion cfg, Identidad identidad, Runnable alCerrarSesion) {
        this.ventana = ventana; this.api = api; this.cfg = cfg; this.identidad = identidad; this.alCerrarSesion = alCerrarSesion;
        getStyleClass().add("monitor");
        sondeo = new Sondeo(api, cfg.sondeoSegundos(), almacen::maxId, this);

        setTop(encabezado());
        setCenter(contenido());
        setBottom(barraInferior());
        actualizarUsuario();
        actualizarEstado(Estado.CONECTANDO);
        actualizarTarjetas();
        actualizarPlaceholder();

        reloj = new Timeline(new KeyFrame(Duration.seconds(1), e -> refrescarReloj()));
        reloj.setCycleCount(Timeline.INDEFINITE);
        reloj.play();
    }

    /** Se llama cuando la escena ya existe: atajos de teclado y diseño adaptable. */
    public void instalar(Scene escena) {
        escena.getAccelerators().put(new KeyCodeCombination(KeyCode.F5), this::refrescarAhora);
        escena.getAccelerators().put(new KeyCodeCombination(KeyCode.L, KeyCombination.SHORTCUT_DOWN), this::cerrarSesion);
        escena.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> { buscar.requestFocus(); buscar.selectAll(); });
        escena.getAccelerators().put(new KeyCodeCombination(KeyCode.F1), () -> AyudaDialogo.mostrar(ventana, cfg, AyudaDialogo.Pestana.AYUDA));
        this.escena = escena;
        filtroEsc = e -> {
            if (e.getCode() == KeyCode.ESCAPE && !tabla.getSelectionModel().isEmpty()) { limpiarSeleccion(); e.consume(); }
        };
        escena.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, filtroEsc);
        oyenteAncho = (o, a, n) -> { ubicarDetalle(n.doubleValue()); adaptarCabecera(n.doubleValue()); };
        escena.widthProperty().addListener(oyenteAncho);
        ubicarDetalle(escena.getWidth());
        adaptarCabecera(escena.getWidth());
        sondeo.ahora();
        tabla.requestFocus();
    }

    public void detener() {
        sondeo.detener();
        if (reloj != null) reloj.stop();
        if (escena != null) {
            escena.removeEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, filtroEsc);
            escena.widthProperty().removeListener(oyenteAncho);
            escena.getAccelerators().clear();
        }
    }

    // ------------------------------------------------------------------ construcción

    private Node encabezado() {
        StackPane logo = new StackPane(Iconos.crear(Iconos.CAMPANA, 20));
        logo.getStyleClass().add("logo");
        Label marca = new Label("AutoGestión");
        marca.getStyleClass().add("marca-texto");
        Label modulo = new Label("Notificaciones");
        modulo.getStyleClass().add("marca-modulo");
        lblModulo = modulo;
        HBox izq = new HBox(10, logo, marca, modulo);
        izq.setAlignment(Pos.CENTER_LEFT);

        indicador.getStyleClass().add("indicador");
        indicador.setFocusTraversable(false);
        chipUsuario.setGraphic(Iconos.crear(Iconos.USUARIO, 15));
        chipUsuario.getStyleClass().add("chip-cabecera");

        Button ayuda = new Button("Ayuda", Iconos.crear(Iconos.AYUDA, 16));
        ayuda.getStyleClass().add("btn-cabecera");
        ayuda.setTooltip(new Tooltip("Ayuda y Acerca de (F1)"));
        ayuda.setOnAction(e -> AyudaDialogo.mostrar(ventana, cfg, AyudaDialogo.Pestana.AYUDA));
        ayuda.setAccessibleText("Ayuda y Acerca de");
        btnAyuda = ayuda;

        Button salir = new Button("Cerrar sesión", Iconos.crear(Iconos.SALIR, 16));
        salir.getStyleClass().add("btn-cabecera");
        salir.setTooltip(new Tooltip("Cerrar sesión (Ctrl+L)"));
        salir.setOnAction(e -> cerrarSesion());
        salir.setAccessibleText("Cerrar sesión");
        btnSalir = salir;
        indicador.setMinWidth(Region.USE_PREF_SIZE);

        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        HBox cab = new HBox(10, izq, espacio, indicador, chipUsuario, ayuda, salir);
        cab.setAlignment(Pos.CENTER_LEFT);
        cab.getStyleClass().add("cabecera");
        return cab;
    }

    /** En ventanas angostas los botones del encabezado muestran solo el ícono (con tooltip y texto accesible). */
    private void adaptarCabecera(double ancho) {
        boolean angosta = ancho < 1100;
        ContentDisplay modo = angosta ? ContentDisplay.GRAPHIC_ONLY : ContentDisplay.LEFT;
        btnAyuda.setContentDisplay(modo);
        btnSalir.setContentDisplay(modo);
        lblModulo.setVisible(!angosta);
        lblModulo.setManaged(!angosta);
        boolean sinAtajos = ancho < 1280;
        lblAtajos.setVisible(!sinAtajos);
        lblAtajos.setManaged(!sinAtajos);
    }

    private Node contenido() {
        // Tarjetas de resumen
        HBox tarjetas = new HBox(16,
                tarjeta("Notificaciones de venta", valorTotal, subTotal, Iconos.VENTA, null),
                tarjeta("Última venta", valorUltima, subUltima, Iconos.RELOJ, null),
                tarjeta("Conexión", valorConexion, subConexion, Iconos.WIFI, reintentarTarjeta));
        tarjetas.getStyleClass().add("tarjetas");
        reintentarTarjeta.getStyleClass().addAll("btn", "btn-secundario", "btn-pequeno");
        reintentarTarjeta.setOnAction(e -> reintentarAhora());
        reintentarTarjeta.setVisible(false);
        reintentarTarjeta.setManaged(false);

        // Barra de herramientas de la tabla
        Label titulo = new Label("Notificaciones");
        titulo.getStyleClass().add("titulo-seccion");
        filtro.getItems().addAll("Solo ventas", "Todos los tipos", "Registro", "Actualización", "Eliminación");
        filtro.getSelectionModel().select(0);
        filtro.setAccessibleText("Filtrar por tipo");
        filtro.setTooltip(new Tooltip("Por defecto se muestran solo las notificaciones de venta"));
        filtro.valueProperty().addListener((o, a, n) -> aplicarFiltro());
        Label lFiltro = new Label("Tipo:");
        lFiltro.setLabelFor(filtro);
        lFiltro.getStyleClass().add("texto-secundario");

        nuevas.getStyleClass().add("pildora-nuevas");
        nuevas.setGraphic(Iconos.crear(Iconos.FLECHA_ARRIBA, 14));
        nuevas.setVisible(false);
        nuevas.setManaged(false);
        nuevas.setOnAction(e -> irAlInicio());

        Button limpiar = new Button("Limpiar selección", Iconos.crear(Iconos.CERRAR, 14));
        limpiar.getStyleClass().addAll("btn", "btn-secundario", "btn-pequeno");
        limpiar.disableProperty().bind(tabla.getSelectionModel().selectedItemProperty().isNull());
        limpiar.setTooltip(new Tooltip("Quitar la selección y cerrar el detalle (Esc)"));
        limpiar.setOnAction(e -> limpiarSeleccion());

        contador.getStyleClass().add("texto-secundario");
        Region esp = new Region();
        HBox.setHgrow(esp, Priority.ALWAYS);
        HBox fila1 = new HBox(10, titulo, nuevas, esp, contador);
        fila1.setAlignment(Pos.CENTER_LEFT);

        buscar.setId("buscar");
        buscar.setPromptText("Buscar venta, vehículo o texto (Ctrl+F)");
        buscar.setAccessibleText("Buscar por número de venta, vehículo, id o texto del mensaje");
        buscar.getStyleClass().add("campo-buscar");
        buscar.setMinWidth(140);
        buscar.setMaxWidth(360);
        HBox.setHgrow(buscar, Priority.ALWAYS);
        buscar.textProperty().addListener((o, a, n) -> aplicarFiltro());
        buscar.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE && !buscar.getText().isEmpty()) { buscar.clear(); e.consume(); } });
        Node lupa = Iconos.crear(Iconos.BUSCAR, 15);
        lupa.getStyleClass().add("icono-buscar");
        StackPane cajaBuscar = new StackPane(buscar, lupa);
        StackPane.setAlignment(cajaBuscar.getChildren().get(1), Pos.CENTER_LEFT);
        StackPane.setMargin(cajaBuscar.getChildren().get(1), new Insets(0, 0, 0, 11));
        cajaBuscar.setMaxWidth(360);
        cajaBuscar.setMinWidth(140);
        HBox.setHgrow(cajaBuscar, Priority.ALWAYS);
        Region esp2 = new Region();
        HBox.setHgrow(esp2, Priority.SOMETIMES);
        for (Region r : List.of(filtro, limpiar, lFiltro)) r.setMinWidth(Region.USE_PREF_SIZE);
        HBox fila2 = new HBox(10, cajaBuscar, esp2, lFiltro, filtro, limpiar);
        fila2.setAlignment(Pos.CENTER_LEFT);
        VBox herramientas = new VBox(10, fila1, fila2);
        herramientas.getStyleClass().add("herramientas");

        configurarTabla();
        tabla.setMinHeight(130);
        VBox.setVgrow(tabla, Priority.ALWAYS);
        VBox tarjetaTabla = new VBox(12, herramientas, tabla);
        tarjetaTabla.getStyleClass().add("tarjeta");
        tarjetaTabla.setMinHeight(0);
        zonaTabla.setCenter(tarjetaTabla);
        zonaTabla.setMinHeight(0);

        configurarDetalle();

        TitledPane actividad = new TitledPane();
        actividad.textProperty().bind(javafx.beans.binding.Bindings.concat("Registro de actividad (", javafx.beans.binding.Bindings.size(registro.items()), ")"));
        actividad.setGraphic(Iconos.crear(Iconos.LISTA, 15));
        actividad.setContent(registro.vista());
        actividad.setExpanded(false);
        actividad.getStyleClass().add("actividad");
        actividad.setMinHeight(Region.USE_PREF_SIZE);

        zonaAviso.getStyleClass().add("zona-aviso");
        VBox.setVgrow(zonaTabla, Priority.ALWAYS);
        tarjetas.setMinHeight(Region.USE_PREF_SIZE);
        VBox centro = new VBox(16, tarjetas, zonaAviso, zonaTabla, actividad);
        centro.getStyleClass().add("contenido");
        return centro;
    }

    private VBox tarjeta(String etiqueta, Label valor, Label sub, String icono, Node accion) {
        Label e = new Label(etiqueta.toUpperCase(), Iconos.crear(icono, 15));
        e.getStyleClass().add("kpi-etiqueta");
        valor.getStyleClass().add("kpi-valor");
        valor.setMinWidth(0);
        sub.getStyleClass().add("kpi-sub");
        sub.setWrapText(true);
        sub.setMinHeight(Region.USE_PREF_SIZE);
        VBox t = new VBox(4, e, valor, sub);
        if (accion != null) t.getChildren().add(accion);
        t.getStyleClass().addAll("tarjeta", "kpi");
        t.setMinWidth(0);
        HBox.setHgrow(t, Priority.ALWAYS);
        t.setMaxWidth(Double.MAX_VALUE);
        t.setPrefWidth(300);
        return t;
    }

    @SuppressWarnings("deprecation")
    private void configurarTabla() {
        tabla.setId("tabla-notificaciones");
        tabla.setAccessibleText("Tabla de notificaciones. Flechas para recorrer, Esc para quitar la selección.");
        TableColumn<Notificacion, Long> cId = new TableColumn<>("ID");
        cId.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().id()));
        cId.setPrefWidth(70); cId.setMinWidth(60); cId.setMaxWidth(90);
        cId.getStyleClass().add("a-derecha");

        TableColumn<Notificacion, String> cFecha = new TableColumn<>("Fecha y hora local");
        cFecha.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(Formato.fecha(d.getValue().fechaLocal())));
        cFecha.setPrefWidth(180); cFecha.setMinWidth(178); cFecha.setMaxWidth(200);

        TableColumn<Notificacion, String> cTipo = new TableColumn<>("Tipo");
        cTipo.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().tipo()));
        cTipo.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String t, boolean vacio) {
                super.updateItem(t, vacio);
                setText(null);
                setGraphic(vacio ? null : Insignias.tipo(t));
            }
        });
        cTipo.setPrefWidth(150); cTipo.setMinWidth(140); cTipo.setMaxWidth(170);

        TableColumn<Notificacion, String> cVenta = new TableColumn<>("Venta");
        cVenta.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(Formato.id(d.getValue().ventaId())));
        cVenta.setPrefWidth(80); cVenta.setMinWidth(70); cVenta.setMaxWidth(100);

        TableColumn<Notificacion, String> cVeh = new TableColumn<>("Vehículo");
        cVeh.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(Formato.id(d.getValue().vehiculoId())));
        cVeh.setPrefWidth(90); cVeh.setMinWidth(80); cVeh.setMaxWidth(110);

        TableColumn<Notificacion, String> cMsj = new TableColumn<>("Mensaje");
        cMsj.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().mensaje()));
        cMsj.setPrefWidth(420); cMsj.setMinWidth(150);

        tabla.getColumns().setAll(List.of(cId, cFecha, cTipo, cVenta, cVeh, cMsj));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        tabla.setRowFactory(tv -> new TableRow<>() {
            @Override protected void updateItem(Notificacion n, boolean vacio) {
                super.updateItem(n, vacio);
                pseudoClassStateChanged(NUEVA, !vacio && n != null && recientes.contains(n.id()));
            }
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, a, n) -> mostrarDetalle(n));
    }

    private void configurarDetalle() {
        detalle.getStyleClass().addAll("tarjeta", "panel-detalle");
        detalle.setPrefWidth(340);
        detalle.setMinWidth(300);
    }

    private Node barraInferior() {
        ultimaAct.setGraphic(Iconos.crear(Iconos.RELOJ, 14));
        proximo.getStyleClass().add("texto-secundario");
        Label intervalo = new Label("Sondeo cada " + cfg.sondeoSegundos() + " s · F5 actualizar · Ctrl+F buscar · F1 ayuda · Ctrl+L salir");
        intervalo.getStyleClass().add("texto-secundario");
        lblAtajos = intervalo;
        pausar.getStyleClass().addAll("btn", "btn-secundario", "btn-pequeno");
        pausar.setOnAction(e -> alternarPausa());
        actualizarBotonPausa();
        Button ahora = new Button("Actualizar ahora", Iconos.crear(Iconos.REFRESCAR, 14));
        ahora.getStyleClass().addAll("btn", "btn-secundario", "btn-pequeno");
        ahora.setTooltip(new Tooltip("Consultar ahora (F5)"));
        ahora.setOnAction(e -> refrescarAhora());
        Region esp = new Region();
        HBox.setHgrow(esp, Priority.ALWAYS);
        for (Region r : List.of(ultimaAct, proximo, ahora, pausar)) r.setMinWidth(Region.USE_PREF_SIZE);
        HBox b = new HBox(14, ultimaAct, proximo, esp, intervalo, ahora, pausar);
        b.setAlignment(Pos.CENTER_LEFT);
        b.getStyleClass().add("barra-inferior");
        return b;
    }

    // ------------------------------------------------------------------ sondeo (Sondeo.Oyente)

    @Override public void alIniciar(String ruta) {
        if (estado == Estado.CONECTANDO || estado == Estado.CONECTADO) proximo.setText("Consultando…");
    }

    @Override public void alRecibir(ClienteApi.Respuesta<List<Notificacion>> r, boolean primeraCarga) {
        huboExito = true;
        ultimoError = null;
        ultimaActualizacion = ZonedDateTime.now();
        List<Notificacion> nuevasLote = almacen.incorporar(r.datos());
        registro.agregar("GET " + r.ruta() + " → " + r.status() + " · " + nuevasLote.size()
                + (nuevasLote.size() == 1 ? " nueva" : " nuevas") + " · " + r.milisegundos() + " ms");
        if (!nuevasLote.isEmpty()) insertar(nuevasLote, primeraCarga);
        actualizarEstado(sondeo.pausado() ? Estado.PAUSADO : Estado.CONECTADO);
        actualizarTarjetas();
        actualizarPlaceholder();
    }

    @Override public void alFallar(ErrorApi e, String ruta, int intento, int proximoEnS) {
        ultimoError = e;
        registro.agregar("GET " + ruta + " → " + e.resumenTecnico() + " · intento " + intento + " · reintento en " + proximoEnS + " s");
        if (!e.recuperable() && e.tipo() != ErrorApi.Tipo.DESCONOCIDO) {
            actualizarEstado(Estado.SIN_CONEXION); // 403/404: error que no se arregla solo
        } else {
            actualizarEstado(intento >= Retroceso.INTENTOS_ANTES_DE_SIN_CONEXION ? Estado.SIN_CONEXION : Estado.RECONECTANDO);
        }
        actualizarPlaceholder();
    }

    @Override public void alSesionVencida(ErrorApi e, String ruta) {
        ultimoError = e;
        registro.agregar("GET " + ruta + " → " + e.resumenTecnico() + " · sondeo en pausa");
        api.cerrarSesion();
        actualizarEstado(Estado.SESION_VENCIDA);
        actualizarPlaceholder();
        pedirNuevoLogin();
    }

    // ------------------------------------------------------------------ datos y tabla

    private void insertar(List<Notificacion> lote, boolean primeraCarga) {
        if (primeraCarga) {
            base.setAll(lote); // la primera carga no se resalta
            return;
        }
        Notificacion seleccionada = tabla.getSelectionModel().getSelectedItem();
        int primeraVisible = primeraFilaVisible();
        int visiblesNuevas = (int) lote.stream().filter(filtradas.getPredicate()).count();

        base.addAll(0, lote);
        lote.forEach(n -> recientes.add(n.id()));

        if (seleccionada != null) tabla.getSelectionModel().select(seleccionada); // no pierde su selección
        if (primeraVisible > 0 && visiblesNuevas > 0) tabla.scrollTo(primeraVisible + visiblesNuevas); // ni su posición
        if (visiblesNuevas > 0) {
            nuevasSinVer += visiblesNuevas;
            nuevas.setText(nuevasSinVer + (nuevasSinVer == 1 ? " nueva" : " nuevas"));
            nuevas.setAccessibleText(nuevas.getText() + ". Ir al inicio de la tabla");
            nuevas.setVisible(true);
            nuevas.setManaged(true);
        }
        tabla.refresh();
        PauseTransition fin = new PauseTransition(Duration.seconds(4));
        fin.setOnFinished(e -> { lote.forEach(n -> recientes.remove(n.id())); tabla.refresh(); });
        fin.play();
        PauseTransition ocultar = new PauseTransition(Duration.seconds(12));
        ocultar.setOnFinished(e -> { if (primeraFilaVisible() <= 0) ocultarNuevas(); });
        ocultar.play();
    }

    private int primeraFilaVisible() {
        VirtualFlow<?> flujo = (VirtualFlow<?>) tabla.lookup(".virtual-flow");
        if (flujo == null || flujo.getFirstVisibleCell() == null) return 0;
        return flujo.getFirstVisibleCell().getIndex();
    }

    private void irAlInicio() {
        tabla.scrollTo(0);
        ocultarNuevas();
        tabla.requestFocus();
    }

    private void ocultarNuevas() {
        nuevasSinVer = 0;
        nuevas.setVisible(false);
        nuevas.setManaged(false);
    }

    private void aplicarFiltro() {
        String f = filtro.getValue();
        Notificacion sel = tabla.getSelectionModel().getSelectedItem();
        java.util.function.Predicate<Notificacion> porTipo = switch (f) {
            case "Todos los tipos" -> n -> true;
            case "Registro" -> n -> "REGISTRO".equalsIgnoreCase(n.tipo());
            case "Actualización" -> n -> "ACTUALIZACION".equalsIgnoreCase(n.tipo());
            case "Eliminación" -> n -> "ELIMINACION".equalsIgnoreCase(n.tipo());
            default -> Notificacion::esVenta;
        };
        filtradas.setPredicate(porTipo.and(Busqueda.predicado(buscar.getText())));
        if (sel != null && filtradas.contains(sel)) tabla.getSelectionModel().select(sel);
        actualizarTarjetas();
        actualizarPlaceholder();
    }

    private void limpiarSeleccion() {
        tabla.getSelectionModel().clearSelection();
        tabla.requestFocus();
    }

    // ------------------------------------------------------------------ detalle

    private void mostrarDetalle(Notificacion n) {
        if (n == null) { zonaTabla.setRight(null); zonaTabla.setBottom(null); return; }
        Label t = new Label("Notificación #" + n.id());
        t.getStyleClass().add("titulo-detalle");
        Button cerrar = new Button(null, Iconos.crear(Iconos.CERRAR, 16));
        cerrar.getStyleClass().add("btn-icono");
        cerrar.setAccessibleText("Cerrar detalle (Esc)");
        cerrar.setTooltip(new Tooltip("Cerrar detalle (Esc)"));
        cerrar.setOnAction(e -> limpiarSeleccion());
        Region esp = new Region();
        HBox.setHgrow(esp, Priority.ALWAYS);
        HBox cab = new HBox(8, t, esp, cerrar);
        cab.setAlignment(Pos.CENTER_LEFT);

        GridPane ficha = new GridPane();
        ficha.getStyleClass().add("ficha");
        ColumnConstraints c1 = new ColumnConstraints(110);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setHgrow(Priority.ALWAYS);
        c2.setMinWidth(0);
        ficha.getColumnConstraints().setAll(c1, c2);
        int f = 0;
        fila(ficha, f++, "Tipo", Insignias.tipo(n.tipo()));
        fila(ficha, f++, "Venta", texto(Formato.id(n.ventaId())));
        fila(ficha, f++, "Vehículo", texto(Formato.id(n.vehiculoId())));
        fila(ficha, f++, "Evento", mono(n.eventoId() == null ? "— (no aplica: enviada por HTTP)" : n.eventoId()));
        fila(ficha, f++, "Fecha local", texto(Formato.fecha(n.fechaLocal())));
        fila(ficha, f++, "Fecha UTC", mono(n.fechaUtc() == null ? "—" : n.fechaUtc() + " (UTC)"));
        Label msj = texto(n.mensaje() == null ? "—" : n.mensaje());
        msj.setWrapText(true);
        fila(ficha, f, "Mensaje", msj);

        Label origen = new Label(n.esVenta() ? "Llegó por RabbitMQ (evento de venta)." : "Enviada por la API Java por HTTP.");
        origen.getStyleClass().add("texto-secundario");
        origen.setWrapText(true);
        detalle.getChildren().setAll(cab, ficha, origen);
        ubicarDetalle(getScene() == null ? 1300 : getScene().getWidth());
    }

    private static void fila(GridPane g, int f, String etiqueta, Node valor) {
        Label e = new Label(etiqueta);
        e.getStyleClass().add("ficha-etiqueta");
        g.add(e, 0, f);
        g.add(valor, 1, f);
        GridPane.setMargin(e, new Insets(6, 0, 6, 0));
        GridPane.setMargin(valor, new Insets(6, 0, 6, 0));
    }

    private static Label texto(String s) {
        Label l = new Label(s);
        l.getStyleClass().add("ficha-valor");
        l.setMinWidth(0);
        return l;
    }

    private static Label mono(String s) {
        Label l = new Label(s);
        l.setWrapText(true);
        l.setMinWidth(0);
        l.getStyleClass().add("valor-mono");
        return l;
    }

    private static TextField seleccionable(String s) {
        TextField t = new TextField(s);
        t.setEditable(false);
        t.getStyleClass().add("valor-seleccionable");
        t.setAccessibleText(s);
        return t;
    }

    /** Diseño adaptable: detalle al lado en ventanas anchas y debajo de la tabla en las angostas. */
    private void ubicarDetalle(double ancho) {
        if (tabla.getSelectionModel().getSelectedItem() == null) { zonaTabla.setRight(null); zonaTabla.setBottom(null); return; }
        if (ancho >= ANCHO_DETALLE_LATERAL) {
            zonaTabla.setBottom(null);
            detalle.setPrefWidth(340);
            detalle.setMaxHeight(Double.MAX_VALUE);
            BorderPane.setMargin(detalle, new Insets(0, 0, 0, 16));
            zonaTabla.setRight(detalle);
        } else {
            zonaTabla.setRight(null);
            detalle.setPrefWidth(Region.USE_COMPUTED_SIZE);
            BorderPane.setMargin(detalle, new Insets(16, 0, 0, 0));
            zonaTabla.setBottom(detalle);
        }
    }

    // ------------------------------------------------------------------ estados

    private void actualizarEstado(Estado nuevo) {
        estado = nuevo;
        indicador.getStyleClass().removeAll("conectado", "reconectando", "sin-conexion", "pausado", "conectando");
        valorConexion.getStyleClass().removeAll("txt-exito", "txt-adv", "txt-error", "txt-neutro");
        reintentarTarjeta.setVisible(false);
        reintentarTarjeta.setManaged(false);
        zonaAviso.getChildren().clear();
        String hora = ultimaActualizacion == null ? "—" : Formato.hora(ultimaActualizacion);
        switch (nuevo) {
            case CONECTANDO -> {
                indicador.setText("Conectando…"); indicador.setGraphic(Iconos.crear(Iconos.WIFI, 14)); indicador.getStyleClass().add("conectando");
                valorConexion.setText("Conectando…"); valorConexion.getStyleClass().add("txt-neutro");
                subConexion.setText("Primera carga de las últimas 50 notificaciones.");
            }
            case CONECTADO -> {
                indicador.setText("● Conectado"); indicador.setGraphic(null); indicador.getStyleClass().add("conectado");
                valorConexion.setText("Conectado"); valorConexion.getStyleClass().add("txt-exito");
                subConexion.setText("Última respuesta a las " + hora + " · cada " + cfg.sondeoSegundos() + " s");
            }
            case RECONECTANDO -> {
                int s = Retroceso.segundos(sondeo.intentos(), cfg.sondeoSegundos());
                indicador.setText("● Reconectando · intento " + sondeo.intentos()); indicador.setGraphic(null); indicador.getStyleClass().add("reconectando");
                valorConexion.setText("Reconectando"); valorConexion.getStyleClass().add("txt-adv");
                subConexion.setText("Intento " + sondeo.intentos() + " · próximo en " + s + " s · " + (ultimoError == null ? "" : ultimoError.resumenTecnico()));
                reintentarTarjeta.setVisible(true); reintentarTarjeta.setManaged(true);
                if (!base.isEmpty()) zonaAviso.getChildren().add(Avisos.crear("Reconectando con el servidor",
                        "Se conservan las " + base.size() + " notificaciones cargadas. " + (ultimoError == null ? "" : ultimoError.getMessage()), "advertencia"));
            }
            case SIN_CONEXION -> {
                indicador.setText("● Sin conexión"); indicador.setGraphic(null); indicador.getStyleClass().add("sin-conexion");
                valorConexion.setText("Sin conexión"); valorConexion.getStyleClass().add("txt-error");
                subConexion.setText("Reintento automático cada " + Retroceso.MAXIMO_S + " s · " + (ultimoError == null ? "" : ultimoError.resumenTecnico()));
                reintentarTarjeta.setVisible(true); reintentarTarjeta.setManaged(true);
                Button r = new Button("Reintentar ahora", Iconos.crear(Iconos.REFRESCAR, 14));
                r.getStyleClass().addAll("btn", "btn-secundario", "btn-pequeno");
                r.setOnAction(e -> reintentarAhora());
                zonaAviso.getChildren().add(Avisos.crear(ultimoError == null ? "Sin conexión" : ultimoError.titulo(),
                        (ultimoError == null ? "" : ultimoError.getMessage())
                                + (base.isEmpty() ? "" : " Las notificaciones cargadas se conservan.")
                                + (ultimoError == null ? "" : "  [" + ultimoError.resumenTecnico() + "]"), "error", r));
            }
            case SESION_VENCIDA -> {
                indicador.setText("● Sesión vencida"); indicador.setGraphic(null); indicador.getStyleClass().add("sin-conexion");
                valorConexion.setText("Sesión vencida"); valorConexion.getStyleClass().add("txt-error");
                subConexion.setText("El sondeo está en pausa. Inicie sesión para reanudar sin perder lo cargado.");
                Button r = new Button("Iniciar sesión", Iconos.crear(Iconos.USUARIO, 14));
                r.getStyleClass().addAll("btn", "btn-primario", "btn-pequeno");
                r.setOnAction(e -> pedirNuevoLogin());
                zonaAviso.getChildren().add(Avisos.crear("Su sesión venció",
                        "El servidor respondió 401. El sondeo quedó en pausa y la tabla se conserva; inicie sesión de nuevo para continuar.", "advertencia", r));
            }
            case PAUSADO -> {
                indicador.setText("❚❚ En pausa"); indicador.setGraphic(null); indicador.getStyleClass().add("pausado");
                valorConexion.setText("En pausa"); valorConexion.getStyleClass().add("txt-neutro");
                subConexion.setText("Sondeo detenido. Pulse Reanudar o F5.");
            }
        }
        indicador.setAccessibleText("Estado de conexión: " + indicador.getText().replace("●", "").replace("❚❚", "").trim());
        zonaAviso.setManaged(!zonaAviso.getChildren().isEmpty());
        actualizarBotonPausa();
        refrescarReloj();
    }

    private void actualizarTarjetas() {
        long ventas = base.stream().filter(Notificacion::esVenta).count();
        valorTotal.setText(String.valueOf(ventas));
        subTotal.setText(base.size() + " notificaciones cargadas en total · última id " + (almacen.maxId() == 0 ? "—" : "#" + almacen.maxId()));
        base.stream().filter(Notificacion::esVenta).findFirst().ifPresentOrElse(n -> {
            valorUltima.setText("Venta " + Formato.id(n.ventaId()));
            subUltima.setText("A las " + Formato.hora(n.fechaLocal()) + " · vehículo " + Formato.id(n.vehiculoId()));
        }, () -> {
            valorUltima.setText("—");
            subUltima.setText("Aún no hay notificaciones de venta.");
        });
        long visibles = filtradas.size();
        contador.setText(buscar.getText().isBlank()
                ? visibles + (visibles == 1 ? " fila" : " filas")
                : visibles + (visibles == 1 ? " coincidencia" : " coincidencias") + " para «" + buscar.getText().trim() + "»");
    }

    /** Lista vacía (200 con []) y error nunca se confunden. */
    private void actualizarPlaceholder() {
        Node contenido;
        if (!filtradas.isEmpty()) return;
        if (!huboExito && ultimoError == null) {
            ProgressIndicator p = new ProgressIndicator();
            p.setPrefSize(34, 34);
            contenido = estadoPanel(p, "Cargando notificaciones…", "Consultando GET /api/notificaciones a través de NGINX.", null);
        } else if (!huboExito) {
            Button r = new Button("Reintentar ahora", Iconos.crear(Iconos.REFRESCAR, 14));
            r.getStyleClass().addAll("btn", "btn-secundario");
            r.setOnAction(e -> reintentarAhora());
            contenido = estadoPanel(Iconos.crear(Iconos.WIFI_OFF, 40), "No se pudieron cargar las notificaciones",
                    ultimoError.getMessage() + " Esto es un error de conexión, no una lista vacía.", estado == Estado.SESION_VENCIDA ? null : r);
        } else if (!buscar.getText().isBlank() && !base.isEmpty()) {
            Button limpiarB = new Button("Limpiar búsqueda", Iconos.crear(Iconos.CERRAR, 14));
            limpiarB.getStyleClass().addAll("btn", "btn-secundario");
            limpiarB.setOnAction(e -> { buscar.clear(); tabla.requestFocus(); });
            contenido = estadoPanel(Iconos.crear(Iconos.BUSCAR, 40), "Ninguna notificación coincide con «" + buscar.getText().trim() + "»",
                    "Pruebe con el número de venta (por ejemplo 42), el de vehículo o una palabra del mensaje. El filtro de tipo actual es «" + filtro.getValue() + "».", limpiarB);
        } else if (base.isEmpty()) {
            contenido = estadoPanel(Iconos.crear(Iconos.BANDEJA, 40), "Aún no hay notificaciones de venta",
                    "El servicio respondió bien, sin datos todavía. Al registrar una venta desde la app móvil aparecerá aquí sola.", null);
        } else {
            long otras = base.size();
            Button todas = new Button("Ver todos los tipos");
            todas.getStyleClass().addAll("btn", "btn-secundario");
            todas.setOnAction(e -> filtro.getSelectionModel().select("Todos los tipos"));
            contenido = estadoPanel(Iconos.crear(Iconos.BANDEJA, 40),
                    "Solo ventas".equals(filtro.getValue()) ? "Aún no hay notificaciones de venta" : "No hay notificaciones de este tipo",
                    "Hay " + otras + " notificaciones de otros tipos cargadas. Cambie el filtro para verlas.", todas);
        }
        tabla.setPlaceholder(contenido);
    }

    private static VBox estadoPanel(Node icono, String titulo, String texto, Node accion) {
        Label t = new Label(titulo);
        t.getStyleClass().add("estado-titulo");
        Label x = new Label(texto);
        x.setWrapText(true);
        x.setMaxWidth(460);
        x.setMinHeight(Region.USE_PREF_SIZE);
        x.getStyleClass().add("estado-texto");
        VBox v = new VBox(10, icono, t, x);
        if (accion != null) v.getChildren().add(accion);
        v.setAlignment(Pos.CENTER);
        v.getStyleClass().add("estado-panel");
        return v;
    }

    private void refrescarReloj() {
        ultimaAct.setText("Última actualización: " + (ultimaActualizacion == null ? "—" : Formato.hora(ultimaActualizacion)));
        if (sondeo.pausado()) proximo.setText(estado == Estado.SESION_VENCIDA ? "Sondeo detenido: sesión vencida" : "Sondeo en pausa");
        else if (sondeo.ocupado()) proximo.setText("Consultando…");
        else if (sondeo.proximo() != null) {
            long s = Math.max(0, java.time.Duration.between(java.time.Instant.now(), sondeo.proximo()).toMillis() + 999) / 1000;
            proximo.setText("Próximo sondeo en " + s + " s");
        }
        if (estado == Estado.CONECTADO && ultimaActualizacion != null) {
            subConexion.setText("Última respuesta a las " + Formato.hora(ultimaActualizacion) + " · cada " + cfg.sondeoSegundos() + " s");
        }
    }

    // ------------------------------------------------------------------ acciones

    private void refrescarAhora() {
        if (estado == Estado.SESION_VENCIDA) { pedirNuevoLogin(); return; }
        registro.agregar("Actualización manual (F5)");
        sondeo.ahora();
    }

    private void reintentarAhora() {
        registro.agregar("Reintento manual");
        if (sondeo.pausado() && estado != Estado.SESION_VENCIDA) { sondeo.reanudar(); return; }
        sondeo.ahora();
    }

    private void alternarPausa() {
        if (estado == Estado.SESION_VENCIDA) { pedirNuevoLogin(); return; }
        if (sondeo.pausado()) {
            registro.agregar("Sondeo reanudado");
            sondeo.reanudar();
            actualizarEstado(huboExito ? Estado.CONECTADO : Estado.CONECTANDO);
        } else {
            registro.agregar("Sondeo en pausa");
            sondeo.pausar();
            actualizarEstado(Estado.PAUSADO);
        }
    }

    private void actualizarBotonPausa() {
        boolean p = sondeo.pausado();
        pausar.setText(p ? "Reanudar" : "Pausar");
        pausar.setGraphic(Iconos.crear(p ? Iconos.PLAY : Iconos.PAUSA, 14));
        pausar.setAccessibleText(p ? "Reanudar el sondeo automático" : "Pausar el sondeo automático");
    }

    private void pedirNuevoLogin() {
        ReautenticacionDialogo.mostrar(ventana, api, identidad == null ? null : identidad.usuario(), registro::agregar, nueva -> {
            identidad = nueva;
            actualizarUsuario();
            registro.agregar("Sesión renovada; se reanuda desde la id #" + almacen.maxId());
            sondeo.reanudar();
            actualizarEstado(Estado.CONECTADO);
        });
    }

    private void cerrarSesion() {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Se detendrá el sondeo y se borrarán de la memoria el token y las notificaciones cargadas.", ButtonType.CANCEL, ButtonType.OK);
        a.initOwner(ventana);
        a.setTitle("Cerrar sesión");
        a.setHeaderText("¿Cerrar la sesión?");
        ((Button) a.getDialogPane().lookupButton(ButtonType.OK)).setText("Cerrar sesión");
        ((Button) a.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Cancelar");
        a.getDialogPane().getStylesheets().addAll(getScene().getStylesheets());
        a.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> {
            detener();
            api.cerrarSesion();
            alCerrarSesion.run();
        });
    }

    private void actualizarUsuario() {
        chipUsuario.setText(identidad == null ? "—" : identidad.usuario() + " · " + identidad.rol());
        chipUsuario.setAccessibleText("Usuario " + chipUsuario.getText());
    }
}
