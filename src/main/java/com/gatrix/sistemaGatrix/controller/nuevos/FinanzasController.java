package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.entity.Pago;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.util.DialogManager;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class FinanzasController {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PagoService pagoService;

    @FXML private TableView<Pago> tabla;
    @FXML private TableColumn<Pago,String> colFecha,colConcepto,colCliente,colMetodo,colMonto,colEstado;
    @FXML private Label mIngresos,mPagos,mEgresos,mCaja;

    private final ObservableList<Pago> datos = FXCollections.observableArrayList();

    @FXML public void initialize(){
        colFecha.setCellValueFactory(
                d -> new SimpleStringProperty(d.getValue().getFechaHora().format(FECHA_HORA)));
        colConcepto.setCellValueFactory(
                d -> new SimpleStringProperty("Orden #" + d.getValue().getOrdenAtencion().getIdOrden()));
        colCliente.setCellValueFactory(
                d -> new SimpleStringProperty(
                        d.getValue().getOrdenAtencion().getCliente().getNombreRazon()
                ));
        colMetodo.setCellValueFactory(
                d -> new SimpleStringProperty(d.getValue().getMetodoPago().getNombre()));
        colMonto.setCellValueFactory(
                d -> new SimpleStringProperty(String.format("S/ %.2f",d.getValue().getMonto())));
        colEstado.setCellValueFactory(
                d -> new SimpleStringProperty(formatearEstado(d.getValue())));
        tabla.setItems(datos);

        actualizar();
    }

    @FXML private void pago(){
        DialogManager.show("/views/nuevas/formularios/pago-form.fxml",
                c -> ((PagoFormController)c).configure(this::actualizar));
    }

    @FXML private void cierre(){
        DialogManager.show("/views/nuevas/cierre-caja.fxml",
                c -> ((CierreCajaController)c).configure(pagoService.totalIngresos()));
    }

    @FXML private void filtros(){
        DialogManager.show("/views/nuevas/filtros.fxml",
                c -> ((FiltrosController)c).configure("Finanzas"));
    }

    public void actualizar(){
        datos.setAll(pagoService.listarPagos());

        BigDecimal total = pagoService.totalIngresos();
        mIngresos.setText(String.format("S/ %.2f",total));
        mPagos.setText(String.valueOf(datos.size()));
        mEgresos.setText("S/ 0.00");
        mCaja.setText(String.format("S/ %.2f",total));
    }

    private String formatearEstado(Pago pago) {
        return switch (pago.getEstadoPago()) {
            case PENDIENTE -> "Pendiente";
            case CONFIRMADO -> "Confirmado";
            case ANULADO -> "Anulado";
        };
    }
}
