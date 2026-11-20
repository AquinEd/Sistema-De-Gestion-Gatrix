package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.concurrent.FxRequest;
import com.gatrix.sistemaGatrix.util.WindowUtil;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;

import com.gatrix.sistemaGatrix.util.navigation.DestinoNotificacion;
import com.gatrix.sistemaGatrix.controller.dialogos.HistorialProductoController;
import com.gatrix.sistemaGatrix.controller.formularios.MovimientoInventarioController;
import com.gatrix.sistemaGatrix.controller.formularios.ProductoFormController;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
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

/** Vista y comportamiento de Almacén; no altera servicios ni permisos globales. */
@Component
@org.springframework.context.annotation.Scope("prototype")
@RequiredArgsConstructor
public class AlmacenController implements DestinoNotificacion {
    private final ProductoService productoService;
    private final JdbcTemplate jdbcTemplate;
    private final FxExecutor executor;
    private final AlertManager alertManager;
    private FxRequest consulta;
    private Integer avisoPendiente;

    @FXML private ScrollPane scrollAlmacen;
    @FXML private ScrollPane scrollAlertas, scrollMovimientos;
    @FXML private FlowPane contenidoAdaptable;
    @FXML private VBox columnaIzquierda, columnaDerecha;
    @FXML private BorderPane encabezado;
    @FXML private VBox tituloAlmacen;
    @FXML private HBox accionesAlmacen;
    @FXML private FiltrosAlmacenController panelFiltrosController;
    private TextField buscar;
    @FXML private TableView<Producto> tabla;
    @FXML private TableColumn<Producto, String> colProducto, colCategoria, colCosto, colEstado;
    @FXML private TableColumn<Producto, Number> colStock, colMinimo;
    @FXML private TableColumn<Producto, Producto> colAlerta;
    @FXML private Label mProductos, mBajo, mMovimientos, mCategorias, cantidadAlertas;
    @FXML private Label detalleNombre, detalleCategoria, detalleProveedor, detalleStock, detalleMinimo, detalleCosto;
    @FXML private VBox listaAlertas, listaMovimientos;
    @FXML private Button btnEditar, btnHistorial;

    private final ObservableList<Producto> datos = FXCollections.observableArrayList();
    private FilteredList<Producto> filtroBusqueda;
    private FilteredList<Producto> filtroAvanzado;
    private FiltrosAlmacenController.Criterios criterios = FiltrosAlmacenController.Criterios.todos();

    private enum Nivel { NORMAL, BAJO, CRITICO }
    private record Movimiento(String producto, String tipo, int cantidad, LocalDateTime fecha) {}

