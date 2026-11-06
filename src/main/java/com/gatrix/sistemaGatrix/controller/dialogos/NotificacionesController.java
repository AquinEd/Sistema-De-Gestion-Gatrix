package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.dialog.DialogController;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.kordamp.ikonli.javafx.FontIcon;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
public class NotificacionesController implements DialogController {

    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ProductoService productoService;
    private final AtencionService atencionService;

    @FXML private Label totalPendientes;
    @FXML private Label totalInventario;
    @FXML private Label totalAtencion;
    @FXML private Button btnTodas;
    @FXML private Button btnInventario;
    @FXML private Button btnAtencion;
    @FXML private VBox listaNotificaciones;
    @FXML private VBox estadoVacio;
    @FXML private ScrollPane scrollNotificaciones;

    private Stage stage;
    private final List<Alerta> alertas = new ArrayList<>();
    private Categoria filtro = null;

    private enum Categoria {
        INVENTARIO,
        ATENCION
    }

    private record Alerta(
            Categoria categoria,
            String titulo,
            String descripcion,
            String detalle,
            String fecha,
            boolean critica
    ) {
    }

    @FXML
    public void initialize() {
        cargarAlertas();
        actualizarTotales();
        mostrarTodas();
    }

    private void cargarAlertas() {
        alertas.clear();

        productoService.listarProductos().stream()
                .filter(producto -> producto.getStock() <= producto.getMinimo())
                .sorted(Comparator.comparingInt(Producto::getStock))
                .forEach(producto -> {
                    boolean agotado = producto.getStock() <= 0;
                    alertas.add(new Alerta(
                            Categoria.INVENTARIO,
                            agotado ? "Stock agotado: " + producto.getNombre()
                                    : "Stock bajo: " + producto.getNombre(),
                            "Quedan " + producto.getStock()
                                    + " unidades · Mínimo recomendado: " + producto.getMinimo(),
                            agotado ? "Almacén · Reposición urgente" : "Almacén · Reponer pronto",
                            "Actual",
                            agotado
                    ));
                });

        LocalDate hoy = LocalDate.now();
        LocalDate ultimoDia = hoy.plusDays(7);

        atencionService.listarOrdenes().stream()
                .filter(orden -> orden.getEstado() == EstadoOrden.REGISTRADA)
                .filter(orden -> orden.getFechaHoraIngreso() != null)
                .filter(orden -> {
                    LocalDate dia = orden.getFechaHoraIngreso().toLocalDate();
                    return !dia.isBefore(hoy) && !dia.isAfter(ultimoDia);
                })
                .sorted(Comparator.comparing(OrdenAtencion::getFechaHoraIngreso))
                .forEach(orden -> {
                    LocalDateTime fecha = orden.getFechaHoraIngreso();
                    String cliente = orden.getCliente() == null
                            ? "Cliente sin nombre"
                            : orden.getCliente().getNombreRazon();
                    String titulo = fecha.toLocalDate().equals(hoy)
                            ? "Atención programada para hoy"
                            : "Próxima atención programada";
                    alertas.add(new Alerta(
                            Categoria.ATENCION,
                            titulo,
                            "Orden " + orden.getIdOrden() + " · " + cliente,
                            "Atención · " + fecha.format(FECHA_HORA),
                            fecha.toLocalDate().equals(hoy) ? "Hoy" : "Próxima",
                            false
                    ));
                });
    }

    private void actualizarTotales() {
        long inventario = alertas.stream()
                .filter(alerta -> alerta.categoria() == Categoria.INVENTARIO)
                .count();
        long atencion = alertas.stream()
                .filter(alerta -> alerta.categoria() == Categoria.ATENCION)
                .count();

        totalPendientes.setText(contador(alertas.size()));
        totalInventario.setText(contador(inventario));
        totalAtencion.setText(contador(atencion));
    }

    private String contador(long cantidad) {
        return String.format("%02d", cantidad);
    }

    @FXML
    private void mostrarTodas() {
        filtro = null;
        renderizar();
    }

    @FXML
    private void mostrarInventario() {
        filtro = Categoria.INVENTARIO;
        renderizar();
    }

