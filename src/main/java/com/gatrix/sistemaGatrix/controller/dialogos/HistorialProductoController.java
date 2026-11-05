package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;

import com.gatrix.sistemaGatrix.model.entity.MovimientoInventario;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.scene.paint.Color;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.time.format.DateTimeFormatter;

@Component
@RequiredArgsConstructor
public class HistorialProductoController implements DialogController {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final ProductoService productoService;
    @FXML private Label titulo;
    @FXML private TableView<MovimientoInventario> tabla;
    @FXML private TableColumn<MovimientoInventario, String> colFecha, colTipo, colCantidad, colMotivo;
    private Stage stage;

    public void configure(Producto p) {
        titulo.setText("Historial · " + p.getNombre());
        colFecha.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFechaHora() == null ? "—"
                : c.getValue().getFechaHora().format(FECHA)));
        colTipo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTipo().name()));
        colCantidad.setCellValueFactory(c -> new SimpleStringProperty(String.valueOf(c.getValue().getCantidad())));
        colMotivo.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMotivo() == null
                ? "—" : c.getValue().getMotivo()));
        tabla.setItems(FXCollections.observableArrayList(productoService.listarMovimientos(p)));
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        colTipo.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String tipo, boolean vacia) {
                super.updateItem(tipo, vacia);
                if (vacia || tipo == null) {
                    setText(null);
                    setTextFill(Color.web("#40536d"));
                    return;
                }
                String valor = tipo.toUpperCase(java.util.Locale.ROOT);
                switch (valor) {
                    case "ENTRADA" -> { setText("↑ Entrada"); setTextFill(Color.web("#159c55")); }
                    case "SALIDA"  -> { setText("↓ Salida"); setTextFill(Color.web("#df5265")); }
                    default        -> { setText("↔ Ajuste"); setTextFill(Color.web("#367cc5")); }
                }
            }
        });
    }
    @FXML private void cerrar() { stage.close(); }
    @Override public void setDialogStage(Stage stage) { this.stage = stage; }
}
