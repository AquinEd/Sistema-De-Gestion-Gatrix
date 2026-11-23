package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.concurrent.FxRequest;

import com.gatrix.sistemaGatrix.controller.dialogos.BoletaInternaController;
import com.gatrix.sistemaGatrix.controller.dialogos.CierreCajaController;
import com.gatrix.sistemaGatrix.controller.formularios.PagoFormController;

import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import com.gatrix.sistemaGatrix.model.entity.MetodoPago;
import com.gatrix.sistemaGatrix.model.entity.Pago;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.animation.PauseTransition;
import javafx.util.Duration;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.Region;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Scope;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class FinanzasController {

    private static final int TAMANO_PAGINA = 7;
    private static final String TODOS_METODOS = "Todos los métodos";
    private static final String TODOS_ESTADOS = "Todos los estados";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_CORTA = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final String[] DIAS = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};

    private final PagoService pagoService;
    private final AlertManager alertManager;
    private final Clock clock;
    private final FxExecutor executor;
    private FxRequest consulta;
    @FXML private Button btnRefrescar;

    public enum Periodo {
        HOY("Hoy"), SEMANA("Semana"), MES("Mes"), MES_ANTERIOR("Mes anterior"),
        TODAS("Todas (histórico)"), PERSONALIZADO("Rango personalizado");
        private final String etiqueta;
        Periodo(String etiqueta) { this.etiqueta = etiqueta; }
        @Override public String toString() { return etiqueta; }
    }

    @FXML private ComboBox<Periodo> periodo;
    @FXML private TextField buscar;
    @FXML private DatePicker fechaInicio;
    @FXML private DatePicker fechaFin;
    @FXML private ComboBox<String> metodoFiltro;
    @FXML private ComboBox<String> estadoFiltro;
    @FXML private ComboBox<String> semanaFiltro;
    @FXML private Label mensajeFiltro;
    @FXML private Label filtrosAplicados;
    @FXML private Button btnFiltrar;

    @FXML private Label mIngresos;
    @FXML private Label mPagos;
    @FXML private Label mPromedio;
    @FXML private Label mCaja;
    @FXML private Label lblResultado;
    @FXML private Label lblPagina;
    @FXML private Label lblPeriodo;
    @FXML private Label lblTotalSemana;
    @FXML private Label lblBalanceIngresos;
    @FXML private Label lblVariacion;

    @FXML private ScrollPane finScroll;
    @FXML private VBox finPage;
    @FXML private FlowPane finMain;
    @FXML private VBox panelMovimientos;
    @FXML private VBox panelDerecho;
    @FXML private TilePane panelTarjetas;
    @FXML private VBox tarjetaBalance;
    @FXML private VBox tarjetaUltimos;
    @FXML private HBox paginasNumeradas;
    @FXML private Button btnBoleta;

    @FXML private Button btnAnterior;
    @FXML private Button btnSiguiente;
    @FXML private TableView<Pago> tabla;
    @FXML private TableColumn<Pago, String> colFecha;
    @FXML private TableColumn<Pago, String> colConcepto;
    @FXML private TableColumn<Pago, String> colCliente;
    @FXML private TableColumn<Pago, String> colMetodo;
    @FXML private TableColumn<Pago, String> colMonto;
    @FXML private TableColumn<Pago, String> colEstado;
    @FXML private BarChart<String, Number> graficoIngresos;
    @FXML private VBox listaUltimos;

    private final ObservableList<Pago> datosPagina = FXCollections.observableArrayList();
    private List<Pago> todosLosPagos = List.of();
    private List<Pago> pagosFiltrados = List.of();
    private int paginaActual;
    private boolean dobleColumnaActiva;
    private boolean actualizandoControles;
    private boolean cerrado;
    private final PauseTransition esperaBusqueda = new PauseTransition(Duration.millis(350));
    // Los DatePicker son un borrador. Solo Aplicar rango modifica estas fechas efectivas.
    private record Filtro(Periodo periodo, LocalDate desde, LocalDate hasta,
                          String busqueda, String metodo, String estado) {}
    private Filtro filtro = filtroInicial();

    private static Filtro filtroInicial() {
        return new Filtro(Periodo.TODAS, null, null, "", TODOS_METODOS, TODOS_ESTADOS);
    }

    @FXML
    public void initialize() {
        consulta = new FxRequest(executor);
        btnRefrescar.textProperty().bind(javafx.beans.binding.Bindings.when(consulta.busyProperty()).then("Cargando…").otherwise("Refrescar"));
        configurarTabla();
        configurarGrafico();
        // Etiqueta estable de la paginación que puede recibir el foco.
        lblPagina.setFocusTraversable(true);
        finScroll.viewportBoundsProperty().addListener((observado, anterior, actual) ->
                ajustarDiseno(actual.getWidth()));
        // La tabla crece hasta alcanzar la altura del gráfico y las tarjetas.
        panelDerecho.heightProperty().addListener((observado, anterior, actual) ->
                ajustarAlturaMovimientos());
        Platform.runLater(() -> ajustarDiseno(finScroll.getViewportBounds().getWidth()));

        estadoFiltro.getItems().setAll(
                TODOS_ESTADOS, "Confirmado", "Pendiente", "Anulado"
        );
        estadoFiltro.getSelectionModel().selectFirst();

        semanaFiltro.getItems().setAll("Esta semana", "Semana anterior");
        semanaFiltro.getSelectionModel().selectFirst();

        periodo.getItems().setAll(Periodo.values());
        periodo.setValue(Periodo.TODAS);
        fechaInicio.setDisable(true);
        fechaFin.setDisable(true);
        periodo.valueProperty().addListener((obs, anterior, actual) -> cambiarPeriodo());
        metodoFiltro.valueProperty().addListener((obs, anterior, actual) -> aplicarControles());
        estadoFiltro.valueProperty().addListener((obs, anterior, actual) -> aplicarControles());
        fechaInicio.valueProperty().addListener((obs, anterior, actual) -> mostrarEstadoRango());
        fechaFin.valueProperty().addListener((obs, anterior, actual) -> mostrarEstadoRango());
        esperaBusqueda.setOnFinished(evento -> aplicarControles());
        buscar.textProperty().addListener((obs, anterior, actual) -> {
            if (!actualizandoControles && !cerrado) esperaBusqueda.playFromStart();
        });
        WindowUtil.onDiscard(finScroll, () -> { cerrado = true; esperaBusqueda.stop(); consulta.close(); });
        actualizar();
    }

    private void configurarTabla() {
        colFecha.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getFechaHora() == null ? "—" :
                        d.getValue().getFechaHora().format(FECHA_CORTA)
        ));
        colConcepto.setCellValueFactory(d -> new SimpleStringProperty(
                "Orden #" + d.getValue().getOrdenAtencion().getIdOrden()
        ));
        colCliente.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getOrdenAtencion().getCliente().getNombreRazon()
        ));
        colMetodo.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getMetodoPago().getNombre()
        ));
        colMonto.setCellValueFactory(d -> new SimpleStringProperty(
                moneda(d.getValue().getMonto())
        ));
        colEstado.setCellValueFactory(d -> new SimpleStringProperty(
                formatearEstado(d.getValue().getEstadoPago())
        ));
        colEstado.setCellFactory(columna -> new TableCell<>() {
            private final Label etiqueta = new Label();

            {
                etiqueta.getStyleClass().add("fin-state");
                setAlignment(Pos.CENTER_LEFT);
            }

            @Override
            protected void updateItem(String estado, boolean vacio) {
                super.updateItem(estado, vacio);
                if (vacio || estado == null) {
                    setGraphic(null);
                    return;
                }
                etiqueta.setText(estado);
                etiqueta.getStyleClass().removeAll(
                        "fin-state-confirmed", "fin-state-pending", "fin-state-cancelled"
                );
                String estilo = switch (estado) {
                    case "Confirmado" -> "fin-state-confirmed";
                    case "Pendiente" -> "fin-state-pending";
                    default -> "fin-state-cancelled";
                };
                etiqueta.getStyleClass().add(estilo);
                setGraphic(etiqueta);
                setText(null);
            }
        });
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tabla.setItems(datosPagina);
        // El botón permanece disponible: si no hay un pago seleccionado,
        // mostrará una explicación en lugar de aparentar estar averiado.
        btnBoleta.setDisable(false);
        btnBoleta.setTooltip(new javafx.scene.control.Tooltip(
                "Selecciona una fila con pago confirmado y después pulsa aquí."
        ));
    }

    private void configurarGrafico() {
        graficoIngresos.setLegendVisible(false);
        graficoIngresos.setAnimated(false);
        NumberAxis ejeValores = (NumberAxis) graficoIngresos.getYAxis();
        ejeValores.setMinorTickVisible(false);
        ejeValores.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number valor) {
                double numero = valor.doubleValue();
                return numero >= 1000
                        ? String.format(Locale.US, "%.0fk", numero / 1000)
                        : String.format(Locale.US, "%.0f", numero);
            }

            @Override
            public Number fromString(String texto) {
                return 0;
            }
        });
    }

    private void cargarMetodos(List<MetodoPago> metodos) {
        String seleccionAnterior = metodoFiltro.getValue();
        List<String> nombres = new ArrayList<>();
        nombres.add(TODOS_METODOS);
        for (MetodoPago metodo : metodos) {
            if (!nombres.contains(metodo.getNombre())) {
                nombres.add(metodo.getNombre());
            }
        }
        metodoFiltro.getItems().setAll(nombres);
        metodoFiltro.getSelectionModel().select(
                nombres.contains(seleccionAnterior) ? seleccionAnterior : TODOS_METODOS
        );
    }

    public void actualizar() {
        if (cerrado) return;
        lblResultado.setText("Cargando pagos…");
        var servicio = pagoService;
        consulta.read(() -> new Datos(servicio.listarPagos(), servicio.listarMetodosPago()), this::presentar, e -> {
            if (Navigator.tratarAutorizacion(e)) { todosLosPagos = List.of(); aplicarFiltros(); return; }
            lblResultado.setText("No se pudieron cargar los pagos. Usa Refrescar.");
            alertManager.error(Navigator.stage(), "No se pudo actualizar Finanzas", ErroresSeguros.mensaje(e, "No se pudo consultar la información. Usa Refrescar para volver a cargarla."));
        });
    }

    private record Datos(List<Pago> pagos, List<MetodoPago> metodos) {}

    private void presentar(Datos datos) {
        todosLosPagos = datos.pagos();
        actualizandoControles = true;
        try { cargarMetodos(datos.metodos()); }
        finally { actualizandoControles = false; }
        // Si se retiró un método del catálogo, conservar el fallback previo a Todos.
        filtro = new Filtro(filtro.periodo(), filtro.desde(), filtro.hasta(), filtro.busqueda(),
                metodoFiltro.getValue(), filtro.estado());
        aplicarFiltros();
    }

    private void aplicarControles() {
        if (actualizandoControles || cerrado) return;
        esperaBusqueda.stop();
        filtro = new Filtro(filtro.periodo(), filtro.desde(), filtro.hasta(),
                buscar.getText().strip().toLowerCase(Locale.ROOT), metodoFiltro.getValue(), estadoFiltro.getValue());
        aplicarFiltros();
    }

    private void aplicarFiltros() {
        LocalDate desde = filtro.desde();
        LocalDate hasta = filtro.hasta();
        String consulta = filtro.busqueda();

        String metodo = filtro.metodo();
        String estado = filtro.estado();
        pagosFiltrados = todosLosPagos.stream()
                .filter(p -> consulta.isEmpty() || textoBusqueda(p).contains(consulta))
                .filter(p -> {
                    if (p.getFechaHora() == null) {
                        return desde == null && hasta == null;
                    }
                    LocalDate fechaPago = p.getFechaHora().toLocalDate();
                    return (desde == null || !fechaPago.isBefore(desde))
                            && (hasta == null || !fechaPago.isAfter(hasta));
                })
                .filter(p -> metodo == null || TODOS_METODOS.equals(metodo)
                        || p.getMetodoPago().getNombre().equals(metodo))
                .filter(p -> estado == null || TODOS_ESTADOS.equals(estado)
                        || formatearEstado(p.getEstadoPago()).equals(estado))
                .sorted(Comparator.comparing(
                        Pago::getFechaHora,
                        Comparator.nullsLast(Comparator.reverseOrder())
                ))
                .toList();

        paginaActual = 0;
        actualizarPagina();
        actualizarResumen();
        actualizarGrafico();
        actualizarUltimos();
        filtrosAplicados.setText("Período aplicado: " + filtro.periodo()
                + (desde == null ? "" : " · " + FECHA.format(desde) + " – " + FECHA.format(hasta)));
        mostrarEstadoRango();
    }

    private String textoBusqueda(Pago pago) {
        return ("Orden #" + pago.getOrdenAtencion().getIdOrden() + " "
                + pago.getOrdenAtencion().getCliente().getNombreRazon() + " "
                + (pago.getNroOperacion() == null ? "" : pago.getNroOperacion()))
                .toLowerCase(Locale.ROOT);
    }

    private void mostrarEstadoRango() {
        boolean personalizado = periodo.getValue() == Periodo.PERSONALIZADO;
        LocalDate desde = fechaInicio.getValue();
        LocalDate hasta = fechaFin.getValue();
        boolean invertido = desde != null && hasta != null && desde.isAfter(hasta);
        boolean valido = desde != null && hasta != null && !invertido;
        btnFiltrar.setDisable(!personalizado || !valido);
        mensajeFiltro.setManaged(personalizado);
        mensajeFiltro.setVisible(personalizado);
        mensajeFiltro.getStyleClass().removeAll("fin-filter-error", "fin-filter-help");
        mensajeFiltro.getStyleClass().add(invertido ? "fin-filter-error" : "fin-filter-help");
        mensajeFiltro.setText(invertido ? "La fecha inicial no puede ser posterior a la final."
                : !valido ? "Completa ambas fechas y pulsa Aplicar rango. Se conservan los resultados del período aplicado."
                : filtro.periodo() == Periodo.PERSONALIZADO && desde.equals(filtro.desde()) && hasta.equals(filtro.hasta())
                    ? "Rango aplicado. Ambos días están incluidos."
                    : "Fechas pendientes de aplicar. Pulsa Aplicar rango; se conservan los resultados anteriores.");
    }

    @FXML
    private void aplicarRango() {
        mostrarEstadoRango();
        if (btnFiltrar.isDisabled() || cerrado) return;
        filtro = new Filtro(Periodo.PERSONALIZADO, fechaInicio.getValue(), fechaFin.getValue(),
                filtro.busqueda(), filtro.metodo(), filtro.estado());
        aplicarControles();
    }

    private void cambiarPeriodo() {
        if (actualizandoControles || cerrado || periodo.getValue() == null) return;
        Periodo elegido = periodo.getValue();
        boolean personalizado = elegido == Periodo.PERSONALIZADO;
        fechaInicio.setDisable(!personalizado);
        fechaFin.setDisable(!personalizado);
        fechaInicio.setValue(null);
        fechaFin.setValue(null);
        mostrarEstadoRango();
        if (personalizado) return; // Se conserva el período efectivo hasta aplicar ambas fechas.
        LocalDate hoy = LocalDate.now(clock);
        LocalDate desde = switch (elegido) {
            case HOY -> hoy;
            case SEMANA -> hoy.with(DayOfWeek.MONDAY);
            case MES -> hoy.withDayOfMonth(1);
            case MES_ANTERIOR -> hoy.minusMonths(1).withDayOfMonth(1);
            default -> null;
        };
        LocalDate hasta = switch (elegido) {
            case HOY -> hoy;
            case SEMANA -> desde.plusDays(6);
            case MES, MES_ANTERIOR -> desde.plusMonths(1).minusDays(1);
            default -> null;
        };
        filtro = new Filtro(elegido, desde, hasta, filtro.busqueda(), filtro.metodo(), filtro.estado());
        aplicarControles();
    }

    @FXML
    private void limpiarFiltros() {
        esperaBusqueda.stop();
        actualizandoControles = true;
        try {
            fechaInicio.setValue(null);
            fechaFin.setValue(null);
            fechaInicio.setDisable(true);
            fechaFin.setDisable(true);
            metodoFiltro.setValue(TODOS_METODOS);
            estadoFiltro.setValue(TODOS_ESTADOS);
            buscar.clear();
            periodo.setValue(Periodo.TODAS);
            semanaFiltro.getSelectionModel().selectFirst();
        } finally { actualizandoControles = false; }
        filtro = filtroInicial();
        aplicarFiltros();
    }

    @FXML
    private void refrescar() {
        actualizar();
    }

    @FXML
    private void verTodos() {
        limpiarFiltros();
        irATabla();
    }

    @FXML
    private void verMovimientos() {
        irATabla();
        tabla.requestFocus();
        if (!datosPagina.isEmpty()) {
            tabla.getSelectionModel().selectFirst();
            tabla.scrollTo(0);
        }
    }

    private void irATabla() {
        Platform.runLater(() -> {
            finPage.applyCss();
            finPage.layout();
            if (finPage.getScene() == null) {
                return;
            }
            Bounds posicion = finPage.sceneToLocal(
                    tabla.localToScene(tabla.getBoundsInLocal())
            );
            double disponible = finPage.getLayoutBounds().getHeight()
                    - finScroll.getViewportBounds().getHeight();
            if (disponible > 0) {
                finScroll.setVvalue(Math.max(0, Math.min(1,
                        (posicion.getMinY() - 18) / disponible
                )));
            }
        });
    }

    // Dos columnas amplias cuando hay espacio; en ventana reducida,
    // los paneles se apilan sin comprimir la tabla ni el gráfico.
    private void ajustarDiseno(double anchoViewport) {
        if (anchoViewport <= 0) {
            return;
        }
        double disponible = Math.max(300, anchoViewport - 40);
        dobleColumnaActiva = disponible >= 1160;

        double anchoTabla = dobleColumnaActiva
                ? Math.floor((disponible - 14) * 0.58)
                : disponible;
        double anchoDerecho = dobleColumnaActiva
                ? disponible - anchoTabla - 14
                : disponible;

        finMain.setPrefWrapLength(disponible);
        panelMovimientos.setPrefWidth(anchoTabla);
        panelDerecho.setPrefWidth(anchoDerecho);
        graficoIngresos.setPrefHeight(anchoDerecho >= 650 ? 360 : 315);

        // TilePane mantiene ambas tarjetas juntas cuando caben,
        // evitando la columna vacía observada debajo de la gráfica.
        boolean dosTarjetas = anchoDerecho >= 470;
        double anchoTarjeta = dosTarjetas
                ? Math.floor((anchoDerecho - 12) / 2)
                : Math.max(250, anchoDerecho - 12);
        panelTarjetas.setPrefWidth(anchoDerecho);
        panelTarjetas.setPrefColumns(dosTarjetas ? 2 : 1);
        panelTarjetas.setPrefTileWidth(anchoTarjeta);
        tarjetaBalance.setPrefWidth(anchoTarjeta);
        tarjetaUltimos.setPrefWidth(anchoTarjeta);

        ajustarAlturaMovimientos();
    }

    private void ajustarAlturaMovimientos() {
        if (!dobleColumnaActiva) {
            panelMovimientos.setMinHeight(Region.USE_COMPUTED_SIZE);
            panelMovimientos.setPrefHeight(Region.USE_COMPUTED_SIZE);
            tabla.setMinHeight(320);
            tabla.setPrefHeight(510);
            return;
        }

        double altoDerecho = panelDerecho.getHeight();
        if (altoDerecho <= 200) {
            return; // Esperar la primera disposición JavaFX.
        }

        // Alinear el panel de la tabla con el final de las tarjetas derechas.
        // VBox puede reducir un TableView con prefHeight, por eso aquí
        // también se ajusta minHeight para evitar el hueco bajo la paginación.
        double altoTabla = Math.max(320, altoDerecho - 112);
        panelMovimientos.setMinHeight(altoDerecho);
        panelMovimientos.setPrefHeight(altoDerecho);
        tabla.setMinHeight(altoTabla);
        tabla.setPrefHeight(altoTabla);
    }

    @FXML
    private void generarBoleta() {
        Pago seleccionado = tabla.getSelectionModel().getSelectedItem();
        if (seleccionado == null) {
            alertManager.advertencia(finScroll.getScene().getWindow(),
                    "Selecciona un pago",
                    "Primero haz clic en una fila de la tabla Movimientos recientes "
                            + "que tenga estado Confirmado. Después pulsa Generar Boleta / Factura.");
            return;
        }
        if (seleccionado.getEstadoPago() != EstadoPago.CONFIRMADO) {
            alertManager.advertencia(finScroll.getScene().getWindow(),
                    "Pago no confirmado",
                    "Solo se puede generar un comprobante para un pago confirmado.");
            return;
        }
        try {
            DialogManager.show("/views/dialogos/boleta-interna.fxml",
                    c -> ((BoletaInternaController) c).configure(seleccionado));
        } catch (RuntimeException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            ErroresSeguros.registrar("abrir-comprobante", e);
            alertManager.error(finScroll.getScene().getWindow(),
                    "No se pudo abrir el comprobante",
                    ErroresSeguros.mensaje(e, "No se pudo abrir el comprobante. Vuelve a consultar el pago e inténtalo nuevamente."));
        }
    }

    private void actualizarPagina() {
        Pago seleccion = tabla.getSelectionModel().getSelectedItem();
        int total = pagosFiltrados.size();
        int paginas = Math.max(1, (int) Math.ceil(total / (double) TAMANO_PAGINA));
        paginaActual = Math.max(0, Math.min(paginaActual, paginas - 1));
        int inicio = paginaActual * TAMANO_PAGINA;
        int fin = Math.min(inicio + TAMANO_PAGINA, total);

        datosPagina.setAll(pagosFiltrados.subList(inicio, fin));
        tabla.sort();
        if (seleccion != null) datosPagina.stream()
                .filter(p -> java.util.Objects.equals(p.getIdPago(), seleccion.getIdPago()))
                .findFirst().ifPresent(p -> tabla.getSelectionModel().select(p));
        lblPagina.setText("Página " + (paginaActual + 1) + " de " + paginas);
        actualizarNumerosPagina(paginas);
        lblResultado.setText(total == 0
                ? "Sin movimientos registrados"
                : "Mostrando " + (inicio + 1) + " a " + fin + " de " + total);
        btnAnterior.setDisable(paginaActual == 0);
        btnSiguiente.setDisable(paginaActual >= paginas - 1);
    }

    /**
     * Conserva los botones de paginación que ya existen. Reconstruirlos en
     * cada clic hacía perder el foco del botón seleccionado y podía provocar
     * que el ScrollPane desplazara la vista hacia el gráfico.
     */
    private void actualizarNumerosPagina(int paginas) {
        int inicio = Math.max(0, Math.min(paginaActual - 2, paginas - 5));
        int fin = Math.min(paginas, inicio + 5);
        int cantidadVisible = fin - inicio;

        while (paginasNumeradas.getChildren().size() < cantidadVisible) {
            paginasNumeradas.getChildren().add(new Button());
        }
        while (paginasNumeradas.getChildren().size() > cantidadVisible) {
            paginasNumeradas.getChildren().remove(paginasNumeradas.getChildren().size() - 1);
        }

        for (int i = 0; i < cantidadVisible; i++) {
            int destino = inicio + i;
            Button boton = (Button) paginasNumeradas.getChildren().get(i);
            boton.setText(String.valueOf(destino + 1));
            boton.getStyleClass().removeAll("fin-page-number-active", "fin-page-number");
            boton.getStyleClass().add(destino == paginaActual
                    ? "fin-page-number-active" : "fin-page-number");
            boton.setDisable(destino == paginaActual);
            boton.setOnAction(evento -> navegarPagina(destino));
        }
    }

    /**
     * La paginación solo cambia las filas de la tabla: no debe desplazar
     * el ScrollPane externo ni alterar la posición del gráfico.
     */
    private void navegarPagina(int destino) {
        int paginas = Math.max(1,
                (pagosFiltrados.size() + TAMANO_PAGINA - 1) / TAMANO_PAGINA);
        if (destino < 0 || destino >= paginas || destino == paginaActual) {
            return;
        }

        double altoDesplazableAnterior = Math.max(0,
                finPage.getLayoutBounds().getHeight()
                        - finScroll.getViewportBounds().getHeight());
        double desplazamientoEnPixeles = finScroll.getVvalue() * altoDesplazableAnterior;

        // El botón pulsado puede deshabilitarse al llegar a la nueva página.
        // Mantener el foco en esta etiqueta, ubicada en la misma paginación,
        // evita que JavaFX lo traslade a otro control más abajo.
        lblPagina.requestFocus();

        paginaActual = destino;
        actualizarPagina();
        tabla.getSelectionModel().clearSelection();
        tabla.scrollTo(0); // Solo el scroll INTERNO de la tabla.

        // Restaurar tras la actualización visual y el cálculo del layout.
        Platform.runLater(() -> {
            if (finScroll.getScene() == null) {
                return;
            }
            double altoDesplazableActual = Math.max(0,
                    finPage.getLayoutBounds().getHeight()
                            - finScroll.getViewportBounds().getHeight());
            if (altoDesplazableActual > 0) {
                finScroll.setVvalue(Math.max(finScroll.getVmin(),
                        Math.min(finScroll.getVmax(),
                                desplazamientoEnPixeles / altoDesplazableActual)));
            }
        });
    }

    @FXML
    private void anteriorPagina() {
        navegarPagina(paginaActual - 1);
    }

    @FXML
    private void siguientePagina() {
        navegarPagina(paginaActual + 1);
    }

    private void actualizarResumen() {
        LocalDate hoy = LocalDate.now(clock);
        BigDecimal ingresosHoy = sumarConfirmados(pagosFiltrados.stream()
                .filter(p -> p.getFechaHora() != null
                        && p.getFechaHora().toLocalDate().equals(hoy))
                .toList());
        BigDecimal totalConfirmados = sumarConfirmados(pagosFiltrados);

        mIngresos.setText(moneda(ingresosHoy));
        mPagos.setText(String.valueOf(pagosFiltrados.size()));
        long cantidadConfirmados = pagosFiltrados.stream()
                .filter(p -> p.getEstadoPago() == EstadoPago.CONFIRMADO)
                .count();
        BigDecimal promedio = cantidadConfirmados == 0
                ? BigDecimal.ZERO
                : totalConfirmados.divide(BigDecimal.valueOf(cantidadConfirmados),
                2, RoundingMode.HALF_UP);
        mPromedio.setText(moneda(promedio));
        mCaja.setText(moneda(totalConfirmados));
        lblBalanceIngresos.setText(moneda(totalConfirmados));

        LocalDate inicioSemana = hoy.with(DayOfWeek.MONDAY);
        BigDecimal semanaActual = sumarEntre(inicioSemana, inicioSemana.plusDays(6));
        BigDecimal semanaAnterior = sumarEntre(inicioSemana.minusWeeks(1), inicioSemana.minusDays(1));
        if (semanaAnterior.signum() == 0) {
            lblVariacion.setText("Sin comparativo previo");
        } else {
            BigDecimal variacion = semanaActual.subtract(semanaAnterior)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(semanaAnterior, 1, RoundingMode.HALF_UP);
            lblVariacion.setText(String.format(Locale.US, "%+.1f%%", variacion));
        }
    }

    private BigDecimal sumarConfirmados(List<Pago> pagos) {
        return pagos.stream()
                .filter(p -> p.getEstadoPago() == EstadoPago.CONFIRMADO)
                .map(Pago::getMonto)
                .filter(monto -> monto != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumarEntre(LocalDate desde, LocalDate hasta) {
        return sumarConfirmados(pagosFiltrados.stream()
                .filter(p -> p.getFechaHora() != null)
                .filter(p -> {
                    LocalDate dia = p.getFechaHora().toLocalDate();
                    return !dia.isBefore(desde) && !dia.isAfter(hasta);
                })
                .toList());
    }

    @FXML
    private void cambiarSemana() {
        if (actualizandoControles) return;
        actualizarGrafico();
    }

    private void actualizarGrafico() {
        LocalDate lunes = LocalDate.now(clock).with(DayOfWeek.MONDAY);
        if ("Semana anterior".equals(semanaFiltro.getValue())) {
            lunes = lunes.minusWeeks(1);
        }
        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        for (int i = 0; i < 7; i++) {
            LocalDate dia = lunes.plusDays(i);
            BigDecimal totalDia = sumarEntre(dia, dia);
            serie.getData().add(new XYChart.Data<>(DIAS[i], totalDia.doubleValue()));
        }
        graficoIngresos.getData().setAll(serie);
        lblTotalSemana.setText("Total de la semana: " + moneda(sumarEntre(lunes, lunes.plusDays(6))));
        lblPeriodo.setText(FECHA.format(lunes) + "  –  " + FECHA.format(lunes.plusDays(6)));
    }

    private void actualizarUltimos() {
        listaUltimos.getChildren().clear();
        if (pagosFiltrados.isEmpty()) {
            Label vacio = new Label("Aún no hay movimientos.");
            vacio.getStyleClass().add("fin-muted-small");
            vacio.setWrapText(true);
            listaUltimos.getChildren().add(vacio);
            return;
        }
        for (Pago pago : pagosFiltrados.stream().limit(3).toList()) {
            Label icono = new Label(pago.getEstadoPago() == EstadoPago.ANULADO ? "×" : "↑");
            icono.getStyleClass().add("fin-recent-symbol");
            HBox fondo = new HBox(icono);
            fondo.setAlignment(Pos.CENTER);
            fondo.getStyleClass().add("fin-recent-icon");

            Label concepto = new Label("Pago de orden #" + pago.getOrdenAtencion().getIdOrden());
            concepto.getStyleClass().add("fin-recent-description");
            concepto.setWrapText(true);

            Label fecha = new Label(pago.getFechaHora() == null
                    ? "Sin fecha" : pago.getFechaHora().format(FECHA_HORA));
            fecha.getStyleClass().add("fin-recent-date");

            Label monto = new Label(moneda(pago.getMonto()));
            monto.getStyleClass().add("fin-recent-amount");

            VBox texto = new VBox(2, concepto, fecha, monto);
            HBox fila = new HBox(6, fondo, texto);
            fila.setAlignment(Pos.TOP_LEFT);
            fila.getStyleClass().add("fin-recent-item");
            listaUltimos.getChildren().add(fila);
        }
    }

    @FXML
    private void pago() {
        DialogManager.show("/views/formularios/pago-form.fxml",
                c -> ((PagoFormController) c).configure(this::actualizar));
    }

    @FXML
    private void cierre() {
        DialogManager.show("/views/dialogos/cierre-caja.fxml",
                c -> ((CierreCajaController) c).configure(pagoService.totalIngresos()));
    }

    @FXML
    private void reportes() {
        DialogManager.show("/views/dialogos/reporte-ingresos.fxml", c -> {});
    }

    private String formatearEstado(EstadoPago estado) {
        if (estado == null) {
            return "Pendiente";
        }
        return switch (estado) {
            case CONFIRMADO -> "Confirmado";
            case PENDIENTE -> "Pendiente";
            case ANULADO -> "Anulado";
        };
    }

    private String moneda(BigDecimal importe) {
        return String.format(Locale.US, "S/ %,.2f", importe == null ? BigDecimal.ZERO : importe);
    }
}
