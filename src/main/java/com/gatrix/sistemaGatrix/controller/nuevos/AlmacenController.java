package com.gatrix.sistemaGatrix.controller.nuevos;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.DialogManager;
import javafx.beans.property.SimpleIntegerProperty;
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

@Component
@RequiredArgsConstructor
public class AlmacenController {
    private final ProductoService productoService;

    @FXML private TextField buscar;
    @FXML private TableView<Producto> tabla;
    @FXML private TableColumn<Producto,String> colProducto,colCategoria,colCosto,colEstado;
    @FXML private TableColumn<Producto,Number> colStock,colMinimo;
    @FXML private Label mProductos,mBajo,mMovimientos,mCategorias;
    @FXML private Button btnEditar,btnHistorial;

    private final ObservableList<Producto> datos = FXCollections.observableArrayList();
    private FilteredList<Producto> filtrada;

    @FXML public void initialize(){
        colProducto.setCellValueFactory(
                d -> new SimpleStringProperty(d.getValue().getNombre()));
        colCategoria.setCellValueFactory(
                d -> new SimpleStringProperty(d.getValue().getCategoria()));
        colStock.setCellValueFactory(
                d -> new SimpleIntegerProperty(d.getValue().getStock()));
        colMinimo.setCellValueFactory(
                d -> new SimpleIntegerProperty(d.getValue().getMinimo()));
        colCosto.setCellValueFactory(
                d -> new SimpleStringProperty(String.format("S/ %.2f",d.getValue().getCosto())));
        colEstado.setCellValueFactory(
                d -> new SimpleStringProperty(
                        d.getValue().getStock() <= d.getValue().getMinimo()
                                ? "Stock bajo"
                                : "Disponible"
                ));

        filtrada = new FilteredList<>(datos, x -> true);
        tabla.setItems(filtrada);
        buscar.textProperty().addListener((o,a,b) -> {
            String q = b == null ? "" : b.toLowerCase();
            filtrada.setPredicate(p -> q.isBlank()
                    || p.getNombre().toLowerCase().contains(q)
                    || p.getCategoria().toLowerCase().contains(q));
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            btnEditar.setDisable(b == null);
            btnHistorial.setDisable(b == null);
        });

        actualizar();
    }

    public void actualizar(){
        datos.setAll(productoService.listarProductos());
        mProductos.setText(String.valueOf(datos.size()));
        mBajo.setText(String.valueOf(productoService.contarProductosBajoStock()));
        mMovimientos.setText(String.valueOf(productoService.contarMovimientos()));
        mCategorias.setText(String.valueOf(productoService.contarCategorias()));
        tabla.refresh();
    }

    @FXML private void nuevo(){
        DialogManager.show("/views/nuevas/formularios/producto-form.fxml",
                c -> {
            ProductoFormController x = (ProductoFormController)c;
            x.configure(null,this::actualizar);
        });
    }

    @FXML private void movimiento(){
        DialogManager.show("/views/nuevas/movimiento-inventario.fxml",
                c -> ((MovimientoInventarioController) c).configure(this::actualizar));
    }

    @FXML private void editar(){
        Producto p = tabla.getSelectionModel().getSelectedItem();

        if (p != null) {
            DialogManager.show("/views/nuevas/formularios/producto-form.fxml",
                    c -> {
                ProductoFormController x = (ProductoFormController) c;
                x.configure(p,this::actualizar);
            });
        }
    }

    @FXML private void historial(){
        Producto p = tabla.getSelectionModel().getSelectedItem();

        if (p != null) {
            DialogManager.show("/views/nuevas/historial-producto.fxml",
                    c -> ((HistorialProductoController) c).configure(p));
        }
    }

    @FXML private void filtros(){
        DialogManager.show("/views/nuevas/filtros.fxml",
                c -> ((FiltrosController) c).configure("Almacén"));
    }
}
