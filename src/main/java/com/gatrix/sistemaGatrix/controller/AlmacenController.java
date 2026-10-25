
package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.DialogManager;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import lombok.RequiredArgsConstructor;

import org.kordamp.ikonli.javafx.FontIcon;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class AlmacenController {

    private final ProductoService productoService;
    private final JdbcTemplate jdbcTemplate;

    @FXML
    private TextField buscar;
    @FXML
    private TableView<Producto> tabla;

    @FXML
    private TableColumn<Producto, String> colProducto, colCategoria, colCosto, colEstado;

    @FXML
    private TableColumn<Producto, Number> colStock, colMinimo;

    @FXML
    private TableColumn<Producto, Producto> colAlerta;

    @FXML
    private Label mProductos, mBajo, mMovimientos, mCategorias;
    @FXML
    private Label cantidadAlertas;

    @FXML
    private Label detalleNombre, detalleCategoria, detalleProveedor;
    @FXML
    private Label detalleStock, detalleMinimo, detalleCosto;

    @FXML
    private VBox listaAlertas, listaMovimientos;
    @FXML
    private Button btnEditar, btnHistorial;

    private final ObservableList<Producto> datos = FXCollections.observableArrayList();

    private FilteredList<Producto> filtrada;

    private FilteredList<Producto> filtroAvanzado;

    private FiltrosAlmacenController.Criterios criteriosActivos = FiltrosAlmacenController.Criterios.todos();

    private enum Nivel {
        NORMAL, BAJO, CRITICO
    }

    private record MovimientoResumen(
            String producto,
            String tipo,
            int cantidad,
            LocalDateTime fecha) {
    }

    @FXML
    public void initialize() {

        colProducto.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNombre()));

        colCategoria.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCategoria()));

        colStock.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getStock()));

        colMinimo.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getMinimo()));

        colCosto.setCellValueFactory(c -> new SimpleStringProperty(
                String.format(
                        Locale.US,
                        "S/ %.2f",
                        c.getValue().getCosto())));

        colEstado.setCellValueFactory(c -> new SimpleStringProperty(estado(c.getValue())));

        // ICONOS SEGUN EL STOCK DE CADA PRODUCTO

        colAlerta.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));

        colAlerta.setCellFactory(c -> new TableCell<>() {

            @Override
            protected void updateItem(Producto p, boolean empty) {
                super.updateItem(p, empty);

                setAlignment(Pos.CENTER);
                setText(null);

                if (empty || p == null ||
                        nivel(p) == Nivel.NORMAL) {

                    setGraphic(null);
                    setTooltip(null);
                    return;
                }

                boolean critico = nivel(p) == Nivel.CRITICO;

                setGraphic(icono(
                        "fas-exclamation-triangle",
                        critico ? "#e34d5d" : "#e7a02a",
                        18));

                setTooltip(new Tooltip(
                        critico ? "Stock crítico" : "Stock bajo"));
            }
        });

        tabla.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY);

        filtrada = new FilteredList<>(datos, p -> true);

        filtroAvanzado = new FilteredList<>(
                filtrada,
                criteriosActivos::acepta);

        tabla.setItems(filtroAvanzado);

        buscar.textProperty().addListener(
                (obs, antes, despues) -> {

                    String texto = despues == null
                            ? ""
                            : despues.trim().toLowerCase(Locale.ROOT);

                    filtrada.setPredicate(p -> texto.isEmpty()
                            || p.getNombre()
                                    .toLowerCase(Locale.ROOT)
                                    .contains(texto)
                            || p.getCategoria()
                                    .toLowerCase(Locale.ROOT)
                                    .contains(texto));
                });

        tabla.getSelectionModel()
                .selectedItemProperty()
                .addListener((obs, anterior, elegido) -> {

                    btnEditar.setDisable(elegido == null);
                    btnHistorial.setDisable(elegido == null);

                    mostrarDetalle(elegido);
                });

        mostrarDetalle(null);
        actualizar();
    }

    // CLASIFICACION DEL STOCK

    private Nivel nivel(Producto p) {
        int stock = p.getStock();
        int minimo = p.getMinimo();

        if (stock == 0 ||
                (minimo > 0 && stock * 2L <= minimo)) {
            return Nivel.CRITICO;
        }

        if (stock <= minimo) {
            return Nivel.BAJO;
        }

        return Nivel.NORMAL;
    }

    private String estado(Producto p) {
        return switch (nivel(p)) {
            case NORMAL -> "Disponible";
            case BAJO -> "Stock bajo";
            case CRITICO -> "Crítico";
        };
    }

    private FontIcon icono(
            String literal,
            String color,
            int size) {
        FontIcon icon = new FontIcon(literal);
        icon.setIconColor(Color.web(color));
        icon.setIconSize(size);
        return icon;
    }

    // ACTUALIZACION DEL INVENTARIO

    public void actualizar() {

        Integer seleccionado = tabla.getSelectionModel().getSelectedItem() == null
                ? null
                : tabla.getSelectionModel()
                        .getSelectedItem().getIdProducto();

        datos.setAll(productoService.listarProductos());

        mProductos.setText(String.valueOf(datos.size()));

        mBajo.setText(String.valueOf(
                datos.stream()
                        .filter(p -> nivel(p) != Nivel.NORMAL)
                        .count()));

        mMovimientos.setText(String.valueOf(
                productoService.contarMovimientos()));

        mCategorias.setText(String.valueOf(
                productoService.contarCategorias()));

        mostrarAlertas();
        mostrarMovimientos();

        if (seleccionado != null) {
            datos.stream()
                    .filter(p -> seleccionado.equals(p.getIdProducto()))
                    .findFirst()
                    .ifPresent(tabla.getSelectionModel()::select);
        }

        tabla.refresh();
    }

    // TARJETAS DE ALERTAS DE STOCK

    private void mostrarAlertas() {

        listaAlertas.getChildren().clear();

        List<Producto> alertados = datos.stream()
                .filter(p -> nivel(p) != Nivel.NORMAL)
                .sorted(Comparator.comparingInt(
                        p -> nivel(p) == Nivel.CRITICO ? 0 : 1))
                .toList();

        cantidadAlertas.setText(
                String.valueOf(alertados.size()));

        if (alertados.isEmpty()) {
            listaAlertas.getChildren().add(
                    mensajeVacio(
                            "fas-check-circle",
                            "Sin alertas de stock",
                            "#20a567"));
            return;
        }

        for (Producto p : alertados.stream().limit(4).toList()) {

            boolean critico = nivel(p) == Nivel.CRITICO;

            String color = critico
                    ? "#e34d5d"
                    : "#e7a02a";

            StackPane insignia = new StackPane(
                    icono("fas-exclamation-triangle", color, 17));

            insignia.setMinSize(32, 32);
            insignia.setMaxSize(32, 32);

            insignia.setStyle(
                    "-fx-background-color: "
                            + (critico ? "#fff0f1" : "#fff7e9")
                            + "; -fx-background-radius: 10;");

            Label nombre = new Label(p.getNombre());
            nombre.setWrapText(true);
            nombre.setStyle(
                    "-fx-font-size: 11px;"
                            + "-fx-font-weight: bold;"
                            + "-fx-text-fill: #26384f;");

            Label subtitulo = new Label(
                    critico ? "Stock crítico" : "Stock bajo");

            subtitulo.setStyle(
                    "-fx-font-size: 10px;"
                            + "-fx-text-fill: " + color + ";");

            VBox texto = new VBox(2, nombre, subtitulo);
            HBox.setHgrow(texto, Priority.ALWAYS);

            Label cantidad = new Label(
                    p.getStock() + " unid.");

            cantidad.setStyle(
                    "-fx-font-size: 10px;"
                            + "-fx-font-weight: bold;"
                            + "-fx-text-fill: #475569;");

            HBox item = new HBox(
                    9, insignia, texto, cantidad);

            item.setAlignment(Pos.CENTER_LEFT);

            item.setStyle(
                    "-fx-background-color: #fafbfd;"
                            + "-fx-border-color: #edf1f6;"
                            + "-fx-border-radius: 11;"
                            + "-fx-background-radius: 11;"
                            + "-fx-padding: 9;");

            listaAlertas.getChildren().add(item);
        }

        if (alertados.size() > 4) {

            Label resto = new Label(
                    "+ " + (alertados.size() - 4)
                            + " productos más con alerta");

            resto.setStyle(
                    "-fx-font-size: 10px;"
                            + "-fx-text-fill: #6b85a7;");

            listaAlertas.getChildren().add(resto);
        }
    }

    // ULTIMOS MOVIMIENTOS DEL INVENTARIO

    private void mostrarMovimientos() {

        listaMovimientos.getChildren().clear();

        String sql = """
                SELECT p.nombre AS producto,
                       m.tipo,
                       m.cantidad,
                       m.fecha_hora
                FROM movimiento_inventario m
                JOIN producto p
                    ON p.id_producto = m.id_producto
                ORDER BY
                    m.fecha_hora DESC,
                    m.id_movimiento DESC
                LIMIT 4
                """;

        try {

            List<MovimientoResumen> recientes = jdbcTemplate.query(sql, (rs, fila) -> {

                Timestamp fecha = rs.getTimestamp("fecha_hora");

                return new MovimientoResumen(
                        rs.getString("producto"),
                        rs.getString("tipo"),
                        rs.getInt("cantidad"),
                        fecha == null
                                ? null
                                : fecha.toLocalDateTime());
            });

            if (recientes.isEmpty()) {
                listaMovimientos.getChildren().add(
                        mensajeVacio(
                                "fas-history",
                                "Sin movimientos registrados",
                                "#91a3b8"));
                return;
            }

            for (MovimientoResumen m : recientes) {

                boolean entrada = "ENTRADA".equalsIgnoreCase(m.tipo());

                boolean salida = "SALIDA".equalsIgnoreCase(m.tipo());

                String color = entrada
                        ? "#1eb461"
                        : salida ? "#e45765" : "#3989df";

                String fondo = entrada
                        ? "#eaf9ef"
                        : salida ? "#fff0f1" : "#ebf3ff";

                String figura = entrada
                        ? "fas-arrow-up"
                        : salida
                                ? "fas-arrow-down"
                                : "fas-exchange-alt";

                String titulo = entrada
                        ? "Entrada"
                        : salida ? "Salida" : "Ajuste";

                StackPane insignia = new StackPane(
                        icono(figura, color, 15));

                insignia.setMinSize(32, 32);
                insignia.setMaxSize(32, 32);

                insignia.setStyle(
                        "-fx-background-color: " + fondo
                                + "; -fx-background-radius: 16;");

                Label nombre = new Label(titulo);

                nombre.setStyle(
                        "-fx-font-size: 11px;"
                                + "-fx-font-weight: bold;"
                                + "-fx-text-fill: #26384f;");

                Label producto = new Label(m.producto());
                producto.setWrapText(true);

                producto.setStyle(
                        "-fx-font-size: 10px;"
                                + "-fx-text-fill: #8493a5;");

                VBox info = new VBox(2, nombre, producto);
                HBox.setHgrow(info, Priority.ALWAYS);

                String prefijo = entrada
                        ? "+"
                        : salida ? "−" : "=";

                Label cantidad = new Label(
                        prefijo + m.cantidad());

                cantidad.setStyle(
                        "-fx-font-size: 11px;"
                                + "-fx-font-weight: bold;"
                                + "-fx-text-fill: " + color + ";");

                String hora = "";

                if (m.fecha() != null) {
                    String patron = m.fecha().toLocalDate()
                            .equals(LocalDate.now())
                                    ? "HH:mm"
                                    : "dd/MM HH:mm";

                    hora = m.fecha().format(
                            DateTimeFormatter.ofPattern(patron));
                }

                Label tiempo = new Label(hora);

                tiempo.setStyle(
                        "-fx-font-size: 9px;"
                                + "-fx-text-fill: #97a4b3;");

                VBox derecha = new VBox(
                        4, cantidad, tiempo);

                derecha.setAlignment(Pos.CENTER_RIGHT);

                HBox item = new HBox(
                        9, insignia, info, derecha);

                item.setAlignment(Pos.CENTER_LEFT);

                item.setStyle(
                        "-fx-background-color: #fafbfd;"
                                + "-fx-border-color: #edf1f6;"
                                + "-fx-border-radius: 11;"
                                + "-fx-background-radius: 11;"
                                + "-fx-padding: 9;");

                listaMovimientos.getChildren().add(item);
            }

        } catch (Exception e) {

            System.err.println(
                    "No se pudieron consultar movimientos recientes: "
                            + e.getMessage());

            listaMovimientos.getChildren().add(
                    mensajeVacio(
                            "fas-exclamation-circle",
                            "No se pudieron cargar los movimientos",
                            "#e45765"));
        }
    }

    private HBox mensajeVacio(
            String nombreIcono,
            String mensaje,
            String color) {

        Label texto = new Label(mensaje);
        texto.setWrapText(true);

        texto.setStyle(
                "-fx-text-fill: #8493a6;"
                        + "-fx-font-size: 11px;");

        HBox box = new HBox(
                9,
                icono(nombreIcono, color, 19),
                texto);

        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-padding: 15 4 15 4;");

        return box;
    }

    // DETALLE DEL PRODUCTO SELECCIONADO

    private void mostrarDetalle(Producto p) {

        detalleNombre.setText(
                p == null ? "Selecciona un producto" : p.getNombre());

        detalleCategoria.setText(
                p == null ? "—" : p.getCategoria());

        detalleProveedor.setText(
                p == null
                        ? "—"
                        : p.getProveedor() == null
                                || p.getProveedor().isBlank()
                                        ? "Sin proveedor"
                                        : p.getProveedor());

        detalleStock.setText(
                p == null ? "—" : String.valueOf(p.getStock()));

        detalleMinimo.setText(
                p == null ? "—" : String.valueOf(p.getMinimo()));

        detalleCosto.setText(
                p == null
                        ? "—"
                        : String.format(
                                Locale.US,
                                "S/ %.2f",
                                p.getCosto()));
    }

    // ACCIONES ORIGINALES DEL MODULO

    @FXML
    private void nuevo() {

        DialogManager.show(
                "/views/formularios/producto-form.fxml",
                c -> {

                    ProductoFormController x = (ProductoFormController) c;

                    x.configure(null, this::actualizar);
                });
    }

    @FXML
    private void movimiento() {

        DialogManager.show(
                "/views/movimiento-inventario.fxml",
                c -> ((MovimientoInventarioController) c)
                        .configure(this::actualizar));
    }

    @FXML
    private void editar() {

        Producto p = tabla.getSelectionModel().getSelectedItem();

        if (p != null) {

            DialogManager.show(
                    "/views/formularios/producto-form.fxml",
                    c -> {

                        ProductoFormController x = (ProductoFormController) c;

                        x.configure(p, this::actualizar);
                    });
        }
    }

    @FXML
    private void historial() {

        Producto p = tabla.getSelectionModel().getSelectedItem();

        if (p != null) {

            DialogManager.show(
                    "/views/historial-producto.fxml",
                    c -> ((HistorialProductoController) c)
                            .configure(p));
        }
    }

    @FXML
    private void filtros() {

        DialogManager.show(
                "/views/filtros-almacen.fxml",
                c -> {

                    FiltrosAlmacenController controlador = (FiltrosAlmacenController) c;

                    controlador.configure(
                            datos,
                            criteriosActivos,
                            nuevosCriterios -> {

                                criteriosActivos = nuevosCriterios;

                                filtroAvanzado.setPredicate(
                                        criteriosActivos::acepta);

                                tabla.refresh();
                            });
                });
    }

}
