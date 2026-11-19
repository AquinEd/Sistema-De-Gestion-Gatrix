package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.FinanzasController;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.Periodo;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.DatePicker;
import javafx.scene.control.*;
import javafx.scene.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import java.time.LocalDate;
import java.time.*;
import java.math.BigDecimal;
import java.util.List;
import java.nio.file.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FXML real y fábrica Spring con servicios simulados; no usa PostgreSQL. */
class FinanzasFiltrosTest {
    static final LocalDate HOY = LocalDate.of(2026, 11, 13);
    static final Clock CLOCK = Clock.fixed(HOY.atTime(12, 0).toInstant(ZoneOffset.ofHours(-5)), ZoneId.of("America/Lima"));
    @BeforeAll static void iniciar() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test void refrescarConFechasPendientesInvalidasRecargaElFiltroEfectivo() throws Exception {
        fx(() -> {
            try (var context = new GenericApplicationContext()) {
                var service = mock(PagoService.class);
                context.registerBean(FinanzasController.class, () -> new FinanzasController(service, mock(AlertManager.class), java.time.Clock.systemDefaultZone(), FxTestSupport.executor()));
                FxTestSupport.register(context); context.refresh();
                var loader = new FXMLLoader(getClass().getResource("/views/modulos/finanzas.fxml"));
                loader.setControllerFactory(context::getBean);
                loader.load(); FxTestSupport.await(loader.getController());
                ((ComboBox<Periodo>) loader.getNamespace().get("periodo")).setValue(Periodo.PERSONALIZADO);
                ((DatePicker) loader.getNamespace().get("fechaInicio")).setValue(LocalDate.of(2026, 11, 14));
                ((DatePicker) loader.getNamespace().get("fechaFin")).setValue(LocalDate.of(2026, 11, 13));
                clearInvocations(service);
                context.getBean(FinanzasController.class).actualizar();
                FxTestSupport.awaitAll();
                verify(service, times(1)).listarPagos();
                verify(service, times(1)).listarMetodosPago();
                verifyNoMoreInteractions(service);
            }
        });
    }

