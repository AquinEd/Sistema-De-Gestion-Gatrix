package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.navigation.DestinoNotificacion;
import com.gatrix.sistemaGatrix.controller.formularios.AtencionFormController;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.ServicioService;
import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion;
import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.atencion.calculation.EntregaUrgencia;
import com.gatrix.sistemaGatrix.atencion.calculation.EntregaUrgenciaCalculator;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.animation.PauseTransition;
import javafx.concurrent.Service;
import javafx.concurrent.Task;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.Scene;
import javafx.scene.control.TableCell;
import javafx.stage.Window;
import javafx.util.Duration;
import jakarta.annotation.PreDestroy;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import static com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.formatearEstado;
import javafx.scene.control.TextField;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class AtencionController implements DestinoNotificacion {
    private Integer idContextual;

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final AccesoService accesoService;
    private final AtencionService atencionService;
    private final AlertManager alertManager;
    private final ServicioService servicioService;
    private final Clock clock;

    @FXML private TextField buscar;
    @FXML private TableView<OrdenAtencion> tabla;
    @FXML private TableColumn<OrdenAtencion,String> colCliente,colVehiculo,colServicio,colHora,colEstado;
    @FXML private TableColumn<OrdenAtencion, EntregaUrgencia> colEntrega;
    @FXML private Label mProgramadas,mClientes,mProceso,mCompletados;
    @FXML private Button btnEditar,btnFinalizar,btnEntregar;
    @FXML private ComboBox<Periodo> periodo;
    @FXML private ComboBox<EstadoOpcion> estadoFiltro;
    @FXML private ComboBox<ServicioOpcion> servicioFiltro;
    @FXML private Button btnAnterior, btnSiguiente;
    @FXML private Label vAtenciones, vClientes, vProceso, vFinalizadas, rango, pagina, tituloTabla;
    @FXML private Label detalleVacio, detalleId, detalleCliente, detalleDocumento, detalleContacto;
    @FXML private Label detalleVehiculo, detallePlaca, detalleAtributos, detalleObservaciones, detalleFechas, detalleUrgencia;
    @FXML private VBox detalleContenido, detalleServicios, tablaPanel, detallePanel;
    @FXML private FlowPane contenido, tarjetas;
    @FXML private HBox numerosPagina;
    @FXML private ScrollPane vista;
    @FXML private ScrollPane detalleScroll;

    private final ObservableList<OrdenAtencion> filasPagina = FXCollections.observableArrayList();
    @FXML private DatePicker fechaInicial, fechaFinal;
    @FXML private VBox controlesRango;
    @FXML private FlowPane filaFiltros;
    @FXML private VBox grupoBusqueda;
    @FXML private Label mensajeRango, notaIndicadores;
    private Periodo periodoAplicado = Periodo.HOY;
    private LocalDate inicioAplicado, finAplicado;
    private int paginaActual;
    private static final boolean INGRESO_ASCENDENTE_POR_DEFECTO = false;
    private boolean cargando;
    private boolean cerrado;
    private boolean finalizando;
    private boolean pintando;
    private final Map<TableColumn<OrdenAtencion, ?>, CampoOrden> camposOrden = new HashMap<>();
    private final PauseTransition esperaBusqueda = new PauseTransition(Duration.millis(350));
    private Service<Vista> consultaBusqueda;
    private long versionConsulta;
    private boolean observaBusqueda;
    private final ChangeListener<String> cambioBusqueda = (obs, anterior, texto) -> programarBusqueda(texto);
    // Impide reintentos sobre una selección antigua si el refresco posterior falla.
    private final Set<Integer> finalizacionesConfirmadas = new HashSet<>();
    private static final int TAMANO_PAGINA = 5;
    private record EstadoOpcion(EstadoOrden estado, String nombre) {
        @Override public String toString() { return nombre; }
    }
    private record ServicioOpcion(Integer id, String nombre) {
        @Override public String toString() { return nombre; }
    }
    private final ObjectProperty<LocalDateTime> ahora = new SimpleObjectProperty<>();
    private final Timeline reloj = new Timeline(new KeyFrame(Duration.minutes(1),
            event -> actualizarInstante()));
    private Window ventanaObservada;
    private final ChangeListener<Boolean> visibilidad = (obs, anterior, visible) -> actualizarReloj();
    private final ChangeListener<Window> cambioVentana = (obs, anterior, nueva) -> observarVentana(nueva);
    private final ChangeListener<Scene> cambioEscena = (obs, anterior, nueva) -> {
        if (anterior != null) anterior.windowProperty().removeListener(cambioVentana);
        if (nueva != null) nueva.windowProperty().addListener(cambioVentana);
        observarVentana(nueva == null ? null : nueva.getWindow());
    };

    @FXML public void initialize(){
        ahora.set(LocalDateTime.now(clock));
        tabla.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS
        );

        colCliente.setCellValueFactory(
                d -> new SimpleStringProperty(d.getValue().getCliente().getNombreRazon()));
        colVehiculo.setCellValueFactory(
                d -> new SimpleStringProperty(
                        d.getValue().getVehiculo().getMarca()
                                + " · "
                                + d.getValue().getVehiculo().getPlaca()
                ));
        colServicio.setCellValueFactory(
                d -> new SimpleStringProperty(
                        d.getValue().getDetalles().stream()
                                .map(detalle -> detalle.getServicio().getNombre())
                                .collect(Collectors.joining(", "))
                ));
        colHora.setCellValueFactory(
                d -> new SimpleStringProperty(
                        d.getValue().getFechaHoraIngreso() == null
                                ? ""
                                : d.getValue().getFechaHoraIngreso().format(FECHA_HORA)
                ));
        colEstado.setCellValueFactory(
                d -> new SimpleStringProperty(formatearEstado(d.getValue().getEstado())));
        for (var columna : List.of(colCliente, colVehiculo, colServicio, colHora)) {
            columna.setCellFactory(col -> new TableCell<>() {
                private final Label texto = new Label();
                {
                    texto.setWrapText(true);
                    texto.maxWidthProperty().bind(widthProperty().subtract(12));
                    texto.getStyleClass().add("at-celda-texto");
                }
                @Override protected void updateItem(String valor, boolean empty) {
                    super.updateItem(valor, empty);
                    setText(null);
                    setGraphic(null);
                    setTooltip(null);
                    if (empty || valor == null) return;
                    texto.setText(valor);
                    setGraphic(texto);
                    setTooltip(new Tooltip(valor));
                }
            });
        }
        colEstado.setCellFactory(col -> new TableCell<>() {
            private final Label etiqueta = new Label();
            @Override protected void updateItem(String estado, boolean empty) {
                super.updateItem(estado, empty);
                setText(null);
                setGraphic(null);
                if (empty || estado == null) return;
                etiqueta.setText(estado);
                String estilo = switch (estado) {
                    case "Registrada" -> "registrada";
                    case "En proceso" -> "proceso";
                    case "Finalizada" -> "finalizada";
                    case "Pagada" -> "pagada";
                    default -> "entregada";
                };
                etiqueta.getStyleClass().setAll("at-estado", "at-estado-" + estilo);
                setGraphic(etiqueta);
            }
        });
        tabla.getColumns().forEach(col -> col.setSortable(false));
        camposOrden.put(colCliente, CampoOrden.CLIENTE);
        camposOrden.put(colVehiculo, CampoOrden.VEHICULO);
        camposOrden.put(colHora, CampoOrden.INGRESO);
        camposOrden.put(colEstado, CampoOrden.ESTADO);
        camposOrden.keySet().forEach(col -> col.setSortable(true));
        // Se ordena el conjunto en PostgreSQL antes del offset; nunca se ordenan solo las cinco filas.
        tabla.setSortPolicy(t -> {
            if (!pintando) consultarDesdeUi(() -> aplicarFiltros(true));
            return true;
        });
        configurarEntrega();
        reloj.setCycleCount(Timeline.INDEFINITE);
        tabla.sceneProperty().addListener(cambioEscena);

        tabla.setItems(filasPagina);
        periodo.getItems().setAll(Periodo.values());
        periodo.setValue(Periodo.HOY);
        filaFiltros.widthProperty().addListener((o,a,b) -> distribuirFiltros(b.doubleValue()));
        fechaInicial.valueProperty().addListener((o,a,b) -> marcarRangoPendiente());
        fechaFinal.valueProperty().addListener((o,a,b) -> marcarRangoPendiente());
        estadoFiltro.getItems().add(new EstadoOpcion(null, "Todos los estados"));
        for (EstadoOrden estado : EstadoOrden.values()) estadoFiltro.getItems().add(new EstadoOpcion(estado, formatearEstado(estado)));
        estadoFiltro.getSelectionModel().selectFirst();
        observarBusqueda(true);
        esperaBusqueda.setOnFinished(e -> ejecutarBusqueda());
        periodo.valueProperty().addListener((o,a,b) -> {
            boolean personalizado = b == Periodo.PERSONALIZADO;
            controlesRango.setVisible(personalizado);
            controlesRango.setManaged(personalizado);
            mensajeRango.setText(personalizado ? "Elige ambas fechas y pulsa Aplicar rango. Se conservan los resultados del período aplicado." : "");
            if (!personalizado && b != null) {
                periodoAplicado = b;
                consultarDesdeUi(() -> aplicarFiltros(true));
            }
        });
        estadoFiltro.valueProperty().addListener((o,a,b) -> consultarDesdeUi(() -> aplicarFiltros(true)));
        servicioFiltro.valueProperty().addListener((o,a,b) -> consultarDesdeUi(() -> aplicarFiltros(true)));
        tabla.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            OrdenAtencion visible = seleccionActual();
            actualizarAcciones(visible);
            mostrarDetalle(visible);
        });
        ahora.addListener((o,a,b) -> actualizarUrgenciaDetalle());
        vista.viewportBoundsProperty().addListener((o,a,b) -> ajustarDiseno(b.getWidth()));

        actualizar();
    }

    private void aplicarFiltros(boolean reiniciarPagina) {
        if (cargando || cerrado || periodo.getValue() == null) return;
        cargarPagina(reiniciarPagina ? 0 : paginaActual, idSeleccionado());
    }

    private void observarBusqueda(boolean observar) {
        if (observaBusqueda == observar) return;
        observaBusqueda = observar;
        if (observar) buscar.textProperty().addListener(cambioBusqueda);
        else buscar.textProperty().removeListener(cambioBusqueda);
    }

    private void invalidarBusqueda() {
        versionConsulta++;
        esperaBusqueda.stop();
        if (consultaBusqueda != null) {
            consultaBusqueda.setOnSucceeded(null);
            consultaBusqueda.setOnFailed(null);
            consultaBusqueda.cancel();
            consultaBusqueda = null;
        }
    }

    private void programarBusqueda(String texto) {
        invalidarBusqueda();
        if (cerrado || cargando) return;
        idContextual = null;
        paginaActual = 0;
        if (texto == null || texto.isEmpty()) consultarDesdeUi(() -> aplicarFiltros(true));
        else esperaBusqueda.playFromStart();
    }

    private void ejecutarBusqueda() {
        if (cerrado || !observaBusqueda) return;
        var filtro = filtroActual();
        boolean ordenAscendente = INGRESO_ASCENDENTE_POR_DEFECTO;
        long version = versionConsulta;
        Service<Vista> servicio = new Service<>() {
            @Override protected Task<Vista> createTask() {
                return new Task<>() {
                    @Override protected Vista call() {
                        return atencionService.consultar(filtro, ordenAscendente, 0, TAMANO_PAGINA);
                    }
                };
            }
        };
        consultaBusqueda = servicio;
        servicio.setOnSucceeded(e -> {
            if (!busquedaVigente(servicio,version,filtro) || finalizando) return;
            consultaBusqueda = null;
            consultarDesdeUi(() -> presentarPagina(servicio.getValue(), idSeleccionado(), filtro));
        });
        servicio.setOnFailed(e -> {
            if (!busquedaVigente(servicio,version,filtro)) return;
            consultaBusqueda = null;
            mostrarErrorConsulta(servicio.getException());
        });
        servicio.start();
    }

    private boolean busquedaVigente(Service<Vista> servicio, long version, Filtro filtro) {
        return !cerrado && observaBusqueda && consultaBusqueda == servicio && version == versionConsulta
                && filtro.equals(filtroActual());
    }

    private void marcarRangoPendiente() {
        if (periodo.getValue() == Periodo.PERSONALIZADO)
            mensajeRango.setText("Fechas editadas. Pulsa Aplicar rango; se conservan los resultados del período del título.");
    }

    @FXML private void aplicarRango() {
        try {
            fechaInicial.commitValue();
            fechaFinal.commitValue();
            var candidato = new Filtro(Periodo.PERSONALIZADO, "", null, null,
                    fechaInicial.getValue(), fechaFinal.getValue());
            candidato.intervalo(LocalDate.now(clock), false);
            inicioAplicado = fechaInicial.getValue();
            finAplicado = fechaFinal.getValue();
            periodoAplicado = Periodo.PERSONALIZADO;
        } catch (java.time.format.DateTimeParseException | IllegalArgumentException e) {
            mensajeRango.setText(e instanceof java.time.format.DateTimeParseException
                    ? "Escribe fechas válidas o selecciónalas en el calendario." : ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
            alertManager.advertencia(tabla.getScene() == null ? null : tabla.getScene().getWindow(),
                    "Revisa el rango de fechas", mensajeRango.getText());
            return;
        }
        mensajeRango.setText("Rango aplicado. Los cambios de fecha requieren pulsar Aplicar rango.");
        consultarDesdeUi(() -> aplicarFiltros(true));
    }

    private void consultarDesdeUi(Runnable consulta) {
        if (cerrado || cargando) return;
        try {
            consulta.run();
        } catch (Exception e) {
            mostrarErrorConsulta(e);
        }
    }

    private void mostrarErrorConsulta(Throwable e) {
        if (Navigator.tratarAutorizacion(e)) {
            invalidarBusqueda();
            reemplazarFilas(List.of());
            tabla.getSelectionModel().clearSelection();
            actualizarAcciones(null);
            mostrarDetalle(null);
            for (var valor : List.of(mProgramadas, mClientes, mProceso, mCompletados)) valor.setText("0");
            for (var variacion : List.of(vAtenciones, vClientes, vProceso, vFinalizadas)) variacion.setText("Sin comparación");
            rango.setText("Sin acceso a las atenciones");
            pagina.setText("");
            tituloTabla.setText("Atenciones · Sin acceso");
            btnAnterior.setDisable(true);
            btnSiguiente.setDisable(true);
            numerosPagina.getChildren().clear();
            return;
        }
        ErroresSeguros.registrar("consultar-atenciones", e);
        alertManager.error(tabla.getScene() == null ? null : tabla.getScene().getWindow(),
                "No se pudo actualizar Atención", ErroresSeguros.mensaje(e,
                        "Los resultados no se actualizaron. Vuelve a intentar la consulta."));
    }

    private Filtro filtroActual() {
        EstadoOpcion estado = estadoFiltro.getValue();
        ServicioOpcion servicio = servicioFiltro.getValue();
        return new Filtro(periodoAplicado, idContextual == null ? buscar.getText() : "", estado == null ? null : estado.estado(),
                servicio == null ? null : servicio.id(), inicioAplicado, finAplicado,
                tabla.getSortOrder().stream().filter(camposOrden::containsKey)
                        .map(col -> new Orden(camposOrden.get(col), col.getSortType() == TableColumn.SortType.ASCENDING)).toList(), idContextual);
    }

    private void indicador(Label valor, Label variacion, Medida medida) {
        valor.setText(String.valueOf(medida.actual()));
        variacion.getStyleClass().removeAll("at-variacion-positiva", "at-variacion-negativa");
        variacion.setText(medida.variacion().map(p -> (p.signum() > 0 ? "+" : "") + p.toPlainString() + "%").orElse("Sin comparación"));
        medida.variacion().ifPresent(p -> variacion.getStyleClass().add(p.signum() < 0 ? "at-variacion-negativa" : "at-variacion-positiva"));
        variacion.setTooltip(new Tooltip(!filtroActual().tieneComparacion() ? "Este período no tiene comparación calendario anterior." : "Período calendario anterior: " + medida.anterior()
                + ". Mismos filtros y estados actuales; el período actual puede estar en curso."));
    }

    private Integer idSeleccionado() {
        var seleccion = tabla.getSelectionModel().getSelectedItem();
        return seleccion == null ? null : seleccion.getIdOrden();
    }

    private OrdenAtencion seleccionActual() {
        return AtencionPresentacion.seleccionVisible(filasPagina, idSeleccionado());
    }

    private void mostrarPagina(int indice, Integer seleccionado) {
        consultarDesdeUi(() -> cargarPagina(indice, seleccionado));
    }

    private void cargarPagina(int indice, Integer seleccionado) {
        invalidarBusqueda();
        var filtro = filtroActual();
        var resultado = atencionService.consultar(filtro, INGRESO_ASCENDENTE_POR_DEFECTO, indice, TAMANO_PAGINA);
        presentarPagina(resultado, seleccionado, filtro);
    }

    private void presentarPagina(Vista resultado, Integer seleccionado, Filtro filtro) {
        var p = resultado.pagina();
        var m = resultado.indicadores();
        indicador(mProgramadas, vAtenciones, m.atenciones());
        indicador(mClientes, vClientes, m.clientes());
        indicador(mProceso, vProceso, m.enProceso());
        indicador(mCompletados, vFinalizadas, m.finalizadas());
        tituloTabla.setText("Atenciones · " + periodoAplicado + (periodoAplicado == Periodo.PERSONALIZADO
                ? " · " + inicioAplicado.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " – "
                + finAplicado.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) : ""));
        notaIndicadores.setText(filtro.tieneComparacion()
                ? "Según fecha de ingreso · Variación frente al período calendario anterior, con los mismos filtros y estados actuales."
                : "Según fecha de ingreso · Totales con los mismos filtros. Sin comparación para Todas y Rango personalizado.");
        paginaActual = p.indice();
        tabla.getSelectionModel().clearSelection();
        reemplazarFilas(p.filas());
        var visible = AtencionPresentacion.seleccionVisible(p.filas(), seleccionado);
        if (visible != null) tabla.getSelectionModel().select(visible);
        actualizarAcciones(visible);
        mostrarDetalle(visible);
        rango.setText("Mostrando " + p.desde() + " a " + p.hasta() + " de " + p.total() + " atenciones");
        pagina.setText("Página " + (p.indice() + 1) + " de " + p.paginas());
        btnAnterior.setDisable(p.indice() == 0);
        btnSiguiente.setDisable(p.indice() == p.paginas() - 1);
        numerosPagina.getChildren().clear();
        int inicio = Math.max(0, Math.min(p.indice() - 2, p.paginas() - 5));
        for (int i = inicio; i < Math.min(inicio + 5, p.paginas()); i++) {
            int destino = i;
            Button boton = new Button(String.valueOf(i + 1));
            boton.getStyleClass().add(i == p.indice() ? "at-pagina-activa" : "at-pagina-boton");
            boton.setDisable(i == p.indice());
            boton.setOnAction(e -> mostrarPagina(destino, idSeleccionado()));
            numerosPagina.getChildren().add(boton);
        }
    }

    private void reemplazarFilas(List<OrdenAtencion> filas) {
        pintando = true;
        try { filasPagina.setAll(filas); }
        finally { pintando = false; }
    }

    @FXML private void anteriorPagina() { mostrarPagina(paginaActual - 1, idSeleccionado()); }
    @FXML private void siguientePagina() { mostrarPagina(paginaActual + 1, idSeleccionado()); }
    @FXML private void limpiarFiltros() {
        if (cerrado || cargando) return;
        invalidarBusqueda();
        cargando = true;
        try {
            idContextual = null;
            buscar.clear();
            periodo.setValue(Periodo.HOY);
            periodoAplicado = Periodo.HOY;
            estadoFiltro.getSelectionModel().selectFirst();
            servicioFiltro.getSelectionModel().selectFirst();
            fechaInicial.setValue(null);
            fechaFinal.setValue(null);
            inicioAplicado = null;
            finAplicado = null;
            mensajeRango.setText("");
        } finally { cargando = false; }
        consultarDesdeUi(() -> aplicarFiltros(true));
    }
    @FXML private void refrescar() { consultarDesdeUi(this::actualizar); }

    private void cargarServicios() {
        Integer previo = servicioFiltro.getValue() == null ? null : servicioFiltro.getValue().id();
        Map<Integer, ServicioOpcion> opciones = new HashMap<>();
        servicioService.listarServiciosActivos().forEach(s -> opciones.put(s.getIdServicio(), new ServicioOpcion(s.getIdServicio(), s.getNombre())));
        atencionService.serviciosEnOrdenes().forEach(s -> opciones.putIfAbsent(s.getIdServicio(),
                new ServicioOpcion(s.getIdServicio(), s.getNombre())));
        List<ServicioOpcion> nuevas = new ArrayList<>();
        nuevas.add(new ServicioOpcion(null, "Todos los servicios"));
        nuevas.addAll(opciones.values().stream().sorted(Comparator.comparing(ServicioOpcion::nombre,
                String.CASE_INSENSITIVE_ORDER).thenComparing(ServicioOpcion::id)).toList());
        restaurarServicio(nuevas, previo);
    }

    private void restaurarServicio(List<ServicioOpcion> nuevas, Integer previo) {
        // Equal records can retain value while losing the visual selection after setAll.
        // Reset both properties and select an actual member of the replacement list by ID.
        servicioFiltro.getSelectionModel().clearSelection();
        servicioFiltro.setValue(null);
        servicioFiltro.getItems().setAll(nuevas);
        int indice = 0;
        for (int i = 1; i < nuevas.size(); i++) {
            if (Objects.equals(previo, nuevas.get(i).id())) {
                indice = i;
                break;
            }
        }
        servicioFiltro.getSelectionModel().select(indice);
    }

    public void actualizar(){
        invalidarBusqueda();
        cargando = true;
        try {
            ahora.set(LocalDateTime.now(clock));
            cargarServicios();
        } finally {
            cargando = false;
        }
        aplicarFiltros(false);
        if (tabla.getScene() != null) Navigator.actualizarIndicadorAvisos();
    }

    @Override
    public boolean seleccionarAviso(Integer id) {
        invalidarBusqueda();
        var visible = AtencionPresentacion.seleccionVisible(filasPagina, id);
        if (visible == null) {
            cargando = true;
            try {
                periodo.setValue(Periodo.TODAS);
                estadoFiltro.getSelectionModel().selectFirst();
                servicioFiltro.getSelectionModel().selectFirst();
                buscar.setText("Orden #" + id);
                idContextual = id;
            } finally {
                cargando = false;
            }
            cargarPagina(0, id);
            visible = AtencionPresentacion.seleccionVisible(filasPagina, id);
        }
        if (visible == null || visible.getEstado() != EstadoOrden.REGISTRADA
                || visible.getFechaHoraIngreso() == null) {
            tabla.getSelectionModel().clearSelection();
            return false;
        }
        var hoy = LocalDate.now(clock);
        var ingreso = visible.getFechaHoraIngreso().toLocalDate();
        if (ingreso.isBefore(hoy) || ingreso.isAfter(hoy.plusDays(7))) {
            tabla.getSelectionModel().clearSelection();
            return false;
        }
        tabla.getSelectionModel().select(visible);
        tabla.scrollTo(visible);
        return true;
    }

    private void configurarEntrega() {
        colEntrega.setCellValueFactory(d -> Bindings.createObjectBinding(
                () -> EntregaUrgenciaCalculator.calcular(d.getValue().getEstado(),
                        d.getValue().getFechaHoraEntregaEstimada(), ahora.get()), ahora));
        colEntrega.setCellFactory(columna -> new TableCell<>() {
            private final Label etiqueta = new Label();

            @Override
            protected void updateItem(EntregaUrgencia urgencia, boolean vacia) {
                super.updateItem(urgencia, vacia);
                setText(null);
                setGraphic(null);
                etiqueta.setText(null);
                etiqueta.getStyleClass().setAll("entrega-etiqueta");
                if (vacia || urgencia == null) return;
                pintarUrgencia(etiqueta, urgencia);
                setGraphic(etiqueta);
            }
        });
    }

    private void pintarUrgencia(Label etiqueta, EntregaUrgencia urgencia) {
        etiqueta.setText(switch (urgencia) {
            case ENTREGADA -> "Entregada";
            case SIN_ESTIMACION -> "Sin estimación";
            case RETRASADA -> "Retrasada";
            case POR_VENCER -> "Por vencer";
            case A_TIEMPO -> "A tiempo";
        });
        etiqueta.getStyleClass().setAll("entrega-etiqueta", "entrega-" + urgencia.name().toLowerCase(Locale.ROOT));
    }

    private void mostrarDetalle(OrdenAtencion orden) {
        detalleVacio.setVisible(orden == null);
        detalleVacio.setManaged(orden == null);
        detalleContenido.setVisible(orden != null);
        detalleContenido.setManaged(orden != null);
        detalleScroll.setVisible(orden != null);
        detalleScroll.setManaged(orden != null);
        detalleServicios.getChildren().clear();
        detalleId.setText(orden == null ? "Sin selección" : String.format("ATN-%05d", orden.getIdOrden()));
        if (orden == null) {
            detalleCliente.setText(""); detalleDocumento.setText(""); detalleContacto.setText("");
            detalleVehiculo.setText(""); detallePlaca.setText(""); detalleAtributos.setText("");
            detalleObservaciones.setText(""); detalleFechas.setText(""); detalleUrgencia.setText("");
            detalleUrgencia.getStyleClass().clear();
            return;
        }
        var cliente = orden.getCliente();
        detalleCliente.setText(cliente.getNombreRazon());
        detalleDocumento.setText((cliente.getTipoDocumento() == null ? "Documento" : cliente.getTipoDocumento().toString())
                + ": " + texto(cliente.getNroDocumento()));
        detalleContacto.setText("Teléfono: " + texto(cliente.getTelefono()) + "\nCorreo: " + texto(cliente.getCorreo()));
        var vehiculo = orden.getVehiculo();
        detalleVehiculo.setText(texto(vehiculo.getMarca()) + " · " + texto(vehiculo.getModelo()));
        detallePlaca.setText(texto(vehiculo.getPlaca()));
        detalleAtributos.setText("Color: " + texto(vehiculo.getColor()) + "\nTipo: " + texto(vehiculo.getTipoVehiculo()));
        for (var detalle : orden.getDetalles()) {
            Label nombre = new Label(detalle.getServicio().getNombre());
            nombre.setWrapText(true);
            nombre.getStyleClass().add("at-detalle-nombre");
            Label descripcion = new Label(texto(detalle.getServicio().getDescripcion()));
            descripcion.setWrapText(true);
            descripcion.getStyleClass().add("at-detalle-secundario");
            Label precio = new Label("Cantidad: " + detalle.getCantidad() + " · Precio aplicado: "
                    + (detalle.getPrecioAplicado() == null ? "Sin registro" : String.format(Locale.US, "S/ %.2f", detalle.getPrecioAplicado())));
            precio.setWrapText(true);
            precio.getStyleClass().add("at-detalle-secundario");
            var bloque = new VBox(3, nombre, descripcion, precio);
            bloque.getStyleClass().add("at-servicio-item");
            detalleServicios.getChildren().add(bloque);
        }
        detalleObservaciones.setText(texto(orden.getObservaciones()));
        detalleFechas.setText("Estado: " + formatearEstado(orden.getEstado())
                + "\nIngreso: " + fecha(orden.getFechaHoraIngreso())
                + "\nEntrega estimada: " + fecha(orden.getFechaHoraEntregaEstimada())
                + "\nFinalización: " + fecha(orden.getFechaHoraFinalizacion())
                + "\nEntrega real: " + fecha(orden.getFechaHoraEntregaReal()));
        actualizarUrgenciaDetalle();
    }

    private void actualizarUrgenciaDetalle() {
        var orden = seleccionActual();
        if (orden != null) pintarUrgencia(detalleUrgencia,
                EntregaUrgenciaCalculator.calcular(orden.getEstado(), orden.getFechaHoraEntregaEstimada(), ahora.get()));
    }

    private String texto(String valor) { return valor == null || valor.isBlank() ? "Sin registro" : valor; }
    private String fecha(LocalDateTime valor) { return valor == null ? "Sin registro" : valor.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")); }

    private void ajustarDiseno(double ancho) {
        // Leave a small allowance for snapped pixels/borders to avoid a spurious 3+1 wrap.
        double disponible = Math.max(300, Math.floor(ancho) - 42);
        contenido.setPrefWrapLength(disponible);
        tarjetas.setPrefWrapLength(disponible);
        boolean lateral = disponible >= 1100;
        double izquierda = lateral ? Math.floor((disponible - 16) * 0.64) : disponible;
        tablaPanel.setPrefWidth(izquierda);
        detallePanel.setPrefWidth(lateral ? disponible - izquierda - 16 : disponible);
        for (var tarjeta : tarjetas.getChildren()) {
            ((Region) tarjeta).setPrefWidth(Math.floor(disponible >= 760
                    ? (disponible - 36) / 4 : (disponible - 12) / 2));
        }
    }

    private void distribuirFiltros(double ancho) {
        // En una fila amplia, la búsqueda consume el espacio restante. En dos filas,
        // comparte la primera con Período; los demás grupos fluyen sin separadores vacíos.
        double otros = filaFiltros.getChildren().stream().skip(1)
                .mapToDouble(n -> ((Region)n).prefWidth(-1)).sum() + 40;
        grupoBusqueda.setPrefWidth(Math.floor(Math.max(240,
                ancho >= otros + 270 ? ancho - otros : ancho - 195)));
    }

    private void actualizarInstante() {
        LocalDateTime anterior = ahora.get();
        ahora.set(LocalDateTime.now(clock));
        if (anterior != null && !anterior.toLocalDate().equals(ahora.get().toLocalDate()))
            consultarDesdeUi(() -> aplicarFiltros(true));
    }

    private void observarVentana(Window nueva) {
        if (ventanaObservada != null) ventanaObservada.showingProperty().removeListener(visibilidad);
        ventanaObservada = nueva;
        if (nueva != null) nueva.showingProperty().addListener(visibilidad);
        actualizarReloj();
    }

    private void actualizarReloj() {
        reloj.stop();
        if (!cerrado && tabla.getScene() != null && ventanaObservada != null && ventanaObservada.isShowing()) {
            observarBusqueda(true);
            actualizarInstante();
            reloj.playFromStart();
        } else {
            invalidarBusqueda();
            observarBusqueda(false);
        }
    }

    @PreDestroy
    public void cerrar() {
        if (cerrado) return;
        cerrado = true;
        invalidarBusqueda();
        esperaBusqueda.setOnFinished(null);
        observarBusqueda(false);
        reloj.stop();
        tabla.sceneProperty().removeListener(cambioEscena);
        if (tabla.getScene() != null) tabla.getScene().windowProperty().removeListener(cambioVentana);
        observarVentana(null);
    }

    public void actualizarMetricas(){
        aplicarFiltros(false);
    }

    @FXML private void nuevaAtencion(){
        DialogManager.show("/views/formularios/atencion-form.fxml",
                c -> {
                    AtencionFormController x = (AtencionFormController) c;
                    x.configure(null, this::actualizar);
                });
    }

    @FXML private void editar(){
        OrdenAtencion orden = seleccionActual();

        if (orden != null) {
            DialogManager.show("/views/formularios/atencion-form.fxml",
                    c -> {
                        AtencionFormController x = (AtencionFormController) c;
                        x.configure(orden, this::actualizar);
                    });
        }
    }

    @FXML private void finalizar(){
        OrdenAtencion orden = seleccionActual();
        if (orden == null || finalizando || cerrado) return;
        Window owner = tabla.getScene().getWindow();
        if (finalizacionesConfirmadas.contains(orden.getIdOrden())
                || orden.getEstado() == EstadoOrden.FINALIZADA
                || orden.getEstado() == EstadoOrden.PAGADA
                || orden.getEstado() == EstadoOrden.ENTREGADA) {
            alertManager.advertencia(owner, "No se puede finalizar la atención", "La orden ya fue finalizada.");
            return;
        }
        finalizando = true;
        actualizarAcciones(orden);
        try {
            if (!alertManager.confirmar(owner, "Finalizar servicio",
                    "¿Finalizar la atención ATN-" + String.format("%05d", orden.getIdOrden())
                            + " de " + texto(orden.getCliente().getNombreRazon())
                            + " · " + texto(orden.getVehiculo().getPlaca()) + "?")) return;
            try {
                accesoService.verificarAccesoModulo("/views/modulos/atencion.fxml");
                atencionService.finalizarOrden(orden);
            } catch (Exception e) {
                if (Navigator.tratarAutorizacion(e)) return;
                ErroresSeguros.registrar("finalizar-atencion", e);
                if (e instanceof IllegalArgumentException || e instanceof IllegalStateException) {
                    alertManager.advertencia(owner, "No se puede finalizar la atención", ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
                } else {
                    alertManager.error(owner, "No se pudo finalizar la atención",
                            "No se pudo confirmar la operación. Vuelve a cargar la atención antes de reintentar.");
                }
                return;
            }
            finalizacionesConfirmadas.add(orden.getIdOrden());
            try {
                actualizar();
            } catch (Exception e) {
                if (Navigator.tratarAutorizacion(e)) return;
                ErroresSeguros.registrar("presentar-atencion-finalizada", e);
                alertManager.advertencia(owner, "Atención finalizada",
                        "La atención se finalizó, pero no se pudo actualizar la vista. Vuelve a abrir Atención.");
                return;
            }
            alertManager.informacion(owner, "Atención finalizada", "El servicio se finalizó correctamente.");
        } finally {
            finalizando = false;
            actualizarAcciones(seleccionActual());
        }
    }

    @FXML private void entregar() {
        OrdenAtencion seleccionada = seleccionActual();
        if (seleccionada == null) return;
        Window owner = tabla.getScene().getWindow();
        if (!alertManager.confirmar(owner, "Entregar vehículo",
                "¿Registrar la entrega real del vehículo de la orden #" + seleccionada.getIdOrden() + "?")) {
            return;
        }
        try {
            accesoService.verificarAccesoModulo("/views/modulos/atencion.fxml");
            atencionService.entregarOrden(seleccionada);
        } catch (IllegalArgumentException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("entregar-vehiculo", e);
            alertManager.advertencia(owner, "No se puede entregar el vehículo", ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
            return;
        } catch (Exception e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("entregar-vehiculo", e);
            alertManager.error(owner, "No se pudo registrar la entrega",
                    "No se pudo confirmar la operación. Vuelve a cargar la orden antes de reintentar.");
            return;
        }
        try {
            aplicarFiltros(false);
        } catch (Exception e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("presentar-entrega-registrada", e);
            btnEntregar.setDisable(true);
            alertManager.advertencia(owner, "Entrega registrada",
                    "La entrega se registró, pero no se pudo actualizar la vista. Vuelve a abrir Atención.");
            return;
        }
        alertManager.informacion(owner, "Entrega registrada", "La entrega real del vehículo fue registrada.");
    }

    private void actualizarAcciones(OrdenAtencion orden) {
        boolean sinSeleccion = orden == null;
        boolean cerrada = !sinSeleccion && (
                orden.getEstado() == EstadoOrden.FINALIZADA
                        || orden.getEstado() == EstadoOrden.PAGADA
                        || orden.getEstado() == EstadoOrden.ENTREGADA
        );

        btnEditar.setDisable(sinSeleccion || cerrada);
        btnFinalizar.setDisable(sinSeleccion || cerrada || finalizando
                || finalizacionesConfirmadas.contains(orden.getIdOrden()));
        btnEntregar.setDisable(sinSeleccion || orden.getEstado() != EstadoOrden.PAGADA
                || orden.getFechaHoraEntregaReal() != null);
        btnEntregar.setVisible(!btnEntregar.isDisabled());
        btnEntregar.setManaged(btnEntregar.isVisible());
    }


}
