package com.gatrix.sistemaGatrix.controller.dialogos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import java.util.function.Consumer;
import org.springframework.context.annotation.Scope;
import com.gatrix.sistemaGatrix.util.dialog.DialogController;

import com.gatrix.sistemaGatrix.model.service.NotificacionesService;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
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
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Scope("prototype")
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificacionesController implements DialogController {

    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final NotificacionesService notificacionesService;
    private final AlertManager alertManager;

    @FXML private Label totalPendientes;
    @FXML private Label totalInventario;
    @FXML private Label totalAtencion;
    @FXML private Button btnTodas;
    @FXML private Button btnInventario;
    @FXML private Button btnAtencion;
    @FXML private VBox listaNotificaciones;
    @FXML private VBox estadoVacio;
    @FXML private ScrollPane scrollNotificaciones;

    private Consumer<Boolean> indicador = valor -> {};
    public void alActualizar(Consumer<Boolean> observador) {
        indicador = observador;
        indicador.accept(!alertas.isEmpty());
    }

    private Stage stage;
    private final List<Alerta> alertas = new ArrayList<>();
    private Categoria filtro = null;
    private Set<Modulo> modulos = Set.of();

    private enum Categoria {
        INVENTARIO,
        ATENCION
    }

    private record Alerta(
            Categoria categoria,
            Integer id,
            String titulo,
            String descripcion,
            String detalle,
            String fecha,
            boolean critica
    ) {
    }

    @FXML
    public void initialize() {
        actualizar();
    }

    @FXML public void actualizar() {
        cargar(filtro);
    }

    private boolean cargar(Categoria solicitada) {
        alertas.clear();
        modulos = Set.of();
        try {
            var resumen = notificacionesService.consultar();
            modulos = resumen.modulos();
            cargarAlertas(resumen);
            filtro = solicitada != null && permite(solicitada) ? solicitada : null;
            actualizarTotales();
            configurarVisibilidad(true);
            renderizar();
            indicador.accept(!alertas.isEmpty());
            return true;
        } catch (AccesoDenegadoException e) {
            limpiarDatos();
            if (Navigator.tratarAutorizacion(e)) return false;
            alertManager.advertencia(Navigator.stage(), "Acceso restringido", ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
        } catch (RuntimeException e) {
            limpiarDatos();
            if (Navigator.tratarAutorizacion(e)) return false;
            ErroresSeguros.registrar("No se pudieron consultar las notificaciones", e);
            alertManager.error(Navigator.stage(), "No se pudieron actualizar las notificaciones",
                    ErroresSeguros.mensaje(e, "No fue posible consultar los avisos. Inténtalo de nuevo."));
        }
        return false;
    }

    private void cargarAlertas(NotificacionesService.Resumen resumen) {
        resumen.inventario().forEach(producto -> {
                    boolean agotado = producto.getStock() <= 0;
                    alertas.add(new Alerta(
                            Categoria.INVENTARIO, producto.getIdProducto(),
                            agotado ? "Stock agotado: " + producto.getNombre()
                                    : "Stock bajo: " + producto.getNombre(),
                            "Quedan " + producto.getStock()
                                    + " unidades · Mínimo recomendado: " + producto.getMinimo(),
                            agotado ? "Almacén · Reposición urgente" : "Almacén · Reponer pronto",
                            "Actual",
                            agotado
                    ));
                });

        LocalDate hoy = resumen.hoy();

        resumen.atencion().forEach(orden -> {
                    LocalDateTime fecha = orden.getFechaHoraIngreso();
                    String cliente = orden.getNombreCliente() == null
                            ? "Cliente sin nombre"
                            : orden.getNombreCliente();
                    String titulo = fecha.toLocalDate().equals(hoy)
                            ? "Atención programada para hoy"
                            : "Próxima atención programada";
                    alertas.add(new Alerta(
                            Categoria.ATENCION, orden.getIdOrden(),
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
        cargar(null);
    }

    @FXML
    private void mostrarInventario() {
        cargar(Categoria.INVENTARIO);
    }

    @FXML
    private void mostrarAtencion() {
        cargar(Categoria.ATENCION);
    }

    private boolean permite(Categoria categoria) {
        return modulos.contains(categoria == Categoria.ATENCION ? Modulo.ATENCION : Modulo.ALMACEN);
    }

    private void configurarVisibilidad(boolean disponible) {
        mostrar(btnTodas, disponible);
        mostrar(btnInventario, disponible && permite(Categoria.INVENTARIO));
        mostrar(btnAtencion, disponible && permite(Categoria.ATENCION));
    }

    private void mostrar(javafx.scene.Node nodo, boolean visible) {
        nodo.setVisible(visible);
        nodo.setManaged(visible);
    }

    private void limpiarDatos() {
        alertas.clear();
        modulos = Set.of();
        filtro = null;
        totalPendientes.setText("—");
        totalInventario.setText("—");
        totalAtencion.setText("—");
        indicador.accept(false);
        configurarVisibilidad(false);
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
        boton.setAccessibleHelp(activo ? "Filtro seleccionado" : "Mostrar esta categoría");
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
        abrirModulo.setOnAction(event -> abrirModulo(alerta));
        informacion.getChildren().add(abrirModulo);

        Label fecha = new Label(alerta.fecha());
        fecha.getStyleClass().add("gx-alert-date");

        tarjeta.getChildren().addAll(iconoCaja, informacion, fecha);
        return tarjeta;
    }

    private boolean navegando;
    private boolean navegacionCompletada;

    private void abrirModulo(Alerta origen) {
        if (navegando || navegacionCompletada) return;
        navegando = true;
        try {
            navegar(origen);
        } finally {
            navegando = false;
        }
    }

    private void navegar(Alerta origen) {
        Categoria categoria = origen.categoria();
        if (!cargar(filtro)) return;
        if (!permite(categoria)) {
            alertManager.advertencia(Navigator.stage(), "Acceso restringido",
                    "Ya no tienes acceso a los avisos de este módulo.");
            return;
        }
        if (origen.id() == null || alertas.stream().noneMatch(a -> a.categoria() == categoria && origen.id().equals(a.id()))) {
            alertManager.advertencia(Navigator.stage(), "Aviso actualizado", "Este aviso ya no está pendiente.");
            return;
        }
        boolean abierto = Navigator.showModule(categoria == Categoria.ATENCION
                ? "/views/modulos/atencion.fxml"
                : "/views/modulos/almacen.fxml", origen.id());
        if (abierto) {
            navegacionCompletada = true;
            stage.close();
        }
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
