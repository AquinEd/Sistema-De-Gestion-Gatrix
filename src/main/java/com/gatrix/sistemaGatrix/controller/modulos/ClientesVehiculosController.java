package com.gatrix.sistemaGatrix.controller.modulos;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ChangeListener;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.util.NoSuchElementException;
import java.util.concurrent.CompletableFuture;
import java.util.function.*;

@Component
@Scope("prototype")
@RequiredArgsConstructor
public class ClientesVehiculosController {
    private final ClienteConsultaService consultas;
    private final SesionManager sesion;
    private final AlertManager alertas;
    @FXML private ScrollPane vista;
    @FXML private TextField buscar;
    @FXML private FlowPane paneles, filtros;
    @FXML private VBox tablaPanel, detallePanel, grupoBusqueda, vehiculos;
    @FXML private TableView<ClienteResumen> tabla;
    @FXML private TableColumn<ClienteResumen, String> nombre, documento;
    @FXML private Label resultados, paginaActual, detalleNombre, detalleDocumento, telefono, correo;
    @FXML private Button anterior, siguiente;
    private final PauseTransition pausa = new PauseTransition(Duration.millis(350));
    private int pagina;
    private long revision, revisionDetalle;
    private boolean ajustando;
    private boolean suspendida;
    private Window ventana;
    private final ChangeListener<Boolean> visibilidad = (o,a,b) -> {
        if (!b) { suspendida = true; invalidar(); }
        else if (suspendida) { suspendida = false; refrescar(); }
    };
    private final ChangeListener<Window> cambioVentana = (o,a,b) -> observarVentana(b);

