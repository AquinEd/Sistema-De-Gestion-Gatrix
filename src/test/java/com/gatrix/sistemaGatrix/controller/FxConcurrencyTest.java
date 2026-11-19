package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.concurrent.*;
import javafx.application.Platform;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;

import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.fx;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FxConcurrencyTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }
    private static final Consumer<Throwable> SIN_ERROR = e -> { throw new AssertionError(e); };

    @Test void lecturaAntiguaNoReemplazaLaNuevaAunqueElServicioIgnoreLaCancelacion() throws Exception {
        try (var executor = new FxExecutor(new SesionManager())) {
            var request = new FxRequest(executor);
            var entrada = new CountDownLatch(1); var liberar = new CountDownLatch(1); var retorno = new CountDownLatch(1);
            var presentada = new CompletableFuture<String>(); var valores = new CopyOnWriteArrayList<String>();
            try {
                fx(() -> request.read(() -> {
                    assertFalse(Platform.isFxApplicationThread()); entrada.countDown();
                    try { assertTrue(liberar.await(5, TimeUnit.SECONDS)); return "antigua"; }
                    finally { retorno.countDown(); }
                }, valores::add, SIN_ERROR));
                assertTrue(entrada.await(5, TimeUnit.SECONDS));
                fx(() -> request.read(() -> "nueva", v -> {
                    assertTrue(Platform.isFxApplicationThread()); valores.add(v); presentada.complete(v);
                }, SIN_ERROR));
                assertEquals("nueva", presentada.get(5, TimeUnit.SECONDS));
            } finally { liberar.countDown(); }
            assertTrue(retorno.await(5, TimeUnit.SECONDS));
            fx(() -> { assertEquals(List.of("nueva"), valores); request.close(); });
        }
    }

    @Test void cerrarLecturaNoPublicaNiAlertaDespuesDeOcultarLaVista() throws Exception {
        try (var executor = new FxExecutor(new SesionManager())) {
            var request = new FxRequest(executor); var entrada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
            var callbacks = new AtomicInteger();
            try {
                fx(() -> request.read(() -> { entrada.countDown(); liberar.await(5, TimeUnit.SECONDS); return 1; },
                        v -> callbacks.incrementAndGet(), e -> callbacks.incrementAndGet()));
                assertTrue(entrada.await(5, TimeUnit.SECONDS));
                fx(() -> { request.close(); assertFalse(request.isBusy()); });
            } finally { liberar.countDown(); }
            executor.close();
            fx(() -> assertEquals(0, callbacks.get()));
        }
    }

    @Test void escrituraNoSeDuplicaNiSeCancelaConCloseODiscard() throws Exception {
        try (var executor = new FxExecutor(new SesionManager())) {
            var request = new FxRequest(executor); var entrada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
            var confirmado = new CompletableFuture<Integer>(); var llamadas = new AtomicInteger();
            try {
                fx(() -> assertTrue(request.write(() -> {
                    assertFalse(Platform.isFxApplicationThread()); llamadas.incrementAndGet(); entrada.countDown();
                    assertTrue(liberar.await(5, TimeUnit.SECONDS)); return 7;
                }, confirmado::complete, confirmado::completeExceptionally)));
                assertTrue(entrada.await(5, TimeUnit.SECONDS));
                fx(() -> {
                    assertTrue(request.isBusy()); assertTrue(executor.hasWrites());
                    assertFalse(request.write(() -> { llamadas.incrementAndGet(); return 8; }, confirmado::complete, SIN_ERROR));
                    request.close(); request.discard(); assertTrue(request.isBusy());
                    assertThrows(IllegalStateException.class, () -> request.read(() -> 9, v -> {}, SIN_ERROR));
                });
            } finally { liberar.countDown(); }
            assertEquals(7, confirmado.get(5, TimeUnit.SECONDS));
            fx(() -> { assertFalse(request.isBusy()); assertFalse(executor.hasWrites()); request.close(); });
            assertEquals(1, llamadas.get());
        }
    }

    @Test void errorRestauraEstadoYPermiteUnaNuevaOperacionExplicita() throws Exception {
        try (var executor = new FxExecutor(new SesionManager())) {
            var request = new FxRequest(executor); var error = new CompletableFuture<Throwable>();
            fx(() -> request.write(() -> { throw new IllegalArgumentException("Dato inválido"); }, v -> fail(), error::complete));
            assertInstanceOf(IllegalArgumentException.class, error.get(5, TimeUnit.SECONDS));
            var ok = new CompletableFuture<Integer>();
            fx(() -> {
                assertFalse(request.isBusy()); assertFalse(executor.hasWrites());
                assertTrue(request.write(() -> 1, ok::complete, SIN_ERROR));
            });
            assertEquals(1, ok.get(5, TimeUnit.SECONDS));
            fx(request::close);
        }
    }

    @ParameterizedTest @EnumSource(Cargo.class)
    void servicioRevalidaElCargoEnElTrabajadorAntesDelRepositorio(Cargo cargo) throws Exception {
        var sesion = new SesionManager(); var usuarios = mock(UsuarioRepository.class);
        var actor = Usuario.builder().idUsuario(1).activo(true)
                .empleado(Empleado.builder().idEmpleado(1).activo(true).cargo(cargo).build()).build();
        sesion.setUsuarioActual(actor);
        when(usuarios.findActualConEmpleado(1)).thenAnswer(inv -> {
            assertFalse(Platform.isFxApplicationThread()); return Optional.of(actor);
        });
        var productos = mock(ProductoRepository.class);
        var service = new ProductoService(productos, mock(MovimientoInventarioRepository.class), new AccesoService(sesion, usuarios));
        try (var executor = new FxExecutor(sesion)) {
            var request = new FxRequest(executor); var resultado = new CompletableFuture<Object>();
            fx(() -> request.read(service::listarProductos, resultado::complete, resultado::complete));
            Object valor = resultado.get(5, TimeUnit.SECONDS);
            if (cargo == Cargo.RECEPCIONISTA) {
                assertInstanceOf(AccesoDenegadoException.class, valor); verifyNoInteractions(productos);
            } else { assertEquals(List.of(), valor); verify(productos).findAllByOrderByNombreAsc(); }
            verify(usuarios).findActualConEmpleado(1);
            fx(request::close);
        }
    }

    @Test void colaAcotadaRechazaSinEjecutarEnFxYNingunHiloSobreviveAlCierre() throws Exception {
        var executor = new FxExecutor(new SesionManager());
        var cuatro = new CountDownLatch(4); var liberar = new CountDownLatch(1);
        var actuales = new AtomicInteger(); var maximo = new AtomicInteger(); var llamadas = new AtomicInteger();
        Runnable trabajo = () -> {
            assertFalse(Platform.isFxApplicationThread()); llamadas.incrementAndGet();
            maximo.accumulateAndGet(actuales.incrementAndGet(), Math::max); cuatro.countDown();
            try { liberar.await(5, TimeUnit.SECONDS); }
            catch (InterruptedException e) { throw new AssertionError(e); }
            finally { actuales.decrementAndGet(); }
        };
        try {
            for (int i = 0; i < 4; i++) executor.execute(trabajo);
            assertTrue(cuatro.await(5, TimeUnit.SECONDS));
            for (int i = 0; i < 32; i++) executor.execute(trabajo);
            var request = new FxRequest(executor); var rechazo = new AtomicReference<Throwable>();
            fx(() -> {
                request.write(() -> { fail("No debe ejecutarse al rechazar"); return null; }, v -> fail(), rechazo::set);
                assertInstanceOf(RejectedExecutionException.class, rechazo.get());
                assertFalse(request.isBusy()); assertFalse(executor.hasWrites()); request.close();
            });
        } finally { liberar.countDown(); executor.close(); }
        assertEquals(4, maximo.get()); assertEquals(36, llamadas.get());
        assertEquals(0, actuales.get()); assertThrows(RejectedExecutionException.class, () -> executor.execute(trabajo));
    }

    @Test void unaLecturaDeLaSesionAnteriorNoPresentaDatosNiInvalidaLaNueva() throws Exception {
        var sesion = new SesionManager(); sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
        try (var executor = new FxExecutor(sesion)) {
            var request = new FxRequest(executor); var entrada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
            var callbacks = new AtomicInteger();
            try {
                fx(() -> request.read(() -> {
                    entrada.countDown(); liberar.await(5, TimeUnit.SECONDS); throw new SesionInvalidaException("Anterior");
                }, v -> callbacks.incrementAndGet(), e -> callbacks.incrementAndGet()));
                assertTrue(entrada.await(5, TimeUnit.SECONDS));
                sesion.setUsuarioActual(Usuario.builder().idUsuario(2).build());
            } finally { liberar.countDown(); }
            executor.close();
            fx(() -> { assertEquals(0, callbacks.get()); request.close(); });
        }
    }

    @Test void unaEscrituraEncoladaNoEmpiezaConLaIdentidadDeOtraSesion() throws Exception {
        var sesion = new SesionManager(); sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
        var entrada = new CountDownLatch(4); var liberar = new CountDownLatch(1); var llamadas = new AtomicInteger();
        try (var executor = new FxExecutor(sesion)) {
            try {
                for (int i = 0; i < 4; i++) executor.execute(() -> {
                    entrada.countDown();
                    try { liberar.await(5, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new AssertionError(e); }
                });
                assertTrue(entrada.await(5, TimeUnit.SECONDS));
                var request = new FxRequest(executor); var error = new CompletableFuture<Throwable>();
                fx(() -> request.write(llamadas::incrementAndGet, v -> fail("No debe iniciar"), error::complete));
                sesion.setUsuarioActual(Usuario.builder().idUsuario(2).build()); liberar.countDown();
                assertInstanceOf(FxExecutor.SesionCambiadaException.class, error.get(5, TimeUnit.SECONDS));
                assertEquals(0, llamadas.get());
                fx(() -> { assertFalse(request.isBusy()); assertFalse(executor.hasWrites()); request.close(); });
            } finally { liberar.countDown(); }
        }
    }

    @Test void loginEsperaLaConfirmacionDeUnaEscrituraDeLaSesionAnterior() throws Exception {
        fx(() -> {
            var auth = mock(com.gatrix.sistemaGatrix.model.service.AuthService.class);
            var controller = new com.gatrix.sistemaGatrix.controller.global.LoginController(auth, new SesionManager(),
                    mock(com.gatrix.sistemaGatrix.util.alert.AlertManager.class));
            try (var nav = mockStatic(com.gatrix.sistemaGatrix.util.navigation.Navigator.class)) {
                nav.when(com.gatrix.sistemaGatrix.util.navigation.Navigator::hayEscriturasPendientes).thenReturn(true);
                var loader = new javafx.fxml.FXMLLoader(getClass().getResource("/views/global/login.fxml"));
                loader.setControllerFactory(t -> controller); loader.load();
                ((javafx.scene.control.TextField) loader.getNamespace().get("txtUsuario")).setText("sintetico");
                ((javafx.scene.control.PasswordField) loader.getNamespace().get("txtPassword")).setText("sintetico");
                FxWriteAuditTest.invocar(controller, "ingresar");
                assertTrue(((javafx.scene.control.Label) loader.getNamespace().get("errorUsuario")).getText().contains("confirmación"));
                verifyNoInteractions(auth);
            }
        });
    }
}
