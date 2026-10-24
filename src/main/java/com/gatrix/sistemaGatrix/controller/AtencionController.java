package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.util.DialogManager;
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
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AtencionController {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final AtencionService atencionService;

    @FXML private TextField buscar;
    @FXML private TableView<OrdenAtencion> tabla;
    @FXML private TableColumn<OrdenAtencion,String> colCliente,colVehiculo,colServicio,colHora,colEstado;
    @FXML private Label mProgramadas,mClientes,mProceso,mCompletados;
    @FXML private Button btnEditar,btnFinalizar;

    private final ObservableList<OrdenAtencion> datos = FXCollections.observableArrayList();
    private FilteredList<OrdenAtencion> filtrada;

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
        datos.setAll(atencionService.listarOrdenes());
        actualizarMetricas();
        actualizarAcciones(tabla.getSelectionModel().getSelectedItem());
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

    private void actualizarAcciones(OrdenAtencion orden) {
        boolean sinSeleccion = orden == null;
        boolean cerrada = !sinSeleccion && (
                orden.getEstado() == EstadoOrden.FINALIZADA
                        || orden.getEstado() == EstadoOrden.PAGADA
                        || orden.getEstado() == EstadoOrden.ENTREGADA
        );

        btnEditar.setDisable(sinSeleccion || cerrada);
        btnFinalizar.setDisable(sinSeleccion || cerrada);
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