    @FXML private void initialize() {
        nombre.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().nombreRazon()));
        documento.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().tipoDocumento() + " " + c.getValue().nroDocumento()));
        // El orden fijo se aplica en todas las páginas desde PostgreSQL.
        nombre.setSortable(false);
        documento.setSortable(false);
        tabla.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tabla.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> seleccionar(b));
        pausa.setOnFinished(e -> { pagina = 0; refrescar(); });
        buscar.textProperty().addListener((o,a,b) -> {
            if (!ajustando) { invalidar(); pausa.playFromStart(); }
        });
        vista.viewportBoundsProperty().addListener((o,a,b) -> adaptar(b.getWidth()));
        vista.sceneProperty().addListener((o,a,b) -> {
            if (a != null) a.windowProperty().removeListener(cambioVentana);
            observarVentana(null);
            invalidar();
            if (b != null) {
                suspendida = false;
                b.windowProperty().addListener(cambioVentana);
                observarVentana(b.getWindow());
                refrescar();
            }
        });
        limpiarDetalle();
    }

    private void observarVentana(Window nueva) {
        if (ventana != null) ventana.showingProperty().removeListener(visibilidad);
        ventana = nueva;
        if (nueva != null) nueva.showingProperty().addListener(visibilidad);
    }

    private void adaptar(double anchoViewport) {
        double ancho = Math.max(280, Math.floor(anchoViewport) - 40);
        double maestro = ancho >= 1050 ? Math.floor((ancho - 12) * .60) : ancho;
        tablaPanel.setPrefWidth(maestro);
        detallePanel.setPrefWidth(ancho >= 1050 ? ancho - maestro - 12 : ancho);
        paneles.setPrefWrapLength(ancho);
        grupoBusqueda.setPrefWidth(Math.max(220, ancho - 246));
        filtros.setPrefWrapLength(ancho);
    }

    private void invalidar() {
        pausa.stop();
        revision++;
        revisionDetalle++;
        tabla.getSelectionModel().clearSelection();
        tabla.getItems().clear();
        limpiarDetalle();
        anterior.setDisable(true);
        siguiente.setDisable(true);
        resultados.setText("Sin resultados vigentes");
        paginaActual.setText("—");
    }

    @FXML private void limpiar() {
        ajustando = true;
        buscar.clear();
        ajustando = false;
        pagina = 0;
        refrescar();
    }

    @FXML private void avanzar() { pagina++; refrescar(); }
    @FXML private void retroceder() { pagina = Math.max(0, pagina - 1); refrescar(); }

    @FXML private void refrescar() {
        var seleccion = tabla.getSelectionModel().getSelectedItem();
        invalidar();
        if (vista.getScene() == null) return;
        long turno = revision;
        int indice = pagina;
        String texto = buscar.getText();
        paginaActual.setText("Consultando…");
        consultar(() -> consultas.buscar(texto, indice), () -> turno == revision, respuesta -> {
            pagina = respuesta.getNumber();
            tabla.getItems().setAll(respuesta.getContent());
            resultados.setText(respuesta.getTotalElements() + " clientes");
            paginaActual.setText((pagina + 1) + " / " + Math.max(1, respuesta.getTotalPages()));
            anterior.setDisable(!respuesta.hasPrevious());
            siguiente.setDisable(!respuesta.hasNext());
            tabla.setPrefHeight(38 + 46 * Math.clamp(respuesta.getNumberOfElements(), 3, 8));
            if (seleccion != null) tabla.getItems().stream().filter(c -> c.id().equals(seleccion.id()))
                    .findFirst().ifPresent(c -> tabla.getSelectionModel().select(c));
        });
    }

    private void seleccionar(ClienteResumen cliente) {
        long turno = ++revisionDetalle;
        limpiarDetalle();
        if (cliente == null) return;
        detalleNombre.setText("Consultando cliente…");
        consultar(() -> consultas.detalle(cliente.id()), () -> turno == revisionDetalle, ficha -> {
            var c = ficha.cliente();
            detalleNombre.setText(c.nombreRazon());
            detalleDocumento.setText(c.tipoDocumento() + " " + c.nroDocumento());
            telefono.setText(valor(c.telefono()));
            correo.setText(valor(c.correo()));
            vehiculos.getChildren().clear();
            if (ficha.vehiculos().isEmpty()) mensajeVehiculos("Este cliente no tiene vehículos registrados.");
            for (var v : ficha.vehiculos()) {
                var placa = new Label(v.placa());
                placa.getStyleClass().add("emp-detail-name");
                var datos = new Label("Marca: " + valor(v.marca()) + " · Modelo: " + valor(v.modelo())
                        + "\nColor: " + valor(v.color()) + " · Tipo: " + valor(v.tipoVehiculo()));
                datos.setWrapText(true);
                datos.getStyleClass().add("emp-detail-value");
                var tarjeta = new VBox(5, placa, datos);
                tarjeta.getStyleClass().add("emp-client-row");
                vehiculos.getChildren().add(tarjeta);
            }
        });
    }

    private void limpiarDetalle() {
        detalleNombre.setText("Selecciona un cliente");
        detalleDocumento.setText("—");
        telefono.setText("—");
        correo.setText("—");
        vehiculos.getChildren().clear();
        mensajeVehiculos("Selecciona un cliente para consultar sus vehículos.");
    }

    private void mensajeVehiculos(String texto) {
        var label = new Label(texto);
        label.setWrapText(true);
        label.getStyleClass().add("emp-small-muted");
        vehiculos.getChildren().add(label);
    }

    private static String valor(String texto) { return texto == null || texto.isBlank() ? "Sin información" : texto; }

    private <T> void consultar(Supplier<T> tarea, BooleanSupplier vigente, Consumer<T> mostrar) {
        var actor = sesion.getUsuarioActual();
        long version = Navigator.versionVista();
        CompletableFuture.supplyAsync(tarea).whenComplete((valor, error) -> Platform.runLater(() -> {
            if (!vigente.getAsBoolean() || vista.getScene() == null || version != Navigator.versionVista()
                    || actor != sesion.getUsuarioActual() || Navigator.bloqueaCargas()) return;
            if (error == null) { mostrar.accept(valor); return; }
            ErroresSeguros.registrar("consulta-asincrona", error);
            invalidar();
            paginaActual.setText("Consulta no disponible");
            if (Navigator.tratarAutorizacion(error)) return;
            Throwable causa = error;
            while (causa.getCause() != null) causa = causa.getCause();
            if (causa instanceof NoSuchElementException) detalleNombre.setText("El cliente ya no está disponible. Refresca el listado.");
            else alertas.error(vista.getScene().getWindow(), "Clientes y vehículos",
                    ErroresSeguros.mensaje(error, "No se pudo consultar la información. Inténtalo de nuevo."));
        }));
    }
}