    @Test void periodosCalendarioHistoricoYAmbosExtremosDelRango() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            assertEquals(7, v.tabla().getItems().size());
            v.periodo(Periodo.HOY); v.comprobar(null, null, 3);
            v.periodo(Periodo.SEMANA); v.comprobar(null, null, 4);
            v.periodo(Periodo.MES); v.comprobar(null, null, 5);
            v.periodo(Periodo.MES_ANTERIOR); v.comprobar(null, null, 1);
            v.periodo(Periodo.TODAS); v.comprobar(null, null, 7);
            assertTrue(v.tabla().getItems().stream().anyMatch(p -> p.getFechaHora().getYear() == 2020));
            v.periodo(Periodo.PERSONALIZADO);
            v.fecha("fechaInicio").setValue(HOY); v.fecha("fechaFin").setValue(HOY);
            v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll();
            assertEquals(3, v.tabla().getItems().size(), "Incluye medianoche y último nanosegundo");
            v.fecha("fechaInicio").setValue(null); v.fecha("fechaFin").setValue(LocalDate.of(2020,1,1));
            assertTrue(v.boton("btnFiltrar").isDisabled(), "5G.1 requiere ambas fechas");
            v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll(); assertEquals(3, v.tabla().getItems().size(), "Borrador incompleto no sustituye el rango aplicado");
        }});
    }

    @Test void combinacionBusquedaMetodoEstadoRefrescoLimpiezaEIndicadores() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            assertEquals("S/ 50.00", v.label("mCaja").getText());
            assertEquals("S/ 10.00", v.label("mIngresos").getText());
            clearInvocations(v.service);
            v.periodo(Periodo.HOY);
            v.<String>combo("metodoFiltro").setValue("Efectivo");
            v.<String>combo("estadoFiltro").setValue("Confirmado");
            v.texto().setText("an"); v.texto().setText("ANA");
            assertEquals(1, v.tabla().getItems().size());
            verifyNoInteractions(v.service);
            v.boton("btnRefrescar").fire(); FxTestSupport.awaitAll();
            verify(v.service, times(1)).listarPagos();
            verify(v.service, times(1)).listarMetodosPago();
            v.comprobar(null, null, 1);
            assertEquals("ANA", v.texto().getText());
            assertEquals("Efectivo", v.combo("metodoFiltro").getValue());
            assertEquals("Confirmado", v.combo("estadoFiltro").getValue());
            clearInvocations(v.service);
            v.boton("btnLimpiar").fire(); FxTestSupport.awaitAll();
            v.comprobar(null, null, 7);
            assertEquals(Periodo.TODAS, v.combo("periodo").getValue());
            assertEquals("", v.texto().getText());
            assertEquals("Todos los estados", v.combo("estadoFiltro").getValue());
            assertEquals("Todos los métodos", v.combo("metodoFiltro").getValue());
            v.texto().setText("hist-2020");
            v.<String>combo("estadoFiltro").setValue("Confirmado");
            assertEquals(1, v.tabla().getItems().size());
            v.texto().clear(); v.<String>combo("estadoFiltro").setValue("Pendiente");
            v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll();
            assertEquals(1, v.tabla().getItems().size()); assertEquals("S/ 0.00", v.label("mCaja").getText());
            assertEquals("S/ 0.00", v.label("mIngresos").getText(), "Contrato original: hoy intersecta filtros actuales");
            verifyNoInteractions(v.service);
        }});
    }

    @Test void caracterizacionOrdenacionSeleccionYRefresco() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            TableColumn<Pago, ?> columna = (TableColumn<Pago, ?>) v.loader.getNamespace().get("colCliente");
            v.tabla().getSortOrder().setAll(columna); v.tabla().sort();
            Pago seleccion = v.tabla().getItems().getFirst();
            v.tabla().getSelectionModel().select(seleccion);
            assertSame(seleccion, v.tabla().getSelectionModel().getSelectedItem());
            v.boton("btnRefrescar").fire(); FxTestSupport.awaitAll();
            assertEquals(List.of(columna), v.tabla().getSortOrder());
            assertEquals("Ana", v.tabla().getItems().getFirst().getOrdenAtencion().getCliente().getNombreRazon());
            assertTrue(v.tabla().getStyleClass().contains("gatrix-selection-table"));
        }});
    }

    @Test void caracterizacionFxmlCssSpringSinRecortesEnVentanaNormalYAmplia() throws Exception {
        Vista v = fxValor(Vista::new);
        Stage stage = fxValor(Stage::new);
        try {
            fx(() -> {
                Scene scene = new Scene(v.root, 820, 680); StyleManager.applyModules(scene);
                stage.setScene(scene); stage.show();
            });
            for (int ancho : new int[]{820, 1600, 0}) {
                fx(() -> {
                    if (ancho == 0) stage.setMaximized(true);
                    else { stage.setWidth(ancho); stage.setHeight(900); }
                });
                Thread.sleep(200); // Dejar al sistema de ventanas entregar el nuevo viewport.
                fx(() -> {
                    Scene scene = stage.getScene();
                    v.root.applyCss(); v.root.layout();
                    if (ancho != 0) assertEquals(ancho - 16, scene.getWidth(), 20, "Se aplicó el ancho solicitado");
                    else assertTrue(stage.isMaximized());
                    for (String id : List.of("buscar", "periodo", "fechaInicio", "fechaFin", "metodoFiltro", "estadoFiltro", "btnFiltrar", "btnLimpiar", "btnRefrescar")) {
                        Node n = (Node) v.loader.getNamespace().get(id);
                        var b = n.localToScene(n.getBoundsInLocal());
                        assertTrue(b.getMinX() >= 0 && b.getMaxX() <= scene.getWidth() + 1, id + " dentro del ancho disponible");
                        assertTrue(n.getBoundsInLocal().getHeight() >= 30, id + " altura legible");
                    }
                    assertTrue(v.tabla().getHeight() >= 320);
                    var snapshot = v.root.snapshot(null, null);
                    var png = new java.awt.image.BufferedImage((int)snapshot.getWidth(), (int)snapshot.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    for (int y=0; y<png.getHeight(); y++) for (int x=0; x<png.getWidth(); x++) png.setRGB(x,y,snapshot.getPixelReader().getArgb(x,y));
                    Path path = Path.of("docs/tdd/finanzas-pulido-visual-5g/5g1/finanzas-" + (ancho == 0 ? "maximizada" : ancho) + ".png");
                    Files.createDirectories(path.getParent()); javax.imageio.ImageIO.write(png, "png", path.toFile());
                });
            }
        } finally { fx(() -> { stage.hide(); v.close(); }); }
    }

    static class Vista implements AutoCloseable {
        final PagoService service = mock(PagoService.class);
        final GenericApplicationContext context = new GenericApplicationContext();
        final FXMLLoader loader = new FXMLLoader(getClass().getResource("/views/modulos/finanzas.fxml"));
        final Parent root;
        Vista() throws Exception {
            MetodoPago efectivo = MetodoPago.builder().idMetodo(1).nombre("Efectivo").build();
            MetodoPago yape = MetodoPago.builder().idMetodo(2).nombre("Yape").build();
            when(service.listarMetodosPago()).thenReturn(List.of(efectivo, yape));
            List<LocalDateTime> fechas = List.of(HOY.atStartOfDay(), HOY.with(DayOfWeek.MONDAY).atTime(10,0), HOY.withDayOfMonth(1).atTime(10,0),
                    LocalDate.of(2026,10,31).atTime(LocalTime.MAX), LocalDate.of(2020,1,1).atStartOfDay(), HOY.atTime(LocalTime.MAX), HOY.atTime(12,0));
            var pagos = new java.util.ArrayList<Pago>();
            for (int i=0; i<fechas.size(); i++) pagos.add(Pago.builder().idPago(i+1).fechaHora(fechas.get(i))
                    .estadoPago(i<5 ? EstadoPago.CONFIRMADO : i==5 ? EstadoPago.PENDIENTE : EstadoPago.ANULADO)
                    .monto(BigDecimal.TEN).metodoPago(i==5 ? yape : efectivo).nroOperacion(i==4 ? "HIST-2020" : "OP-"+i)
                    .ordenAtencion(OrdenAtencion.builder().idOrden(i+1).cliente(Cliente.builder().nombreRazon(i==4 ? "Histórico" : "Ana").build()).build()).build());
            when(service.listarPagos()).thenReturn(pagos);
            context.registerBean(FinanzasController.class, () -> new FinanzasController(service, mock(AlertManager.class), CLOCK, FxTestSupport.executor()));
            FxTestSupport.register(context); context.refresh(); loader.setControllerFactory(context::getBean); root = loader.load(); FxTestSupport.await(loader.getController());
        }
        TableView<Pago> tabla() { return (TableView<Pago>) loader.getNamespace().get("tabla"); }
        <T> ComboBox<T> combo(String id) { return (ComboBox<T>) loader.getNamespace().get(id); }
        void periodo(Periodo p) { this.<Periodo>combo("periodo").setValue(p); }
        DatePicker fecha(String id) { return (DatePicker) loader.getNamespace().get(id); }
        TextField texto() { return (TextField) loader.getNamespace().get("buscar"); }
        Button boton(String id) { return (Button) loader.getNamespace().get(id); }
        Label label(String id) { return (Label) loader.getNamespace().get(id); }
        void comprobar(LocalDate desde, LocalDate hasta, int cantidad) {
            assertEquals(desde, fecha("fechaInicio").getValue()); assertEquals(hasta, fecha("fechaFin").getValue());
            assertEquals(cantidad, tabla().getItems().size());
        }
        public void close() { boton("btnLimpiar").fire(); FxTestSupport.awaitAll(); context.close(); }
    }

    static void fx(Accion accion) throws Exception {
        fxValor(() -> { accion.run(); return null; });
    }
    static <T> T fxValor(Callable<T> accion) throws Exception {
        var task = new FutureTask<T>(accion);
        Platform.runLater(task);
        try { return task.get(25, TimeUnit.SECONDS); }
        catch (ExecutionException ex) {
            if (ex.getCause() instanceof AssertionError assertion) throw assertion;
            throw ex;
        }
    }
    interface Accion { void run() throws Exception; }
}
