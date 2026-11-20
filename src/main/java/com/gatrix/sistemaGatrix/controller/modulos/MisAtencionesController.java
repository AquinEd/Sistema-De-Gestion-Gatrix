package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import static com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.formatearEstado;
import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.repository.TrabajosAsignadosRepository;
import com.gatrix.sistemaGatrix.model.repository.TrabajosAsignadosRepository.Columna;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.scene.layout.Region;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;

@Component
@Scope("prototype")
@RequiredArgsConstructor
public class MisAtencionesController {
    private final MisAtencionesService trabajos;
    private final AlertManager alertas;
    private final SesionManager sesion;
    private final Clock clock;
    @FXML private ScrollPane vista;
    @FXML private TextField buscar;
    @FXML private ComboBox<Periodo> periodo;
    @FXML private ComboBox<OpcionEstado> estadoFiltro;
    @FXML private FlowPane filaFiltros, paneles;
    @FXML private VBox grupoBusqueda, tablaPanel, detallePanel;
    @FXML private DatePicker inicio, fin;
    @FXML private HBox rango;
    @FXML private TableView<TrabajoAsignado> tabla;
    @FXML private TableColumn<TrabajoAsignado, String> id, ingreso, placa, estado, servicios;
    @FXML private Label detalle, paginaActual;
    @FXML private Button finalizar, anterior, siguiente;
    private final PauseTransition pausa = new PauseTransition(Duration.millis(350));
    private int pagina;
    private long revision, revisionDetalle;
    private boolean ajustando, procesando;
    private TrabajoAsignado visible;
    private LocalDate desde, hasta;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private record OpcionEstado(EstadoOrden estado) {
        @Override public String toString() {
            return estado == null ? "Todos los estados" : formatearEstado(estado);
        }
    }

