package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.HistorialProductoController;
import com.gatrix.sistemaGatrix.controller.dialogos.NotificacionesController;
import com.gatrix.sistemaGatrix.controller.global.*;
import com.gatrix.sistemaGatrix.controller.modulos.DashboardController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.*;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** JavaFX, Spring y FXML reales; repositorios y AlertManager simulados. No PostgreSQL. */
class SesionInvalidadaUiTest {
    private static final String MENSAJE = "Tu cuenta ha sido desactivada o tu sesión ya no es válida. Se cerrará la sesión. Contacta al administrador";
    private static final String HISTORIAL = "/views/dialogos/historial-producto.fxml";

    @BeforeAll static void iniciarFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException ex) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    enum Revocacion { CUENTA, EMPLEADO, SIN_SESION, ELIMINADA, SIN_IDENTIDAD }

    @ParameterizedTest @EnumSource(Revocacion.class)
    void distingueSesionInvalidaDePermisoSinConsultarMovimientos(Revocacion motivo) throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.revocar(motivo);
                var error = assertThrows(AccesoDenegadoException.class, () -> f.productos.listarMovimientos(f.producto));
                assertNotEquals(AccesoDenegadoException.class, error.getClass(), "La sesión inválida necesita un tipo distinguible");
                verifyNoInteractions(f.movimientos, f.catalogo);
            }
        });
    }

    @ParameterizedTest @EnumSource(value = Revocacion.class, names = {"CUENTA", "EMPLEADO", "SIN_SESION"})
    void historialRevocadoAdvierteUnaVezYLimpiaSesionTrasAceptar(Revocacion motivo) throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.revocar(motivo);
                var completo = new AtomicBoolean();
                doAnswer(invocacion -> {
                    assertSame(f.escenaInicial, f.stage.getScene(), "No redirigir antes de aceptar la advertencia");
                    if (motivo != Revocacion.SIN_SESION) assertTrue(f.sesion.haySesionActiva());
                    return null;
                }).when(f.alertas).advertencia(any(), anyString(), eq(MENSAJE));
                assertDoesNotThrow(() -> DialogManager.<HistorialProductoController>show(HISTORIAL, c -> {
                    c.configure(f.producto);
                    completo.set(true);
                }));
                assertFalse(completo.get());
                f.comprobarLogout();
                verifyNoInteractions(f.movimientos, f.catalogo);
            }
        });
    }

    @Test void cuentaActivaAbreHistorialConNormalidad() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                var historial = DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto));
                assertNotNull(historial);
                assertTrue(f.sesion.haySesionActiva());
                assertTrue(Window.getWindows().stream().anyMatch(w -> w instanceof Stage s && s.getOwner() == f.stage));
                verify(f.movimientos).findByProducto_IdProductoOrderByFechaHoraDesc(7);
                verifyNoInteractions(f.alertas);
            }
        });
    }

    @Test void faltaDePermisosAdvierteSinCerrarSesion() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.usuario.getEmpleado().setCargo(Cargo.RECEPCIONISTA);
                assertDoesNotThrow(() -> DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto)));
                assertTrue(f.sesion.haySesionActiva());
                assertSame(f.escenaInicial, f.stage.getScene());
                verify(f.alertas).advertencia(any(), anyString(), contains("permisos"));
                verifyNoInteractions(f.movimientos, f.catalogo);
            }
        });
    }

    @Test void fxmlEnvuelveDenegacionDuranteInitializeSinEscaparNiContinuarCarga() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.revocar(Revocacion.CUENTA);
                var configurado = new AtomicBoolean();
                assertDoesNotThrow(() -> DialogManager.show("/views/sesion-invalida-test.fxml", c -> configurado.set(true)));
                assertFalse(configurado.get());
                f.comprobarLogout();
                verifyNoInteractions(f.movimientos, f.catalogo);
            }
        });
    }

    @Test void eventoDirectoDeModuloSeGestionaEnLimiteCompartido() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                assertTrue(Navigator.showShell("/views/modulos/dashboard.fxml"));
                var boton = new Button("Consulta protegida");
                ((BorderPane) f.stage.getScene().getRoot()).setBottom(boton);
                boton.setOnAction(evento -> f.productos.listarMovimientos(f.producto));
                f.revocar(Revocacion.CUENTA);
                clearInvocations(f.catalogo, f.movimientos);
                assertDoesNotThrow(boton::fire);
                f.comprobarLogout();
                verifyNoInteractions(f.catalogo, f.movimientos);
            }
        });
    }

    @Test void navegacionRevocadaVuelveALoginEnLugarDeConservarShell() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.revocar(Revocacion.CUENTA);
                assertFalse(Navigator.showShell("/views/modulos/dashboard.fxml"));
                f.comprobarLogout();
            }
        });
    }

    @Test void alertaReentranteNoDuplicaAvisoNiReabreDialogos() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.revocar(Revocacion.CUENTA);
                doAnswer(invocacion -> {
                    assertDoesNotThrow(() -> DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto)));
                    return null;
                }).when(f.alertas).advertencia(any(), anyString(), eq(MENSAJE));
                assertDoesNotThrow(() -> DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto)));
                f.comprobarLogout();
            }
        });
    }

    @Test void errorTecnicoDeDialogoNoSeConvierteEnSesionInvalida() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                when(f.movimientos.findByProducto_IdProductoOrderByFechaHoraDesc(7))
                        .thenThrow(new IllegalStateException("Error técnico simulado"));
                assertThrows(RuntimeException.class, () -> DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto)));
                assertTrue(f.sesion.haySesionActiva());
                assertSame(f.escenaInicial, f.stage.getScene());
                verifyNoInteractions(f.alertas);
            }
        });
    }

    @Test void notificacionesNoContinuaAbriendoDialogoSiInitializeYaGestionoLaRevocacion() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.revocar(Revocacion.CUENTA);
                assertNull(DialogManager.show("/views/dialogos/notificaciones.fxml", null));
                f.comprobarLogout();
            }
        });
    }

    @Test void dashboardNoReemplazaLoginSiLaCuentaSeRevocaDuranteLaCarga() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                when(f.contexto.getBean(AtencionService.class).contarServiciosHoy()).thenAnswer(invocacion -> {
                    f.revocar(Revocacion.CUENTA);
                    return 0L;
                });
                assertTrue(Navigator.showShell("/views/modulos/dashboard.fxml"), "La vista se abre con carga pendiente");
                FxTestSupport.awaitAll();
                f.comprobarLogout();
            }
        });
    }

    @Test void respaldoDeCallbacksReconoceAutorizacionYEvitaDelegarCausasPrivadas() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                var hilo = Thread.currentThread();
                var anterior = hilo.getUncaughtExceptionHandler();
                var recibido = new java.util.concurrent.atomic.AtomicReference<Throwable>();
                try {
                    hilo.setUncaughtExceptionHandler((t, e) -> recibido.set(e));
                    f.contexto.getBean(AutorizacionUi.class).instalarEnHiloFx();
                    var tecnico = new IllegalStateException("Fallo técnico simulado");
                    hilo.getUncaughtExceptionHandler().uncaughtException(hilo, tecnico);
                    assertNull(recibido.get(), "El handler anterior podría imprimir la causa sin sanitizar");
                    verify(f.alertas).error(any(), anyString(), contains("Revisa el registro"));
                    clearInvocations(f.alertas);
                    f.revocar(Revocacion.CUENTA);
                    var error = assertThrows(AccesoDenegadoException.class, () -> f.productos.listarMovimientos(f.producto));
                    hilo.getUncaughtExceptionHandler().uncaughtException(hilo, new RuntimeException(
                            new java.lang.reflect.InvocationTargetException(new javafx.fxml.LoadException(error))));
                    f.comprobarLogout();
                } finally {
                    hilo.setUncaughtExceptionHandler(anterior);
                }
            }
        });
    }

    @Test void logoutCierraDialogosAbiertosYVentanasHijasAnidadas() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto));
                var existente = (Stage) Window.getWindows().stream()
                        .filter(w -> w instanceof Stage s && s.getOwner() == f.stage).findFirst().orElseThrow();
                var hija = new Stage();
                hija.initOwner(existente);
                hija.setScene(new Scene(new StackPane(), 100, 100));
                hija.setOpacity(0);
                hija.show();
                f.revocar(Revocacion.CUENTA);
                clearInvocations(f.movimientos, f.catalogo);
                assertNull(DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto)));
                assertFalse(existente.isShowing());
                assertFalse(hija.isShowing());
                f.comprobarLogout();
                verifyNoInteractions(f.movimientos, f.catalogo);
            }
        });
    }

    @Test void nuevaSesionPuedeEntrarSinReutilizarShellAnteriorNiRepetirAviso() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                f.revocar(Revocacion.CUENTA);
                DialogManager.<HistorialProductoController>show(HISTORIAL, c -> c.configure(f.producto));
                f.comprobarLogout();
                var login = f.stage.getScene();
                f.usuario.setActivo(true);
                f.sesion.setUsuarioActual(f.usuario);
                assertTrue(Navigator.showShell("/views/modulos/dashboard.fxml"));
                assertNotSame(login, f.stage.getScene());
                assertTrue(f.sesion.haySesionActiva());
                verify(f.alertas, times(1)).advertencia(any(), anyString(), eq(MENSAJE));
            }
        });
    }

    @Test void eventoTecnicoMuestraErrorDiferenciadoSinCerrarSesion() throws Exception {
        enFx(() -> {
            try (var f = new Vista()) {
                assertTrue(Navigator.showShell("/views/modulos/dashboard.fxml"));
                var escena = f.stage.getScene();
                var boton = new Button("Acción técnica");
                ((BorderPane) escena.getRoot()).setBottom(boton);
                boton.setOnAction(evento -> { throw new IllegalStateException("Fallo técnico simulado"); });
                assertDoesNotThrow(boton::fire);
                assertSame(escena, f.stage.getScene());
                assertTrue(f.sesion.haySesionActiva());
                verify(f.alertas).error(any(), anyString(), anyString());
                verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
            }
        });
    }

    private static final class Vista implements AutoCloseable {
        final AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext();
        final SesionManager sesion = new SesionManager();
        final AlertManager alertas = mock(AlertManager.class);
        final UsuarioRepository usuarios = mock(UsuarioRepository.class);
        final MovimientoInventarioRepository movimientos = mock(MovimientoInventarioRepository.class);
        final ProductoRepository catalogo = mock(ProductoRepository.class);
        final ProductoService productos;
        final Usuario usuario = Usuario.builder().idUsuario(1).activo(true)
                .empleado(Empleado.builder().activo(true).cargo(Cargo.OPERARIO).build()).build();
        final Producto producto = Producto.builder().idProducto(7).nombre("Producto sintético").build();
        final Stage stage = new Stage();
        final Scene escenaInicial = new Scene(new StackPane(), 1080, 680);
        final Stage stageAnterior = Navigator.stage();
        final org.springframework.context.ApplicationContext contextoAnterior = Navigator.getApplicationContext();
        final Object dialogosAnteriores;
        final Object shellAnterior;

        Vista() throws Exception {
            dialogosAnteriores = campo(DialogManager.class, "applicationContext").get(null);
            shellAnterior = campo(Navigator.class, "shell").get(null);
            sesion.setUsuarioActual(usuario);
            when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(usuario));
            productos = new ProductoService(catalogo, movimientos, new AccesoService(sesion, usuarios));
            contexto.getBeanFactory().registerSingleton("sesion", sesion);
            contexto.getBeanFactory().registerSingleton("alertas", alertas);
            contexto.getBeanFactory().registerSingleton("acceso", new AccesoService(sesion, usuarios));
            contexto.getBeanFactory().registerSingleton("productos", productos);
            contexto.getBeanFactory().registerSingleton("auth", mock(AuthService.class));
            contexto.getBeanFactory().registerSingleton("atencion", mock(AtencionService.class));
            contexto.getBeanFactory().registerSingleton("avisos", new NotificacionesService(
                    contexto.getBeanFactory().getBean(AccesoService.class), catalogo,
                    mock(OrdenAtencionRepository.class), java.time.Clock.systemDefaultZone()));
            var pagos = mock(PagoService.class);
            when(pagos.totalIngresosHoy()).thenReturn(BigDecimal.ZERO);
            contexto.getBeanFactory().registerSingleton("pagos", pagos);
            contexto.getBeanFactory().registerSingleton("actividad", mock(com.gatrix.sistemaGatrix.model.service.ActividadRecienteService.class));
            contexto.register(LoginController.class, ShellController.class, DashboardController.class,
                    HistorialProductoController.class, NotificacionesController.class, FalloInitializeController.class);
            contexto.scan("com.gatrix.sistemaGatrix.util.navigation");
            FxTestSupport.register(contexto); contexto.refresh();
            Navigator.init(stage);
            Navigator.setApplicationContext(contexto);
            DialogManager.setApplicationContext(contexto);
            campo(Navigator.class, "shell").set(null, null);
            stage.setScene(escenaInicial);
            stage.setOpacity(0);
            stage.show();
        }

        void revocar(Revocacion motivo) {
            switch (motivo) {
                case CUENTA -> usuario.setActivo(false);
                case EMPLEADO -> usuario.getEmpleado().setActivo(false);
                case SIN_SESION -> sesion.cerrarSesion();
                case ELIMINADA -> when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.empty());
                case SIN_IDENTIDAD -> sesion.setUsuarioActual(Usuario.builder().build());
            }
        }

        void comprobarLogout() throws Exception {
            assertFalse(sesion.haySesionActiva());
            assertNotSame(escenaInicial, stage.getScene());
            assertNotNull(stage.getScene().lookup("#txtUsuario"), "Debe mostrarse el FXML real de Login");
            assertNull(campo(Navigator.class, "shell").get(null));
            assertFalse(Window.getWindows().stream().anyMatch(w -> w instanceof Stage s && s.getOwner() == stage));
            verify(alertas, times(1)).advertencia(any(), anyString(), eq(MENSAJE));
            verify(alertas, never()).error(any(), anyString(), anyString());
        }

        @Override public void close() throws Exception {
            for (Window ventana : List.copyOf(Window.getWindows())) {
                if (ventana instanceof Stage hija && hija.getOwner() == stage) hija.close();
            }
            stage.close();
            if (stageAnterior != null) Navigator.init(stageAnterior);
            else campo(Navigator.class, "stage").set(null, null);
            Navigator.setApplicationContext(contextoAnterior);
            DialogManager.setApplicationContext((org.springframework.context.ApplicationContext) dialogosAnteriores);
            campo(Navigator.class, "shell").set(null, shellAnterior);
            contexto.close();
        }
    }

    private static Field campo(Class<?> tipo, String nombre) throws Exception {
        Field campo = tipo.getDeclaredField(nombre);
        campo.setAccessible(true);
        return campo;
    }

    private static void enFx(Accion accion) throws Exception {
        var tarea = new FutureTask<Void>(() -> { accion.run(); return null; });
        Platform.runLater(tarea);
        try { tarea.get(30, TimeUnit.SECONDS); }
        catch (ExecutionException ex) {
            if (ex.getCause() instanceof AssertionError fallo) throw fallo;
            throw ex;
        }
    }
    interface Accion { void run() throws Exception; }
}
