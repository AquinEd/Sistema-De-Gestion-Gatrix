package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.concurrent.FxRequest;
import com.gatrix.sistemaGatrix.util.WindowUtil;

import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.model.service.ActividadRecienteService;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import org.kordamp.ikonli.javafx.FontIcon;
import java.time.format.DateTimeFormatter;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Scope;

@Component
@Scope("prototype")
@RequiredArgsConstructor
@Slf4j
public class DashboardController {
    private final AtencionService atencionService;
    private final ProductoService productoService;
    private final PagoService pagoService;
    private final AlertManager alertManager;
    private final ActividadRecienteService actividadService;
    private final FxExecutor executor;
    private FxRequest consulta;
    private FxRequest actividad;

    @FXML private Label servicios,productos,ingresos, programadas;
    @FXML private TilePane listaActividad;
    @FXML private Label estadoActividad;

    @FXML public void initialize(){
        consulta = new FxRequest(executor);
        actividad = new FxRequest(executor);
        WindowUtil.onDiscard(listaActividad, () -> { consulta.close(); actividad.close(); });
        configurarDistribucionActividad();
        actualizar();
    }

    private void configurarDistribucionActividad() {
        // El ancho útil y la separación del contenedor determinan las columnas.
        // El binding pertenece a esta vista; no registra listeners externos ni tareas.
        listaActividad.prefTileWidthProperty().bind(Bindings.createDoubleBinding(() -> {
            double ancho = Math.max(0, listaActividad.getWidth()
                    - listaActividad.getInsets().getLeft() - listaActividad.getInsets().getRight());
            double separacion = listaActividad.getHgap();
            int columnas = Math.max(1, Math.min(3, (int) Math.floor((ancho + separacion) / (280 + separacion))));
            // Redondear hacia abajo evita que el ajuste a píxeles expulse la última columna.
            return Math.max(0, Math.floor((ancho - (columnas - 1) * separacion) / columnas));
        }, listaActividad.widthProperty(), listaActividad.hgapProperty(), listaActividad.insetsProperty()));
    }