    @FXML
    public void initialize() {
        consulta = new FxRequest(executor);
        WindowUtil.onDiscard(scrollAlmacen, consulta::close);
        buscar = panelFiltrosController.getBusqueda();
        panelFiltrosController.configurarAcciones(this::limpiarFiltros, this::refrescar);
        colProducto.setCellValueFactory(c -> new SimpleStringProperty(texto(c.getValue().getNombre())));
        colCategoria.setCellValueFactory(c -> new SimpleStringProperty(texto(c.getValue().getCategoria())));
        colStock.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getStock()));
        colMinimo.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getMinimo()));
        colCosto.setCellValueFactory(c -> new SimpleStringProperty(soles(c.getValue())));
        colEstado.setCellValueFactory(c -> new SimpleStringProperty(estado(c.getValue())));

        colAlerta.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        colAlerta.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Producto p, boolean empty) {
                super.updateItem(p, empty);
                setAlignment(Pos.CENTER);
                setText(null);
                setGraphic(null);
                setTooltip(null);
                if (empty || p == null || nivel(p) == Nivel.NORMAL) return;
                boolean critico = nivel(p) == Nivel.CRITICO;
                setGraphic(icono("fas-exclamation-triangle", critico ? "#df5265" : "#e5a12c", 17));
                setTooltip(new Tooltip(critico ? "Stock crítico" : "Stock bajo"));
            }
        });

        filtroBusqueda = new FilteredList<>(datos, p -> true);
        filtroAvanzado = new FilteredList<>(filtroBusqueda, criterios::acepta);
        SortedList<Producto> ordenados = new SortedList<>(filtroAvanzado);
        ordenados.comparatorProperty().bind(tabla.comparatorProperty());
        tabla.setItems(ordenados);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        buscar.textProperty().addListener((obs, antes, despues) -> {
            String q = despues == null ? "" : despues.strip().toLowerCase(Locale.ROOT);
            filtroBusqueda.setPredicate(p -> q.isBlank()
                    || texto(p.getNombre()).toLowerCase(Locale.ROOT).contains(q)
                    || texto(p.getCategoria()).toLowerCase(Locale.ROOT).contains(q));
        });
        tabla.getSelectionModel().selectedItemProperty().addListener((obs, previo, actual) -> {
            btnEditar.setDisable(actual == null);
            btnHistorial.setDisable(actual == null);
            mostrarDetalle(actual);
        });
        btnEditar.setDisable(true);
        btnHistorial.setDisable(true);
        mostrarDetalle(null);

        panelFiltrosController.configure(datos, criterios, nuevos -> {
            criterios = nuevos;
            filtroAvanzado.setPredicate(p -> criterios != null && criterios.acepta(p));
        });
        contenidoAdaptable.layoutYProperty().addListener((o, a, b) -> ajustarAlmacen(
                scrollAlmacen.getViewportBounds().getWidth(), scrollAlmacen.getViewportBounds().getHeight()));

        // Se calcula con el ancho/alto del área visible, no con tamaños de pantalla fijos.
        scrollAlmacen.viewportBoundsProperty().addListener((obs, anterior, nuevo) ->
                ajustarAlmacen(nuevo.getWidth(), nuevo.getHeight()));
        actualizar();
    }

    private void ajustarAlmacen(double ancho, double alto) {
        if (ancho < 1 || alto < 1) return;
        // El VBox de la página tiene 20 px de padding a ambos lados.
        // El diseño pasa a una sola columna antes de comprimir la tabla.
        final double espacio = Math.max(0, ancho - 40);
        if (espacio < 760 && encabezado.getTop() == null) {
            encabezado.setLeft(null); encabezado.setRight(null);
            encabezado.setTop(tituloAlmacen); encabezado.setBottom(accionesAlmacen);
            BorderPane.setMargin(accionesAlmacen, new javafx.geometry.Insets(10, 0, 0, 0));
        } else if (espacio >= 760 && encabezado.getLeft() == null) {
            encabezado.setTop(null); encabezado.setBottom(null);
            BorderPane.setMargin(accionesAlmacen, javafx.geometry.Insets.EMPTY);
            encabezado.setLeft(tituloAlmacen); encabezado.setRight(accionesAlmacen);
        }
        final double lateral = 282;
        final double separacion = 13;
        final boolean dosColumnas = espacio >= 835;
        final double anchoInventario = dosColumnas ? espacio - lateral - separacion : espacio;

        contenidoAdaptable.setPrefWidth(espacio);
        contenidoAdaptable.setMaxWidth(espacio);
        contenidoAdaptable.setPrefWrapLength(espacio);
        columnaIzquierda.setPrefWidth(anchoInventario);
        columnaIzquierda.setMaxWidth(anchoInventario);
        columnaDerecha.setPrefWidth(dosColumnas ? lateral : espacio);
        columnaDerecha.setMaxWidth(dosColumnas ? lateral : espacio);
        // Las listas cortas no reservan el espacio de una lista llena.
        double anchoLista = Math.max(1, columnaDerecha.getPrefWidth() - 28);
        scrollAlertas.setPrefViewportHeight(Math.min(180, Math.max(55, listaAlertas.prefHeight(anchoLista))));
        scrollMovimientos.setPrefViewportHeight(Math.min(168, Math.max(55, listaMovimientos.prefHeight(anchoLista))));

        // La altura toma tanto el viewport como los paneles derechos como referencia.
        // Así no queda un gran vacío bajo el inventario en ventanas altas.
        double alturaPaneles = dosColumnas ? columnaDerecha.prefHeight(-1) : 0;
        double cabecera = contenidoAdaptable.getLayoutY();
        double alturaFija = columnaIzquierda.prefHeight(anchoInventario) - tabla.prefHeight(-1);
        double alturaTabla = Math.max(235, Math.max(alto - cabecera - 22, alturaPaneles) - alturaFija);
        tabla.setPrefHeight(alturaTabla);

        // En pantallas angostas se ocultan únicamente columnas secundarias:
        // los valores siguen disponibles en el panel Detalle del Producto.
        colCosto.setVisible(anchoInventario >= 730);
        colMinimo.setVisible(anchoInventario >= 650);
        colCategoria.setVisible(anchoInventario >= 500);
        colEstado.setVisible(anchoInventario >= 425);
    }

    private static String texto(String v) { return v == null ? "" : v; }
    private static String soles(Producto p) { return p.getCosto() == null ? "—" : "S/ " + p.getCosto().setScale(2, java.math.RoundingMode.HALF_UP); }
    private Nivel nivel(Producto p) {
        int stock = p.getStock(), minimo = p.getMinimo();
        if (stock == 0 || (minimo > 0 && stock * 2L <= minimo)) return Nivel.CRITICO;
        if (stock <= minimo) return Nivel.BAJO;
        return Nivel.NORMAL;
    }
    private String estado(Producto p) {
        return switch (nivel(p)) { case NORMAL -> "Disponible"; case BAJO -> "Stock bajo"; case CRITICO -> "Crítico"; };
    }
    private FontIcon icono(String literal, String color, int size) {
        FontIcon icono = new FontIcon(literal);
        icono.setIconColor(Color.web(color));
        icono.setIconSize(size);
        return icono;
    }

    public void actualizar() {
        mProductos.setText("…");
        var servicio = productoService;
        var jdbc = jdbcTemplate;
        consulta.read(() -> consultarDatos(servicio, jdbc),
                this::presentar, e -> {
                    avisoPendiente = null;
                    if (Navigator.tratarAutorizacion(e)) {
                        limpiarDatos();
                        return;
                    }
                    mProductos.setText("—");
                    alertManager.error(Navigator.stage(),
                            "Error de inventario", ErroresSeguros.mensaje(e, "No se pudo actualizar Almacén. Vuelve a intentarlo."));
                });
    }

    private record Datos(List<Producto> productos, long movimientos, List<Movimiento> recientes, RuntimeException errorMovimientos) {}

    private static Datos consultarDatos(ProductoService servicio, JdbcTemplate jdbc) {
        var productos = servicio.listarProductos();
        long movimientos = servicio.contarMovimientos();
        try { return new Datos(productos, movimientos, leerMovimientos(jdbc), null); }
        catch (RuntimeException e) { return new Datos(productos, movimientos, List.of(), e); }
    }

    private void limpiarDatos() {
        datos.clear(); tabla.getSelectionModel().clearSelection(); mostrarDetalle(null);
        for (Label indicador : List.of(mProductos, mBajo, mMovimientos, mCategorias, cantidadAlertas)) indicador.setText("—");
        listaMovimientos.getChildren().clear(); listaAlertas.getChildren().clear();
    }

    private void presentar(Datos resultado) {
        if (resultado.errorMovimientos() != null && Navigator.tratarAutorizacion(resultado.errorMovimientos())) {
            avisoPendiente = null; limpiarDatos(); return;
        }
        Integer seleccion = tabla.getSelectionModel().getSelectedItem() == null ? null
                : tabla.getSelectionModel().getSelectedItem().getIdProducto();
        datos.setAll(resultado.productos());
        mProductos.setText(String.valueOf(datos.size()));
        mBajo.setText(String.valueOf(datos.stream().filter(p -> nivel(p) != Nivel.NORMAL).count()));
        mMovimientos.setText(String.valueOf(resultado.movimientos()));
        mCategorias.setText(String.valueOf(datos.stream().map(Producto::getCategoria)
                .filter(c -> c != null && !c.isBlank()).distinct().count()));
        panelFiltrosController.actualizarOpciones(datos);
        actualizarAlertas();
        if (resultado.errorMovimientos() == null) actualizarMovimientos(resultado.recientes());
        else {
            ErroresSeguros.registrar("movimientos-recientes", resultado.errorMovimientos());
            listaMovimientos.getChildren().setAll(mensajeVacio("fas-exclamation-circle", "No se pudieron cargar movimientos", "#df5265"));
        }
        tabla.getSelectionModel().clearSelection();
        if (seleccion != null) datos.stream()
                .filter(p -> seleccion.equals(p.getIdProducto()) && criterios != null && criterios.acepta(p) && filtroBusqueda.getPredicate().test(p))
                .findFirst().ifPresent(tabla.getSelectionModel()::select);
        tabla.refresh();
        if (avisoPendiente != null) {
            Integer id = avisoPendiente;
            avisoPendiente = null;
            if (!seleccionarProductoAvisado(id))
                alertManager.advertencia(Navigator.stage(),
                        "Aviso actualizado", "El registro ya no está disponible para este aviso.");
        }
        if (tabla.getScene() != null) Navigator.actualizarIndicadorAvisos();
    }

    private void actualizarAlertas() {
        listaAlertas.getChildren().clear();
        List<Producto> alertados = datos.stream()
                .filter(p -> nivel(p) != Nivel.NORMAL)
                .sorted(Comparator.<Producto>comparingInt(p -> nivel(p) == Nivel.CRITICO ? 0 : 1)
                        .thenComparing(p -> texto(p.getNombre()), String.CASE_INSENSITIVE_ORDER))
                .toList();
        cantidadAlertas.setText(String.valueOf(alertados.size()));
        if (alertados.isEmpty()) {
            listaAlertas.getChildren().add(mensajeVacio("fas-check-circle", "Sin alertas de stock", "#24aa66"));
            return;
        }
        for (Producto p : alertados) {
            boolean critico = nivel(p) == Nivel.CRITICO;
            String color = critico ? "#df5265" : "#d9a02c";
            StackPane insignia = new StackPane(icono("fas-exclamation-triangle", color, 16));
            insignia.setMinSize(31, 31);
            insignia.setMaxSize(31, 31);
            insignia.setStyle("-fx-background-color: " + (critico ? "#fff0f2" : "#fff7e8") + "; -fx-background-radius: 9;");
            Label nombre = label(texto(p.getNombre()), 11, "#263950", true);
            nombre.setWrapText(true);
            Label estado = label(critico ? "Stock crítico" : "Stock bajo", 10, color, false);
            VBox contenido = new VBox(2, nombre, estado);
            HBox.setHgrow(contenido, Priority.ALWAYS);
            Label unidades = label(p.getStock() + " unid.", 10, "#526275", true);
            HBox tarjeta = new HBox(8, insignia, contenido, unidades);
            tarjeta.setAlignment(Pos.CENTER_LEFT);
            tarjeta.setStyle("-fx-background-color: #fafbfd; -fx-background-radius: 10; -fx-border-radius: 10; -fx-border-color: #eaf0f6; -fx-padding: 8;");
            listaAlertas.getChildren().add(tarjeta);
        }
    }

    private static List<Movimiento> leerMovimientos(JdbcTemplate jdbc) {
        // Consulta de lectura: no altera datos, limita a los cuatro más recientes.
        String sql = "SELECT p.nombre AS producto, m.tipo, m.cantidad, m.fecha_hora " +
                "FROM movimiento_inventario m JOIN producto p ON p.id_producto=m.id_producto " +
                "ORDER BY m.fecha_hora DESC, m.id_movimiento DESC LIMIT 4";
        return jdbc.query(sql, (rs, i) -> {
                Timestamp timestamp = rs.getTimestamp("fecha_hora");
                return new Movimiento(rs.getString("producto"), rs.getString("tipo"),
                        rs.getInt("cantidad"), timestamp == null ? null : timestamp.toLocalDateTime());
        });
    }

    private void actualizarMovimientos(List<Movimiento> movimientos) {
        listaMovimientos.getChildren().clear();
            if (movimientos.isEmpty()) {
                listaMovimientos.getChildren().add(mensajeVacio("fas-history", "Sin movimientos registrados", "#8ea4bb"));
                return;
            }
            for (Movimiento mov : movimientos) {
                boolean entrada = "ENTRADA".equalsIgnoreCase(mov.tipo());
                boolean salida = "SALIDA".equalsIgnoreCase(mov.tipo());
                String color = entrada ? "#23aa66" : salida ? "#e05462" : "#3b8dde";
                String titulo = entrada ? "Entrada" : salida ? "Salida" : "Ajuste";
                String fondo = entrada ? "#ebf8f0" : salida ? "#fff0f2" : "#eaf4ff";
                String figura = entrada ? "fas-arrow-up" : salida ? "fas-arrow-down" : "fas-exchange-alt";
                StackPane insignia = new StackPane(icono(figura, color, 15));
                insignia.setMinSize(31,31); insignia.setMaxSize(31,31);
                insignia.setStyle("-fx-background-color: " + fondo + "; -fx-background-radius: 12;");
                Label nombre = label(titulo, 11, "#263950", true);
                Label producto = label(texto(mov.producto()), 10, "#8493a5", false);
                producto.setWrapText(true);
                VBox contenido = new VBox(2, nombre, producto);
                HBox.setHgrow(contenido, Priority.ALWAYS);
                String prefijo = entrada ? "+" : salida ? "−" : "=";
                Label cantidad = label(prefijo + mov.cantidad(), 11, color, true);
                String fecha = mov.fecha() == null ? "" : mov.fecha().format(
                        DateTimeFormatter.ofPattern(mov.fecha().toLocalDate().equals(LocalDate.now()) ? "HH:mm" : "dd/MM HH:mm"));
                Label tiempo = label(fecha, 9, "#93a2b4", false);
                VBox lateral = new VBox(4, cantidad, tiempo);
                lateral.setAlignment(Pos.CENTER_RIGHT);
                HBox tarjeta = new HBox(8, insignia, contenido, lateral);
                tarjeta.setAlignment(Pos.CENTER_LEFT);
                tarjeta.setStyle("-fx-background-color: #fafbfd; -fx-background-radius: 10; -fx-border-radius: 10; -fx-border-color: #eaf0f6; -fx-padding: 8;");
                listaMovimientos.getChildren().add(tarjeta);
            }
    }

    private HBox mensajeVacio(String figura, String mensaje, String color) {
        HBox caja = new HBox(9, icono(figura, color, 18), label(mensaje, 11, "#8493a6", false));
        caja.setAlignment(Pos.CENTER_LEFT);
        caja.setStyle("-fx-padding: 14 4;");
        return caja;
    }
    private static Label label(String contenido, int size, String color, boolean negrita) {
        Label l = new Label(contenido);
        l.setStyle("-fx-font-size: " + size + "px; -fx-text-fill: " + color + ";" +
                (negrita ? " -fx-font-weight: bold;" : ""));
        return l;
    }
    private void mostrarDetalle(Producto p) {
        detalleNombre.setText(p == null ? "Selecciona un producto" : texto(p.getNombre()));
        detalleCategoria.setText(p == null ? "—" : texto(p.getCategoria()));
        detalleProveedor.setText(p == null || p.getProveedor() == null || p.getProveedor().isBlank()
                ? "-" : p.getProveedor());
        detalleStock.setText(p == null ? "—" : String.valueOf(p.getStock()));
        detalleMinimo.setText(p == null ? "—" : String.valueOf(p.getMinimo()));
        detalleCosto.setText(p == null ? "—" : soles(p));
    }

    @FXML private void nuevo() {
        DialogManager.show("/views/formularios/producto-form.fxml", c ->
                ((ProductoFormController) c).configure(null, this::actualizar));
    }
    @FXML private void editar() {
        Producto p = tabla.getSelectionModel().getSelectedItem();
        if (p != null) DialogManager.show("/views/formularios/producto-form.fxml", c ->
                ((ProductoFormController) c).configure(p, this::actualizar));
    }
    @FXML private void movimiento() {
        DialogManager.show("/views/formularios/movimiento-inventario.fxml", c ->
                ((MovimientoInventarioController) c).configure(this::actualizar));
    }
    @FXML private void historial() {
        Producto p = tabla.getSelectionModel().getSelectedItem();
        if (p != null) DialogManager.show("/views/dialogos/historial-producto.fxml", c ->
                ((HistorialProductoController) c).configure(p));
    }
    @Override
    public boolean seleccionarAviso(Integer id) {
        if (consulta.isBusy()) {
            avisoPendiente = id;
            return true;
        }
        return seleccionarProductoAvisado(id);
    }

    private boolean seleccionarProductoAvisado(Integer id) {
        tabla.getSelectionModel().clearSelection();
        var producto = datos.stream().filter(p -> id.equals(p.getIdProducto()) && p.getStock() <= p.getMinimo())
                .findFirst().orElse(null);
        if (producto == null) return false;
        if (!tabla.getItems().contains(producto)) limpiarFiltros();
        int indice = tabla.getItems().indexOf(producto);
        if (indice < 0) return false;
        tabla.getSelectionModel().select(indice);
        tabla.scrollTo(indice);
        return true;
    }

    @FXML private void limpiarFiltros() {
        buscar.clear();
        panelFiltrosController.limpiar();
    }

    @FXML private void refrescar() {
        if (!panelFiltrosController.esValido()) return;
        try { actualizar(); }
        catch (RuntimeException e) {
            if (!Navigator.tratarAutorizacion(e))
                alertManager.error(Navigator.stage(),
                        "Error de inventario", ErroresSeguros.mensaje(e, "No se pudo actualizar Almacén. Vuelve a intentarlo."));
        }
    }
}
