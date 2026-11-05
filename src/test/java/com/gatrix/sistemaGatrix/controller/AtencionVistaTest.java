package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.AtencionController;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real local FXML and JavaFX; mocked services. No PostgreSQL or business-rule assertions. */
class AtencionVistaTest {
    @Test
    void iconosLocalesCambianConElOrdenYRefrescoConservaAcciones() throws Exception {
        enFx(f -> {
            var ordenar = f.boton("btnOrden");
            var refrescar = f.boton("btnRefrescar");
            var icono = (javafx.scene.image.ImageView)ordenar.getGraphic();
            assertFalse(icono.getImage().isError());
            assertTrue(icono.getImage().getUrl().endsWith("/images/icons/gatrix/arrow-right-gray.png"));
            assertEquals(90, icono.getRotate());
            assertTrue(ordenar.getTooltip().getText().contains("más antiguas"));
            ordenar.fire();
            assertEquals(270, icono.getRotate());
            assertEquals(1, f.tabla.getItems().getFirst().getIdOrden());
            assertTrue(ordenar.getTooltip().getText().contains("más recientes"));
            assertEquals(ordenar.getTooltip().getText(), ordenar.getAccessibleText());
            var imagenRefresco = (javafx.scene.image.ImageView)refrescar.getGraphic();
            assertFalse(imagenRefresco.getImage().isError());
            assertNotNull(refrescar.getTooltip());
            clearInvocations(f.atencion, f.catalogo);
            refrescar.fire();
            verify(f.atencion).listarOrdenes();
            verify(f.catalogo).listarServiciosActivos();
            assertEquals(270, icono.getRotate());
            assertTrue(f.root.lookupAll(".ikonli-font-icon").isEmpty());
        });
    }
    @Test
    void refrescoConservaValorSeleccionYTextoDelServicioConFiltrosCombinados() throws Exception {
        enFx(f -> {
            f.seleccionar("estadoFiltro", "Pagada");
            f.seleccionar("servicioFiltro", "Lavado básico");
            ((TextField)f.nodo("buscar")).setText("12345678");
            f.tabla.getSelectionModel().selectFirst();
            var combo = (ComboBox<?>)f.nodo("servicioFiltro");
            for (int i = 0; i < 3; i++) {
                f.controller.actualizar();
                f.layout();
                assertEquals("Lavado básico", combo.getValue().toString());
                assertTrue(combo.getSelectionModel().getSelectedIndex() >= 0,
                        "El value conservado también debe estar seleccionado visualmente");
                assertSame(combo.getItems().get(combo.getSelectionModel().getSelectedIndex()), combo.getValue());
                assertSame(combo.getValue(), combo.getSelectionModel().getSelectedItem());
                assertEquals(1, f.tabla.getItems().size());
                assertEquals(7, f.tabla.getSelectionModel().getSelectedItem().getIdOrden());
                assertTrue(combo.lookupAll(".list-cell").stream().filter(ListCell.class::isInstance)
                        .map(ListCell.class::cast).anyMatch(c -> "Lavado básico".equals(c.getText())),
                        "El botón visible del ComboBox debe mostrar el servicio");
            }
        });
    }

    @Test
    void refrescoAdoptaNombreNuevoDelCatalogoManteniendoElId() throws Exception {
        enFx(f -> {
            f.seleccionar("servicioFiltro", "Lavado básico");
            var renombrado = Servicio.builder().idServicio(7).nombre("Lavado renovado").activo(true).build();
            when(f.catalogo.listarServiciosActivos()).thenReturn(List.of(renombrado, f.encerado));
            f.controller.actualizar();
            var combo = (ComboBox<?>)f.nodo("servicioFiltro");
            assertEquals("Lavado renovado", combo.getValue().toString());
            assertSame(combo.getValue(), combo.getSelectionModel().getSelectedItem());
            assertEquals(4, f.tabla.getItems().size());
        });
    }