    public void actualizar() {
        limpiarActividad();
        limpiarIndicadores();
        mostrarEstado("Cargando Dashboard…");
        actividad.discard();
        var atenciones = atencionService; var stock = productoService; var pagos = pagoService;
        consulta.read(() -> new Indicadores(atenciones.contarServiciosHoy(), stock.contarProductosBajoStock(),
                pagos.totalIngresosHoy(), atenciones.contarOrdenesProgramadasHoy()), d -> {
            servicios.setText(String.valueOf(d.servicios()));
            productos.setText(String.valueOf(d.stock()));
            ingresos.setText(String.format("S/ %.2f", d.ingresos()));
            programadas.setText(String.valueOf(d.programadas()));
            actualizarActividad();
        }, e -> {
            limpiarIndicadores();
            limpiarActividad();
            if (Navigator.tratarAutorizacion(e)) return;
            if (e instanceof AccesoDenegadoException) {
                alertManager.advertencia(Navigator.stage(), "Acceso restringido", ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
                return;
            }
            ErroresSeguros.registrar("No se pudieron consultar los indicadores de Dashboard", e);
            alertManager.error(Navigator.stage(), "No se pudo actualizar Dashboard",
                    ErroresSeguros.mensaje(e, "No fue posible consultar los indicadores. Inténtalo de nuevo."));
        });
    }

    private record Indicadores(long servicios, long stock, java.math.BigDecimal ingresos, long programadas) {}

    private void limpiarActividad() {
        listaActividad.getChildren().clear();
        estadoActividad.setText("");
        estadoActividad.setVisible(false);
        estadoActividad.setManaged(false);
    }

    private void actualizarActividad() {
        var servicio = actividadService;
        actividad.read(servicio::consultar, eventos -> {
            limpiarActividad();
            for (var evento : eventos) {
                listaActividad.getChildren().add(crearTarjetaActividad(evento));
            }
            if (eventos.isEmpty()) mostrarEstado("No hay actividad reciente visible para tu cargo.");
        }, e -> {
            limpiarActividad();
            if (Navigator.tratarAutorizacion(e)) return;
            if (e instanceof AccesoDenegadoException) {
                mostrarEstado("La actividad no está disponible con tus permisos actuales.");
                alertManager.advertencia(Navigator.stage(), "Acceso restringido", ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
            } else {
                mostrarEstado("No se pudo cargar la actividad reciente. Vuelve a abrir Dashboard para reintentar.");
                ErroresSeguros.registrar("No se pudo consultar la actividad de Dashboard", e);
            }
        });
    }

    private VBox crearTarjetaActividad(ActividadRecienteService.Actividad evento) {
        String modulo = switch (evento.tipo().modulo) {
            case ALMACEN -> "Almacén";
            case FINANZAS -> "Finanzas";
            default -> "Atención";
        };
        Label categoria = new Label(evento.tipo().modulo == com.gatrix.sistemaGatrix.security.AccesoService.Modulo.ALMACEN
                ? "Inventario" : modulo);
        categoria.getStyleClass().add("activity-category");
        Label titulo = new Label(evento.tipo().descripcion);
        titulo.getStyleClass().add("activity-title");
        titulo.setMinWidth(0);
        titulo.setTooltip(new Tooltip(evento.tipo().descripcion));
        VBox encabezado = new VBox(1, categoria, titulo);
        encabezado.setMinWidth(0);
        HBox.setHgrow(encabezado, Priority.ALWAYS);
        FontIcon icono = new FontIcon(switch (evento.tipo().modulo) {
            case ALMACEN -> "fas-box";
            case FINANZAS -> "fas-coins";
            default -> "fas-clipboard-check";
        });
        icono.getStyleClass().add("activity-symbol");
        StackPane indicador = new StackPane(icono);
        indicador.getStyleClass().add("activity-indicator");
        HBox cabecera = new HBox(8, indicador, encabezado);
        cabecera.setAlignment(Pos.CENTER_LEFT);

        Label referencia = new Label(evento.referencia());
        referencia.getStyleClass().add("activity-reference");
        referencia.setMinWidth(0);
        referencia.setMaxWidth(Double.MAX_VALUE);
        referencia.setTooltip(new Tooltip(evento.referencia()));
        referencia.setAccessibleText(evento.referencia());
        Label fecha = new Label(evento.fecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        fecha.getStyleClass().add("activity-date");
        fecha.setMinWidth(Region.USE_PREF_SIZE);
        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.ALWAYS);
        Button abrir = new Button("Abrir " + modulo + " →");
        abrir.getStyleClass().add("activity-action");
        abrir.setMinWidth(Region.USE_PREF_SIZE);
        abrir.setOnAction(e -> abrirActividad(evento));
        HBox pie = new HBox(6, fecha, espacio, abrir);
        pie.setAlignment(Pos.CENTER_LEFT);

        VBox tarjeta = new VBox(6, cabecera, referencia, pie);
        tarjeta.setMinWidth(0);
        tarjeta.setMaxWidth(Double.MAX_VALUE);
        tarjeta.getStyleClass().addAll("activity-card", "activity-" + evento.tipo().modulo.name().toLowerCase(java.util.Locale.ROOT));
        return tarjeta;
    }

    private void mostrarEstado(String mensaje) {
        estadoActividad.setText(mensaje);
        estadoActividad.setVisible(true);
        estadoActividad.setManaged(true);
    }

    private void abrirActividad(ActividadRecienteService.Actividad evento) {
        limpiarActividad(); // Nunca conservar tarjetas del cargo anterior tras una denegación.
        try {
            actividadService.verificarNavegacion(evento);
            if (!Navigator.showModule(evento.recurso())) actualizarActividad();
        } catch (RuntimeException e) {
            if (Navigator.tratarAutorizacion(e)) return;
            if (e instanceof AccesoDenegadoException) {
                mostrarEstado("Tus permisos cambiaron. Vuelve a abrir Dashboard.");
                alertManager.advertencia(Navigator.stage(), "Acceso restringido", ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente."));
            } else {
                mostrarEstado("No se pudo abrir el módulo. Vuelve a intentarlo.");
                alertManager.error(Navigator.stage(), "No se pudo abrir el módulo", "Vuelve a intentarlo.");
            }
        }
    }

    private void limpiarIndicadores() {
        servicios.setText("—");
        productos.setText("—");
        ingresos.setText("—");
        programadas.setText("—");
    }

    @FXML private void abrirAtencion(){
        abrirModulo("/views/modulos/atencion.fxml");
    }

    @FXML private void abrirAlmacen(){
        abrirModulo("/views/modulos/almacen.fxml");
    }

    @FXML private void abrirFinanzas(){
        abrirModulo("/views/modulos/finanzas.fxml");
    }

    private void abrirModulo(String recurso) {
        limpiarActividad();
        if (!Navigator.showModule(recurso) && !Navigator.bloqueaCargas()) actualizarActividad();
    }
}
