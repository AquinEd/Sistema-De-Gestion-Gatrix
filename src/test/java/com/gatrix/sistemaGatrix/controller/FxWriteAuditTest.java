package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.BoletaInternaController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXMLLoader;
import javafx.stage.FileChooser;
import org.junit.jupiter.api.*;
import java.io.File;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FxWriteAuditTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    @Test void guardarProductoNoBloqueaEventos() throws Exception {
        var probe = new Probe();
        AtomicReference<GuardadoFormularioTest.Fixture> fixture = new AtomicReference<>();
        FinanzasFiltrosTest.fx(() -> {
            var f = new GuardadoFormularioTest.Fixture("producto-form");
            fixture.set(f); f.configurar(null); f.completar(); f.stage.show();
            doAnswer(inv -> { probe.esperar(); return null; }).when(f.productos).guardarProducto(any());
        });
        try {
            probe.medir("guardar-producto", () -> {
                try (var avisos = mockStatic(AlmacenAvisos.class)) {
                    fixture.get().confirmar(avisos); fixture.get().guardar();
                }
            });
        } finally { FinanzasFiltrosTest.fx(() -> fixture.get().close()); }
    }

    @Test void exportarWordNoBloqueaEventos() throws Exception {
        var probe = new Probe();
        var exporter = mock(ComprobanteExportacionService.class);
        var service = mock(ComprobanteService.class);
        var alertas = mock(AlertManager.class);
        var controller = new BoletaInternaController(mock(AccesoService.class), service, exporter, alertas, FxTestSupport.executor());
        var datos = new ComprobanteService.DatosComprobante(5, 2, "OP-5", "", "Pendiente", TipoComprobante.BOLETA,
                null, "Cliente", "DNI: 12345678", "Auto", "ABC123", "Efectivo", java.util.List.of(),
                java.math.BigDecimal.TEN, java.math.BigDecimal.ZERO, java.math.BigDecimal.TEN, false);
        when(service.vistaPrevia(anyInt(), any())).thenReturn(datos);
        when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
        when(exporter.exportar(anyInt(), any(), any())).thenAnswer(inv -> { probe.esperar(); return datos; });
        FinanzasFiltrosTest.fx(() -> {
            var loader = new FXMLLoader(getClass().getResource("/views/dialogos/boleta-interna.fxml"));
            loader.setControllerFactory(t -> controller); loader.load();
            controller.configure(Pago.builder().idPago(5).build());
            FxTestSupport.await(controller);
        });
        probe.medir("exportar-word", () -> {
            try (var chooser = mockConstruction(FileChooser.class, (m, c) -> {
                when(m.getExtensionFilters()).thenReturn(FXCollections.observableArrayList());
                when(m.showSaveDialog(any())).thenReturn(new File("target/fx-audit-no-escrito.docx"));
            })) { invocar(controller, "guardarWord"); FxTestSupport.await(controller); }
        });
        verify(exporter, times(1)).exportar(anyInt(), any(), any());
    }

    static void invocar(Object objeto, String metodo) {
        try { var m = objeto.getClass().getDeclaredMethod(metodo); m.setAccessible(true); m.invoke(objeto); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    static class Probe {
        final CountDownLatch entrada = new CountDownLatch(1), liberar = new CountDownLatch(1), latido = new CountDownLatch(1);
        final AtomicBoolean hiloFx = new AtomicBoolean();
        final AtomicLong duracion = new AtomicLong();
        void esperar() throws Exception {
            hiloFx.set(Platform.isFxApplicationThread()); long inicio = System.nanoTime(); entrada.countDown();
            try { assertTrue(liberar.await(5, TimeUnit.SECONDS)); }
            finally { duracion.set(System.nanoTime() - inicio); }
        }
        void medir(String operacion, Runnable inicio) throws Exception {
            var terminada = new CompletableFuture<Void>();
            Platform.runLater(() -> { try { inicio.run(); terminada.complete(null); }
                catch (Throwable e) { terminada.completeExceptionally(e); } });
            boolean responde;
            try {
                assertTrue(entrada.await(15, TimeUnit.SECONDS));
                long hasta = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(350);
                Platform.runLater(latido::countDown);
                responde = latido.await(350, TimeUnit.MILLISECONDS);
                while (System.nanoTime() < hasta) java.util.concurrent.locks.LockSupport.parkNanos(hasta - System.nanoTime());
            } finally { liberar.countDown(); }
            terminada.get(10, TimeUnit.SECONDS);
            assertTrue(latido.await(5, TimeUnit.SECONDS));
            System.out.printf("FX-AUDIT operacion=%s servicioEnFx=%s esperaMs=%.1f latidoDuranteEspera=%s%n",
                    operacion, hiloFx.get(), duracion.get() / 1_000_000.0, responde);
            assertTrue(responde, "FX bloqueado durante " + operacion);
            assertFalse(hiloFx.get());
        }
    }
}