    @FXML
    private void mostrarAtencion() {
        filtro = Categoria.ATENCION;
        renderizar();
    }

    private void renderizar() {
        actualizarBotones();
        listaNotificaciones.getChildren().clear();
        for (Alerta alerta : alertas) {
            if (filtro == null || filtro == alerta.categoria()) {
                listaNotificaciones.getChildren().add(crearTarjeta(alerta));
            }
        }
        boolean vacia = listaNotificaciones.getChildren().isEmpty();
        estadoVacio.setManaged(vacia);
        estadoVacio.setVisible(vacia);
        scrollNotificaciones.setManaged(!vacia);
        scrollNotificaciones.setVisible(!vacia);
    }

    private void actualizarBotones() {
        marcarActivo(btnTodas, filtro == null);
        marcarActivo(btnInventario, filtro == Categoria.INVENTARIO);
        marcarActivo(btnAtencion, filtro == Categoria.ATENCION);
    }

    private void marcarActivo(Button boton, boolean activo) {
        boton.getStyleClass().remove("gx-filter-active");
        if (activo) {
            boton.getStyleClass().add("gx-filter-active");
        }
    }

    private HBox crearTarjeta(Alerta alerta) {
        HBox tarjeta = new HBox(11);
        tarjeta.setAlignment(Pos.TOP_LEFT);
        tarjeta.getStyleClass().addAll(
                "gx-alert-item",
                alerta.categoria() == Categoria.ATENCION ? "gx-alert-scheduled"
                        : alerta.critica() ? "gx-alert-critical" : "gx-alert-low"
        );

        HBox iconoCaja = new HBox();
        iconoCaja.setAlignment(Pos.CENTER);
        iconoCaja.getStyleClass().addAll(
                "gx-alert-icon-wrap",
                alerta.categoria() == Categoria.ATENCION ? "gx-alert-icon-scheduled"
                        : "gx-alert-icon-low"
        );

        FontIcon icono = new FontIcon(
                alerta.categoria() == Categoria.ATENCION ? "fas-calendar-alt"
                        : alerta.critica() ? "fas-exclamation-triangle" : "fas-box-open"
        );
        icono.getStyleClass().add(
                alerta.categoria() == Categoria.ATENCION ? "gx-alert-symbol-scheduled"
                        : "gx-alert-symbol-low"
        );
        iconoCaja.getChildren().add(icono);

        VBox informacion = new VBox(5);
        HBox.setHgrow(informacion, javafx.scene.layout.Priority.ALWAYS);
        Label titulo = new Label(alerta.titulo());
        titulo.setWrapText(true);
        titulo.getStyleClass().add("gx-alert-title");
        Label descripcion = new Label(alerta.descripcion());
        descripcion.setWrapText(true);
        descripcion.getStyleClass().add("gx-alert-description");
        Label detalle = new Label(alerta.detalle());
        detalle.setWrapText(true);
        detalle.getStyleClass().add("gx-alert-meta");
        informacion.getChildren().addAll(titulo, descripcion, detalle);

        Button abrirModulo = new Button(
                alerta.categoria() == Categoria.ATENCION ? "Ver atención" : "Ver producto"
        );
        abrirModulo.getStyleClass().add("gx-alert-link");
        abrirModulo.setOnAction(event -> abrirModulo(alerta.categoria()));
        informacion.getChildren().add(abrirModulo);

        Label fecha = new Label(alerta.fecha());
        fecha.getStyleClass().add("gx-alert-date");

        tarjeta.getChildren().addAll(iconoCaja, informacion, fecha);
        return tarjeta;
    }

    private void abrirModulo(Categoria categoria) {
        boolean abierto = Navigator.showModule(categoria == Categoria.ATENCION
                ? "/views/modulos/atencion.fxml"
                : "/views/modulos/almacen.fxml");
        if (abierto) stage.close();
    }

    @FXML
    private void cerrar() {
        stage.close();
    }

    @Override
    public void setDialogStage(Stage stage) {
        this.stage = stage;
    }
}