    @Test
    void servicioDesaparecidoDelCatalogoYDeOrdenesVuelveATodos() throws Exception {
        enFx(f -> {
            f.seleccionar("servicioFiltro", "Lavado básico");
            f.tabla.getSelectionModel().selectFirst();
            when(f.catalogo.listarServiciosActivos()).thenReturn(List.of(f.encerado));
            f.ordenes.removeIf(o -> o.getDetalles().stream().anyMatch(d -> d.getServicio().getIdServicio() == 7));
            f.controller.actualizar();
            var combo = (ComboBox<?>)f.nodo("servicioFiltro");
            assertEquals("Todos los servicios", combo.getValue().toString());
            assertEquals(0, combo.getSelectionModel().getSelectedIndex());
            assertSame(combo.getValue(), combo.getSelectionModel().getSelectedItem());
            assertEquals(4, f.tabla.getItems().size());
            f.sinSeleccion();
        });
    }
    @BeforeAll
    static void iniciarFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); }
        catch (IllegalStateException yaIniciado) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test
    void paginaLimpiaSeleccionDetallesYAccionesInvisibles() throws Exception {
        enFx(f -> {
            assertEquals(5, f.tabla.getItems().size());
            f.tabla.getSelectionModel().selectFirst();
            assertTrue(f.nodo("detalleContenido").isVisible());
            assertEquals(2, ((VBox)f.nodo("detalleServicios")).getChildren().size());
            f.boton("btnSiguiente").fire();
            assertEquals(3, f.tabla.getItems().size());
            f.sinSeleccion();
            assertEquals("Mostrando 6 a 8 de 8 atenciones", f.label("rango").getText());
            assertEquals("Página 2 de 2", f.label("pagina").getText());
        });
    }

    @Test
    void filtrosCombinadosNoConsultanBDYPreservanSoloSeleccionVisible() throws Exception {
        enFx(f -> {
            clearInvocations(f.atencion, f.catalogo);
            f.tabla.getSelectionModel().selectFirst();
            f.seleccionar("estadoFiltro", "Pagada");
            f.sinSeleccion();
            f.seleccionar("servicioFiltro", "Lavado básico");
            ((TextField)f.nodo("buscar")).setText("12345678");
            assertEquals(1, f.tabla.getItems().size());
            assertEquals(7, f.tabla.getItems().getFirst().getIdOrden());
            assertEquals("1", f.label("mCompletados").getText());
            f.boton("btnOrden").fire();
            verifyNoInteractions(f.atencion, f.catalogo);
        });
    }

    @Test
    void catalogoIncluyeServicioHistoricoInactivo() throws Exception {
        enFx(f -> {
            f.seleccionar("servicioFiltro", "Servicio histórico");
            assertEquals(1, f.tabla.getItems().size());
            assertEquals(1, f.tabla.getItems().getFirst().getIdOrden());
        });
    }

    @Test
    void actualizacionVaciaAjustaPaginasYLimpiaDetalle() throws Exception {
        enFx(f -> {
            f.boton("btnSiguiente").fire();
            f.tabla.getSelectionModel().selectFirst();
            f.ordenes.clear();
            f.controller.actualizar();
            assertTrue(f.tabla.getItems().isEmpty());
            assertEquals("Mostrando 0 a 0 de 0 atenciones", f.label("rango").getText());
            assertEquals("Página 1 de 1", f.label("pagina").getText());
            f.sinSeleccion();
        });
    }

    @Test
    void entregaUsaFlujoExistenteYDesapareceDelFiltroPagada() throws Exception {
        enFx(f -> {
            f.seleccionar("estadoFiltro", "Pagada");
            var seleccionada = f.tabla.getItems().getFirst();
            f.tabla.getSelectionModel().selectFirst();
            assertFalse(f.boton("btnEntregar").isDisabled());
            assertTrue(f.boton("btnEntregar").isVisible());
            assertTrue(f.boton("btnEditar").isDisabled());
            assertTrue(f.boton("btnFinalizar").isDisabled());
            doAnswer(inv -> {
                var entregada = f.orden(7, EstadoOrden.ENTREGADA);
                entregada.setFechaHoraEntregaReal(LocalDateTime.now(f.reloj));
                f.ordenes.set(6, entregada);
                return null;
            }).when(f.atencion).entregarOrden(seleccionada);
            f.boton("btnEntregar").fire();
            verify(f.atencion).entregarOrden(seleccionada);
            assertTrue(f.tabla.getItems().isEmpty());
            f.sinSeleccion();
        });
    }

    @Test
    void cancelarEntregaNoInvocaServicio() throws Exception {
        enFx(f -> {
            when(f.alertas.confirmar(any(), anyString(), anyString())).thenReturn(false);
            f.seleccionar("estadoFiltro", "Pagada");
            f.tabla.getSelectionModel().selectFirst();
            clearInvocations(f.atencion);
            f.boton("btnEntregar").fire();
            verifyNoInteractions(f.atencion);
        });
    }

    @Test
    void urgenciaUsaUnTickCentralParaCeldasDetalleFiltrosYPaginas() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            assertEquals("Por vencer", f.label("detalleUrgencia").getText());
            clearInvocations(f.atencion, f.catalogo);
            f.reloj.instante = f.reloj.instante.plusSeconds(16 * 60);
            f.tick();
            f.layout();
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            assertTrue(f.tabla.lookupAll(".entrega-etiqueta").stream()
                    .filter(Label.class::isInstance).map(Label.class::cast).anyMatch(l -> l.getText().equals("Retrasada")));
            f.boton("btnSiguiente").fire();
            f.tabla.getSelectionModel().selectFirst();
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            f.seleccionar("servicioFiltro", "Lavado básico");
            f.tabla.getSelectionModel().selectFirst();
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            verifyNoInteractions(f.atencion, f.catalogo);
        });
    }

    @Test
    void relojSeDetieneAlSalirYOcultarYSeActualizaAlRegresar() throws Exception {
        enFx(f -> {
            assertEquals(Animation.Status.RUNNING, f.timeline().getStatus());
            f.tabla.getSelectionModel().selectFirst();
            f.stage.getScene().setRoot(new StackPane());
            assertEquals(Animation.Status.STOPPED, f.timeline().getStatus());
            f.reloj.instante = f.reloj.instante.plusSeconds(16 * 60);
            f.stage.getScene().setRoot(f.root);
            assertEquals(Animation.Status.RUNNING, f.timeline().getStatus());
            assertEquals("Retrasada", f.label("detalleUrgencia").getText());
            f.stage.hide();
            assertEquals(Animation.Status.STOPPED, f.timeline().getStatus());
            f.stage.show();
            assertEquals(Animation.Status.RUNNING, f.timeline().getStatus());
            f.controller.cerrar();
            assertEquals(Animation.Status.STOPPED, f.timeline().getStatus());
        });
    }

    @Test
    void cambioDeDiaReaplicaPeriodosSinConsultarPostgres() throws Exception {
        enFx(f -> {
            clearInvocations(f.atencion, f.catalogo);
            f.reloj.instante = f.reloj.instante.plusSeconds(24 * 3600);
            f.tick();
            assertTrue(f.tabla.getItems().isEmpty());
            f.sinSeleccion();
            verifyNoInteractions(f.atencion, f.catalogo);
        });
    }

    @Test
    void dosTamanosConservanTablaLegibleYGeneranCapturasSinteticas() throws Exception {
        enFx(f -> {
            f.tabla.getSelectionModel().selectFirst();
            for (int ancho : new int[]{960,1440}) {
                f.stage.setWidth(ancho);
                f.stage.setHeight(900);
                f.root.resize(ancho, 900); // Lay out the requested viewport without waiting for a native resize pulse.
                f.layout();
                VBox tabla = (VBox)f.nodo("tablaPanel");
                VBox detalle = (VBox)f.nodo("detallePanel");
                assertTrue(tabla.getWidth() >= 600, "Tabla legible en ancho " + ancho);
                if (ancho == 960) assertEquals(tabla.getLayoutX(), detalle.getLayoutX(), 1.0);
                else assertTrue(detalle.getLayoutX() > tabla.getLayoutX());
                var tarjetas = (FlowPane)f.nodo("tarjetas");
                assertTrue(tarjetas.getChildren().stream().allMatch(n -> Math.abs(n.getLayoutY() - tarjetas.getChildren().getFirst().getLayoutY()) < 1),
                        "Las cuatro tarjetas deben caber en la misma fila a " + ancho);
                f.capturar("atencion-" + ancho + ".png");
            }
        });
    }

    private static void enFx(Comprobacion comprobacion) throws Exception {
        var tarea = new FutureTask<Void>(() -> {
            try (var f = new Fixture()) { comprobacion.ejecutar(f); }
            return null;
        });
        Platform.runLater(tarea);
        try { tarea.get(30, TimeUnit.SECONDS); }
        catch (ExecutionException e) {
            if (e.getCause() instanceof AssertionError assertion) throw assertion;
            throw e;
        }
    }
    @FunctionalInterface interface Comprobacion { void ejecutar(Fixture f) throws Exception; }

    private static class RelojMutable extends Clock {
        Instant instante = Instant.parse("2026-10-25T15:00:00Z");
        @Override public ZoneId getZone() { return ZoneId.of("America/Lima"); }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instante, zone); }
        @Override public Instant instant() { return instante; }
    }

    private static class Fixture implements AutoCloseable {
        final RelojMutable reloj = new RelojMutable();
        final AtencionService atencion = mock(AtencionService.class);
        final ServicioService catalogo = mock(ServicioService.class);
        final AlertManager alertas = mock(AlertManager.class);
        final AtencionController controller = new AtencionController(mock(com.gatrix.sistemaGatrix.security.AccesoService.class), atencion, alertas, catalogo, reloj);
        final List<OrdenAtencion> ordenes = new ArrayList<>();
        final FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/modulos/atencion.fxml"));
        final Stage stage = new Stage();
        final Parent root;
        final TableView<OrdenAtencion> tabla;
        final Servicio lavado = Servicio.builder().idServicio(7).nombre("Lavado básico")
                .descripcion("Limpieza exterior del vehículo").precioBase(new BigDecimal("30.00")).activo(true).build();
        final Servicio encerado = Servicio.builder().idServicio(8).nombre("Encerado")
                .descripcion("Protección y brillo exterior").precioBase(new BigDecimal("40.00")).activo(true).build();

        @SuppressWarnings("unchecked") Fixture() throws Exception {
            for (int i=1; i<=8; i++) ordenes.add(orden(i, switch (i) {
                case 7 -> EstadoOrden.PAGADA;
                case 6 -> EstadoOrden.FINALIZADA;
                case 5 -> EstadoOrden.ENTREGADA;
                default -> EstadoOrden.EN_PROCESO;
            }));
            var historico = Servicio.builder().idServicio(9).nombre("Servicio histórico").activo(false).build();
            ordenes.getFirst().setDetalles(List.of(detalle(historico)));
            when(atencion.listarOrdenes()).thenAnswer(inv -> List.copyOf(ordenes));
            when(catalogo.listarServiciosActivos()).thenReturn(List.of(lavado, encerado));
            when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
            loader.setControllerFactory(tipo -> controller);
            root = loader.load();
            var scene = new Scene(root, 1440,900);
            scene.getStylesheets().add(getClass().getResource("/css/general.css").toExternalForm());
            scene.getStylesheets().add(getClass().getResource("/css/modules.css").toExternalForm());
            stage.setScene(scene);
            stage.setOpacity(0); // Exercise lifecycle without showing a visible test window.
            stage.show();
            tabla = (TableView<OrdenAtencion>)nodo("tabla");
            layout();
        }

        OrdenAtencion orden(int id, EstadoOrden estado) {
            return OrdenAtencion.builder().idOrden(id).estado(estado).fechaHoraIngreso(LocalDateTime.of(2026,10,25,9,id))
                    .fechaHoraEntregaEstimada(LocalDateTime.of(2026,10,25,10,15))
                    .fechaHoraFinalizacion(estado == EstadoOrden.EN_PROCESO ? null : LocalDateTime.of(2026,10,25,9,30))
                    .cliente(Cliente.builder().idCliente(id).nombreRazon("Ana Pérez " + id).tipoDocumento(TipoDocumento.DNI)
                            .nroDocumento("12345678").telefono("999999999").correo("ana@ejemplo.test").build())
                    .vehiculo(Vehiculo.builder().placa("ABC-12" + id).marca("Toyota").modelo("Corolla")
                            .color("Blanco").tipoVehiculo("Sedán").build())
                    .observaciones("Cliente solicita limpieza de asientos y revisión del acabado.")
                    .detalles(id == 8 ? List.of(detalle(lavado),detalle(encerado)) : List.of(detalle(id % 2 == 0 ? encerado : lavado)))
                    .build();
        }
        DetalleOrden detalle(Servicio s) {
            return DetalleOrden.builder().servicio(s).cantidad((short)1).precioAplicado(s.getPrecioBase()).build();
        }
        Node nodo(String id) { return (Node)loader.getNamespace().get(id); }
        Label label(String id) { return (Label)nodo(id); }
        Button boton(String id) { return (Button)nodo(id); }
        @SuppressWarnings("unchecked") void seleccionar(String id, String texto) {
            ComboBox<Object> combo = (ComboBox<Object>)nodo(id);
            combo.setValue(combo.getItems().stream().filter(o -> o.toString().equals(texto)).findFirst().orElseThrow());
        }
        void sinSeleccion() {
            assertNull(tabla.getSelectionModel().getSelectedItem());
            assertFalse(nodo("detalleContenido").isVisible());
            assertTrue(label("detalleCliente").getText().isEmpty());
            for (var id : List.of("btnEditar", "btnFinalizar", "btnEntregar")) assertTrue(boton(id).isDisabled());
        }
        Timeline timeline() throws Exception {
            var field = AtencionController.class.getDeclaredField("reloj");
            field.setAccessible(true);
            return (Timeline)field.get(controller);
        }
        void tick() throws Exception { timeline().getKeyFrames().getFirst().getOnFinished().handle(new ActionEvent()); }
        void layout() { root.applyCss(); root.layout(); root.applyCss(); root.layout(); }
        void capturar(String nombre) throws Exception {
            WritableImage img = root.snapshot(null, null);
            var salida = new BufferedImage((int)img.getWidth(), (int)img.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y=0; y<salida.getHeight(); y++) for (int x=0; x<salida.getWidth(); x++) {
                salida.setRGB(x,y,img.getPixelReader().getArgb(x,y));
            }
            Path path = Path.of("docs/tdd/atencion-ui-v4.5.1/correccion-refresco-iconos/visuals", nombre);
            Files.createDirectories(path.getParent());
            ImageIO.write(salida,"png",path.toFile());
        }
        @Override public void close() { controller.cerrar(); stage.close(); }
    }
}


