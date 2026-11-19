package com.gatrix.sistemaGatrix.controller;

import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.stage.WindowEvent;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.fx;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FxProductoConcurrencyTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    @Test void formularioMuestraCargaNoDuplicaNiCierraUnaEscrituraYConservaElExitoTrasFalloVisual() throws Exception {
        var entrada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
        var fixture = new AtomicReference<GuardadoFormularioTest.Fixture>();
        var avisos = new AtomicReference<MockedStatic<AlmacenAvisos>>();
        var callbacks = new AtomicInteger();
        try {
            fx(() -> {
                var f = new GuardadoFormularioTest.Fixture("producto-form"); fixture.set(f);
                avisos.set(mockStatic(AlmacenAvisos.class)); f.confirmar(avisos.get());
                f.configurar(() -> { callbacks.incrementAndGet(); throw new IllegalStateException("Fallo visual controlado"); });
                f.completar(); f.stage.show();
                doAnswer(inv -> {
                    assertFalse(Platform.isFxApplicationThread()); entrada.countDown();
                    assertTrue(liberar.await(5, TimeUnit.SECONDS)); return null;
                }).when(f.productos).guardarProducto(any());
                FxWriteAuditTest.invocar(f.controller, "guardar");
            });
            assertTrue(entrada.await(5, TimeUnit.SECONDS));
            fx(() -> {
                var f = fixture.get();
                assertTrue(((Button) f.loader.getNamespace().get("btnGuardar")).isDisabled());
                assertTrue(((Button) f.loader.getNamespace().get("btnCancelar")).isDisabled());
                assertTrue(f.error().contains("Guardando"));
                FxWriteAuditTest.invocar(f.controller, "guardar");
                f.stage.fireEvent(new WindowEvent(f.stage, WindowEvent.WINDOW_CLOSE_REQUEST));
                assertTrue(f.stage.isShowing()); f.unaEscritura();
            });
            liberar.countDown();
            fx(() -> {
                var f = fixture.get(); FxTestSupport.await(f.controller);
                assertFalse(f.stage.isShowing()); f.unaEscritura(); assertEquals(1, callbacks.get());
                FxWriteAuditTest.invocar(f.controller, "guardar"); f.unaEscritura();
                avisos.get().verify(() -> AlmacenAvisos.advertencia(any(), eq("Producto guardado"), contains("se guardó")));
            });
        } finally {
            liberar.countDown();
            fx(() -> {
                if (fixture.get() != null) { FxTestSupport.await(fixture.get().controller); fixture.get().close(); }
                if (avisos.get() != null) avisos.get().close();
            });
        }
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void rechazoConservaCamposYCommitInciertoNoPermiteReenvio(boolean incierto) throws Exception {
        fx(() -> {
            try (var f = new GuardadoFormularioTest.Fixture("producto-form"); var avisos = mockStatic(AlmacenAvisos.class)) {
                f.confirmar(avisos); f.configurar(() -> fail("No debe anunciar un guardado confirmado"));
                f.completar(); f.stage.show(); var antes = f.textos();
                f.fallo(incierto ? new TransactionSystemException("Commit incierto controlado")
                        : new IllegalArgumentException("Corrige el nombre"));
                f.guardar();
                assertEquals(antes, f.textos()); assertTrue(f.stage.isShowing()); f.unaEscritura();
                var guardar = (Button) f.loader.getNamespace().get("btnGuardar");
                assertEquals(incierto, guardar.isDisabled());
                if (incierto) {
                    assertTrue(f.error().contains("Verifica")); f.guardar(); f.unaEscritura();
                } else {
                    assertTrue(f.error().contains("Corrige")); f.fallo(null); f.configurar(null); f.guardar();
                    assertEquals(2, f.escrituras()); assertFalse(f.stage.isShowing());
                }
            }
        });
    }

    @Test void proxyTransaccionalConfirmaEnElTrabajadorSinTransaccionEnFx() throws Exception {
        fx(() -> {
            try (var f = new ProductoFlujoLimitesTest.Vista(false); var avisos = mockStatic(AlmacenAvisos.class)) {
                avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                var hilo = new AtomicReference<Thread>();
                when(f.productos.saveAndFlush(any())).thenAnswer(inv -> {
                    hilo.set(Thread.currentThread());
                    assertFalse(Platform.isFxApplicationThread());
                    assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                    return inv.getArgument(0);
                });
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
                f.nombre().setText("Producto sintético"); f.guardar().fire(); FxTestSupport.awaitAll();
                assertNotNull(hilo.get()); assertEquals(1, f.tx.commits);
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
                assertFalse(f.stage.isShowing()); verify(f.productos, times(1)).saveAndFlush(any());
            }
        });
    }

    @Test void cerrarProductoDuranteLecturaNoPublicaCategoriasSobreLaVentanaCerrada() throws Exception {
        var entrada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
        var productos = mock(com.gatrix.sistemaGatrix.model.service.ProductoService.class);
        when(productos.listarCategoriasParaFormulario()).thenAnswer(inv -> {
            entrada.countDown(); assertTrue(liberar.await(5, TimeUnit.SECONDS)); return java.util.List.of("Categoría tardía");
        });
        var stage = new AtomicReference<javafx.stage.Stage>();
        var loader = new AtomicReference<javafx.fxml.FXMLLoader>();
        try (var executor = new com.gatrix.sistemaGatrix.util.concurrent.FxExecutor(new com.gatrix.sistemaGatrix.security.SesionManager())) {
            try {
                fx(() -> {
                    var factory = mock(com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory.class);
                    when(factory.create()).thenReturn(new com.gatrix.sistemaGatrix.util.validation.FormValidationSession());
                    var controller = new com.gatrix.sistemaGatrix.controller.formularios.ProductoFormController(productos, factory, executor);
                    var fxml = new javafx.fxml.FXMLLoader(getClass().getResource("/views/formularios/producto-form.fxml"));
                    loader.set(fxml); fxml.setControllerFactory(t -> controller);
                    var ventana = new javafx.stage.Stage(); stage.set(ventana);
                    ventana.setScene(new javafx.scene.Scene(fxml.load())); controller.setDialogStage(ventana);
                    controller.configure(null, null); ventana.show();
                });
                assertTrue(entrada.await(5, TimeUnit.SECONDS));
                fx(() -> { stage.get().close(); assertFalse(FxTestSupport.isBusy(loader.get().getController())); });
            } finally { liberar.countDown(); executor.close(); }
            fx(() -> {
                var categorias = (javafx.scene.control.ComboBox<?>) loader.get().getNamespace().get("categoria");
                assertFalse(categorias.getItems().contains("Categoría tardía"));
                assertFalse(stage.get().isShowing());
            });
        }
    }
}