    @FXML private void initialize() {
        periodo.getItems().setAll(Periodo.values());
        periodo.setValue(Periodo.HOY);
        estadoFiltro.getItems().add(new OpcionEstado(null));
        for (var valor : EstadoOrden.values()) estadoFiltro.getItems().add(new OpcionEstado(valor));
        estadoFiltro.getSelectionModel().selectFirst();
        filaFiltros.widthProperty().addListener((o,a,b) -> {
            double otros = filaFiltros.getChildren().stream().skip(1).mapToDouble(n -> ((Region)n).prefWidth(-1)).sum()
                    + (filaFiltros.getChildren().size() - 1) * filaFiltros.getHgap();
            double ancho = b.doubleValue();
            grupoBusqueda.setPrefWidth(Math.floor(Math.max(240, ancho >= otros + 270 ? ancho - otros : ancho - 195)));
        });
        vista.viewportBoundsProperty().addListener((o,a,b) -> {
            double ancho = Math.max(300, Math.floor(b.getWidth()) - 42);
            double tablaAncho = ancho >= 980 ? Math.floor((ancho - 16) * 0.64) : ancho;
            paneles.setPrefWrapLength(ancho);
            tablaPanel.setPrefWidth(tablaAncho);
            detallePanel.setPrefWidth(ancho >= 980 ? ancho - tablaAncho - 16 : ancho);
        });
        columna(id, t -> "#" + t.id(), Columna.ID);
        columna(ingreso, t -> fecha(t.ingreso()), Columna.INGRESO);
        columna(placa, TrabajoAsignado::placa, Columna.PLACA);
        columna(servicios, TrabajoAsignado::servicios, null);
        columna(estado, t -> formatearEstado(t.estado()), Columna.ESTADO);
        estado.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String valor, boolean vacia) {
                super.updateItem(valor, vacia);
                setGraphic(null);
                if (vacia || valor == null) return;
                var etiqueta = new Label(valor);
                var clase = valor.equals("En proceso") ? "proceso" : valor.toLowerCase(Locale.ROOT);
                etiqueta.getStyleClass().setAll("at-estado", "at-estado-" + clase);
                setGraphic(etiqueta);
            }
        });
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.setSortPolicy(t -> {
            // TableView mantiene la selección en una operación atómica mientras ejecuta la política.
            if (vista.getScene() != null) Platform.runLater(() -> {
                if (vista.getScene() != null) primera();
            });
            return true;
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o, antes, actual) -> seleccionar(actual));
        pausa.setOnFinished(e -> primera());
        buscar.textProperty().addListener((o,a,b) -> { if (!ajustando) pausa.playFromStart(); });
        estadoFiltro.setOnAction(e -> primera());
        periodo.setOnAction(e -> {
            boolean personalizado = periodo.getValue() == Periodo.PERSONALIZADO;
            rango.setVisible(personalizado);
            rango.setManaged(personalizado);
            if (!personalizado || desde != null) primera();
            else invalidar();
        });
        vista.sceneProperty().addListener((o,a,b) -> {
            if (b == null) invalidar();
            else refrescar();
        });
    }

    private void columna(TableColumn<TrabajoAsignado,String> col, Function<TrabajoAsignado,String> valor, Columna campo) {
        col.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(valor.apply(c.getValue())));
        col.setUserData(campo);
    }

    private static String fecha(LocalDateTime valor) { return valor == null ? "Sin registro" : FECHA.format(valor); }

    private void invalidar() {
        pausa.stop();
        revision++;
        tabla.getSelectionModel().clearSelection();
        tabla.getItems().clear();
        seleccionar(null);
        anterior.setDisable(true);
        siguiente.setDisable(true);
    }

    @FXML private void aplicar() {
        var filtro = new Filtro(Periodo.PERSONALIZADO, "", null, null, inicio.getValue(), fin.getValue());
        try { filtro.intervalo(LocalDate.now(clock), false); }
        catch (IllegalArgumentException e) { advertir(ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente.")); return; }
        desde = inicio.getValue();
        hasta = fin.getValue();
        primera();
    }

    @FXML private void limpiarFiltros() {
        ajustando = true;
        buscar.clear();
        estadoFiltro.getSelectionModel().selectFirst();
        periodo.setValue(Periodo.HOY);
        desde = hasta = null;
        inicio.setValue(null);
        fin.setValue(null);
        ajustando = false;
        primera();
    }

    private void primera() { if (!ajustando) { pagina = 0; refrescar(); } }
    @FXML private void avanzar() { pagina++; refrescar(); }
    @FXML private void retroceder() { pagina = Math.max(0, pagina - 1); refrescar(); }

    @FXML private void refrescar() {
        var previa = tabla.getSelectionModel().getSelectedItem();
        invalidar();
        if (periodo.getValue() == Periodo.PERSONALIZADO && desde == null) return;
        long turno = revision;
        int indice = pagina;
        var filtro = new Filtro(periodo.getValue(), buscar.getText(), estadoFiltro.getValue().estado(), null, desde, hasta);
        var orden = tabla.getSortOrder().stream().map(c -> new TrabajosAsignadosRepository.Orden(
                (Columna)c.getUserData(), c.getSortType() == TableColumn.SortType.ASCENDING)).toList();
        paginaActual.setText("Consultando…");
        consultar(() -> trabajos.pagina(filtro, indice, orden), () -> turno == revision, filas -> {
            if (filas.isEmpty() && pagina > 0) { primera(); return; }
            int limite = TrabajosAsignadosRepository.TAMANO;
            tabla.getItems().setAll(filas.stream().limit(limite).toList());
            tabla.getSelectionModel().clearSelection();
            tabla.setPrefHeight(38 + tabla.getFixedCellSize() * Math.clamp(tabla.getItems().size(), 3, 7));
            paginaActual.setText("Página " + (pagina + 1));
            anterior.setDisable(pagina == 0);
            siguiente.setDisable(filas.size() <= limite);
            if (previa != null) tabla.getItems().stream().filter(t -> t.id().equals(previa.id())).findFirst()
                    .ifPresent(t -> tabla.getSelectionModel().select(t));
        });
    }

    private void seleccionar(TrabajoAsignado fila) {
        long turno = ++revisionDetalle;
        visible = null;
        accion(false);
        detalle.setText(fila == null ? "Selecciona una atención." : "Consultando detalle…");
        if (fila == null) return;
        consultar(() -> trabajos.detalle(fila.id()), () -> turno == revisionDetalle, t -> {
            visible = t;
            detalle.setText("#" + t.id() + " · " + t.placa() + " · " + formatearEstado(t.estado()) + "\n" + t.servicios()
                    + "\nIngreso " + fecha(t.ingreso()) + " · Estimada " + fecha(t.estimada())
                    + (t.finalizacion() == null ? "" : " · Finalizada " + fecha(t.finalizacion())));
            accion(t.puedeFinalizar(LocalDateTime.now(clock)));
        });
    }

    private <T> void consultar(Supplier<T> tarea, BooleanSupplier vigente, Consumer<T> mostrar) {
        var actor = sesion.getUsuarioActual();
        long version = Navigator.versionVista();
        CompletableFuture.supplyAsync(tarea).whenComplete((valor, error) -> Platform.runLater(() -> {
            if (!vigente.getAsBoolean() || vista.getScene() == null || version != Navigator.versionVista()
                    || sesion.getUsuarioActual() != actor) return;
            if (error == null) { mostrar.accept(valor); return; }
            ErroresSeguros.registrar("consulta-asincrona", error);
            invalidar();
            paginaActual.setText("Consulta no disponible");
            if (!Navigator.tratarAutorizacion(error)) alertas.error(vista.getScene().getWindow(), "Mis atenciones",
                    ErroresSeguros.mensaje(error, "No se pudo consultar la atención. Vuelve a refrescar."));
        }));
    }

    private void accion(boolean mostrar) {
        finalizar.setVisible(mostrar);
        finalizar.setManaged(mostrar);
    }

    @FXML private void finalizar() {
        var trabajo = visible;
        if (trabajo == null || procesando) return;
        procesando = true;
        finalizar.setDisable(true);
        var actor = sesion.getUsuarioActual();
        long version = Navigator.versionVista();
        boolean enviada = false;
        try {
            if (!alertas.confirmar(vista.getScene().getWindow(), "Finalizar atención",
                    "¿Finalizar la atención #" + trabajo.id() + "?")) return;
            if (vista.getScene() == null || trabajo != visible) return;
            CompletableFuture.runAsync(() -> trabajos.finalizar(trabajo, actor))
                    .whenComplete((resultado, fallo) -> Platform.runLater(() -> {
                        terminarAccion();
                        if (vista.getScene() == null || sesion.getUsuarioActual() != actor
                                || version != Navigator.versionVista()) return;
                        if (fallo != null) {
                            ErroresSeguros.registrar("finalizar-atencion-asinc", fallo);
                            invalidar();
                            if (!Navigator.tratarAutorizacion(fallo)) {
                                if (fallo.getCause() instanceof IllegalArgumentException e) advertir(ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
                                else alertas.error(vista.getScene().getWindow(), "Mis atenciones",
                                        "No se pudo confirmar la finalización. Revisa el estado actualizado.");
                            }
                        }
                        if (vista.getScene() != null) refrescar();
                    }));
            enviada = true;
        } finally {
            if (!enviada) terminarAccion();
        }
    }

    private void terminarAccion() {
        procesando = false;
        finalizar.setDisable(false);
    }

    private void advertir(String texto) {
        alertas.advertencia(vista.getScene().getWindow(), "Mis atenciones", texto);
    }
}
