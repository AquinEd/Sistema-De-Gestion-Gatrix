package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.entity.MovimientoInventario;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class HistorialProductoController implements DialogController {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ProductoService productoService;

    @FXML private Label titulo;
    @FXML private TableView<MovimientoInventario> tabla;
    @FXML private TableColumn<MovimientoInventario,String> colFecha,colTipo,colCantidad,colMotivo;

    private Stage stage;

    public void configure(Producto p){
        titulo.setText("Historial · " + p.getNombre());
        colFecha.setCellValueFactory(
                d -> new SimpleStringProperty(d.getValue().getFechaHora().format(FECHA_HORA)));
        colTipo.setCellValueFactory(
                d -> new SimpleStringProperty(
                        d.getValue().getTipo().name()
                ));
        colCantidad.setCellValueFactory(
                d -> new SimpleStringProperty(String.valueOf(d.getValue().getCantidad())));
        colMotivo.setCellValueFactory(
                d -> new SimpleStringProperty(
                        d.getValue().getMotivo() == null ? "" : d.getValue().getMotivo()
                ));
        tabla.setItems(FXCollections.observableArrayList(productoService.listarMovimientos(p)));
    }

    @FXML private void cerrar(){
        stage.close();
    }

    public void setDialogStage(Stage s){
        stage = s;
    }
}
