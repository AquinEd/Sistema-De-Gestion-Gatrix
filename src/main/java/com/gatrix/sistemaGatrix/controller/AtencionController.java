package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.security.AccesoService;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.util.DialogManager;
import com.gatrix.sistemaGatrix.util.AlertManager;
import com.gatrix.sistemaGatrix.util.EntregaUrgencia;
import com.gatrix.sistemaGatrix.util.EntregaUrgenciaCalculator;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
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
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
@RequiredArgsConstructor
public class AtencionController {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final AccesoService accesoService;
    private final AtencionService atencionService;
    private final AlertManager alertManager;

    @FXML private TextField buscar;
    @FXML private TableView<OrdenAtencion> tabla;
    @FXML private TableColumn<OrdenAtencion,String> colCliente,colVehiculo,colServicio,colHora,colEstado;
    @FXML private TableColumn<OrdenAtencion, EntregaUrgencia> colEntrega;
    @FXML private Label mProgramadas,mClientes,mProceso,mCompletados;
    @FXML private Button btnEditar,btnFinalizar,btnEntregar;

    private final ObservableList<OrdenAtencion> datos = FXCollections.observableArrayList();
    private FilteredList<OrdenAtencion> filtrada;
    private final ObjectProperty<LocalDateTime> ahora = new SimpleObjectProperty<>(LocalDateTime.now());
    private final Timeline reloj = new Timeline(new KeyFrame(Duration.minutes(1),
            event -> ahora.set(LocalDateTime.now())));
    private Window ventanaObservada;
    private final ChangeListener<Boolean> visibilidad = (obs, anterior, visible) -> actualizarReloj();
    private final ChangeListener<Window> cambioVentana = (obs, anterior, nueva) -> observarVentana(nueva);
    private final ChangeListener<Scene> cambioEscena = (obs, anterior, nueva) -> {
        if (anterior != null) anterior.windowProperty().removeListener(cambioVentana);
        if (nueva != null) nueva.windowProperty().addListener(cambioVentana);
        observarVentana(nueva == null ? null : nueva.getWindow());
    };

    @FXML public void initialize(){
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
        configurarEntrega();
        reloj.setCycleCount(Timeline.INDEFINITE);
        tabla.sceneProperty().addListener(cambioEscena);

        filtrada = new FilteredList<>(datos, x -> true);
        tabla.setItems(filtrada);
        buscar.textProperty().addListener((o,a,b) -> filtrar(b));
        tabla.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> actualizarAcciones(b));

        actualizar();
    }

    private void filtrar(String q){
        String texto = q == null ? "" : q.toLowerCase();

        filtrada.setPredicate(orden -> texto.isBlank()
                || orden.getCliente().getNombreRazon().toLowerCase().contains(texto)
                || orden.getCliente().getNroDocumento().toLowerCase().contains(texto)
                || orden.getVehiculo().getPlaca().toLowerCase().contains(texto)
                || valor(orden.getCliente().getTelefono()).contains(texto));
    }

    public void actualizar(){
        ahora.set(LocalDateTime.now());
        datos.setAll(atencionService.listarOrdenes());
        actualizarMetricas();
        actualizarAcciones(tabla.getSelectionModel().getSelectedItem());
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
                etiqueta.setText(switch (urgencia) {
                    case ENTREGADA -> "Entregada";
                    case SIN_ESTIMACION -> "Sin estimación";
                    case RETRASADA -> "Retrasada";
                    case POR_VENCER -> "Por vencer";
                    case A_TIEMPO -> "A tiempo";
                });
                etiqueta.getStyleClass().add("entrega-" + urgencia.name().toLowerCase(java.util.Locale.ROOT));
                setGraphic(etiqueta);
            }
        });
    }

    private void observarVentana(Window nueva) {
        if (ventanaObservada != null) ventanaObservada.showingProperty().removeListener(visibilidad);
        ventanaObservada = nueva;
        if (nueva != null) nueva.showingProperty().addListener(visibilidad);
        actualizarReloj();
    }

    private void actualizarReloj() {
        reloj.stop();
        if (tabla.getScene() != null && ventanaObservada != null && ventanaObservada.isShowing()) {
            ahora.set(LocalDateTime.now());
            reloj.playFromStart();
        }
    }

    @PreDestroy
    public void cerrar() {
        reloj.stop();
        tabla.sceneProperty().removeListener(cambioEscena);
        if (tabla.getScene() != null) tabla.getScene().windowProperty().removeListener(cambioVentana);
        observarVentana(null);
    }

    public void actualizarMetricas(){
        mProgramadas.setText(
                String.valueOf(atencionService.contarOrdenesProgramadasHoy())
        );
        mClientes.setText(String.valueOf(atencionService.contarClientesAtendidosHoy()));
        mProceso.setText(String.valueOf(atencionService.contarServiciosEnProceso()));
        mCompletados.setText(String.valueOf(atencionService.contarCompletadosHoy()));
    }

    @FXML private void nuevaAtencion(){
        DialogManager.show("/views/formularios/atencion-form.fxml",
                c -> {
                    AtencionFormController x = (AtencionFormController) c;
                    x.configure(null, this::actualizar);
                });
    }

    @FXML private void editar(){
        OrdenAtencion orden = tabla.getSelectionModel().getSelectedItem();

        if (orden != null) {
            DialogManager.show("/views/formularios/atencion-form.fxml",
                    c -> {
                        AtencionFormController x = (AtencionFormController) c;
                        x.configure(orden, this::actualizar);
                    });
        }
    }

    @FXML private void finalizar(){
        OrdenAtencion orden = tabla.getSelectionModel().getSelectedItem();

        if (orden != null) {
            DialogManager.show("/views/finalizar-servicio.fxml",
                    c -> {
                        FinalizarServicioController x = (FinalizarServicioController) c;
                        x.configure(orden, this::actualizar);
                    });
        }
    }

    @FXML private void filtros(){
        DialogManager.show("/views/filtros.fxml",
                c -> ((FiltrosController) c).configure("Atención"));
    }

    @FXML private void entregar() {
        OrdenAtencion seleccionada = tabla.getSelectionModel().getSelectedItem();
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
            alertManager.advertencia(owner, "No se puede entregar el vehículo", e.getMessage());
            return;
        } catch (Exception e) {
            alertManager.error(owner, "No se pudo registrar la entrega",
                    "No se pudo confirmar la operación. Vuelve a cargar la orden antes de reintentar.");
            return;
        }
        try {
            OrdenAtencion actualizada = atencionService.listarOrdenes().stream()
                    .filter(orden -> seleccionada.getIdOrden().equals(orden.getIdOrden()))
                    .findFirst().orElseThrow();
            int indice = datos.indexOf(seleccionada);
            if (indice >= 0) datos.set(indice, actualizada);
            tabla.getSelectionModel().select(actualizada);
            actualizarAcciones(actualizada);
        } catch (Exception e) {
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
        btnFinalizar.setDisable(sinSeleccion || cerrada);
        btnEntregar.setDisable(sinSeleccion || orden.getEstado() != EstadoOrden.PAGADA
                || orden.getFechaHoraEntregaReal() != null);
    }

    private String formatearEstado(EstadoOrden estado) {
        if (estado == null) {
            return "";
        }

        return switch (estado) {
            case REGISTRADA -> "Registrada";
            case EN_PROCESO -> "En proceso";
            case FINALIZADA -> "Finalizada";
            case PAGADA -> "Pagada";
            case ENTREGADA -> "Entregada";
        };
    }

    private String valor(String texto) {
        return texto == null ? "" : texto;
    }
}
