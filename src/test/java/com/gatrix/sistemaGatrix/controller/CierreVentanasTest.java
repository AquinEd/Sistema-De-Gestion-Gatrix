package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.global.*;
import com.gatrix.sistemaGatrix.controller.usuario.PerfilController;
import com.gatrix.sistemaGatrix.controller.modulos.DashboardController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.SesionInvalidaException;
import com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.stage.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.List;
import java.math.BigDecimal;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static com.gatrix.sistemaGatrix.controller.LoginVentanasTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Confirmaciones nativas y ciclo de vida real, sin Spring Boot ni PostgreSQL. */
class CierreVentanasTest {
    @BeforeAll static void iniciar() throws Exception { LoginVentanasTest.iniciar(); }

    private static Usuario usuario(String nombre) {
        var empleado = new Empleado(); empleado.setActivo(true); empleado.setCargo(Cargo.ADMINISTRADOR);
        empleado.setNombres(nombre); empleado.setApellidos("Prueba");
        var usuario = new Usuario(); usuario.setNombreUsuario(nombre); usuario.setActivo(true); usuario.setEmpleado(empleado);
        return usuario;
    }
    private static void shell(Vista v) throws Exception {
        v.context.registerBean(ShellController.class, () -> new ShellController(v.sesion, mock(AccesoService.class), v.context.getBean(AlertManager.class), mock(com.gatrix.sistemaGatrix.model.service.NotificacionesService.class)), bd -> bd.setScope("prototype"));
        v.context.registerBean(SplashController.class, SplashController::new, bd -> bd.setScope("prototype"));
        var pagos = mock(PagoService.class); when(pagos.totalIngresosHoy()).thenReturn(BigDecimal.ZERO);
        v.context.registerBean(DashboardController.class, () -> new DashboardController(mock(AtencionService.class), mock(ProductoService.class), pagos, v.context.getBean(AlertManager.class), mock(com.gatrix.sistemaGatrix.model.service.ActividadRecienteService.class), FxTestSupport.executor()));
        var loader = new FXMLLoader(CierreVentanasTest.class.getResource("/views/global/shell.fxml"));
        loader.setControllerFactory(v.context::getBean);
        v.stage.setScene(new Scene(loader.load(), 1080, 680));
    }
    private static void responder(Window owner, String accion, AtomicReference<Throwable> fallo) {
        Platform.runLater(() -> {
            Stage dialogo = null;
            try {
                dialogo = (Stage)List.copyOf(Window.getWindows()).stream()
                        .filter(w -> w instanceof Stage s && s.getOwner() == owner).findFirst().orElseThrow();
                var pane = (DialogPane)dialogo.getScene().getRoot();
                if (accion.equals("X")) Event.fireEvent(dialogo, new WindowEvent(dialogo, WindowEvent.WINDOW_CLOSE_REQUEST));
                else {
                    var tipo = pane.getButtonTypes().stream().filter(b -> b.getText().equals(accion)).findFirst().orElseThrow();
                    ((Button)pane.lookupButton(tipo)).fire(); FxTestSupport.awaitAll();
                }
            } catch (Throwable e) { fallo.set(e); if (dialogo != null) dialogo.hide(); }
        });
    }
    @ParameterizedTest @ValueSource(strings = {"Sí", "No", "X"})
    void logoutDesdePerfilConRespuestaNativa(String respuesta) throws Exception {
        Vista v = fx(Vista::new);
        var fallo = new AtomicReference<Throwable>();
        try {
            var antes = fx(() -> {
                v.context.registerBean(AlertManager.class); v.sesion.setUsuarioActual(usuario("primera")); shell(v);
                var perfil = new PerfilController(v.sesion);
                var dialogo = new Stage(); dialogo.initOwner(v.stage); dialogo.setScene(new Scene(new StackPane(), 200, 100)); dialogo.show();
                perfil.setDialogStage(dialogo);
                var scene = v.stage.getScene();
                responder(dialogo, respuesta, fallo);
                var method = PerfilController.class.getDeclaredMethod("logout"); method.setAccessible(true); method.invoke(perfil);
                if (!respuesta.equals("Sí")) {
                    assertTrue(v.sesion.haySesionActiva()); assertTrue(dialogo.isShowing()); assertSame(scene, v.stage.getScene());
                } else { assertFalse(v.sesion.haySesionActiva()); assertFalse(dialogo.isShowing()); }
                return scene;
            });
            if (fallo.get() != null) throw new AssertionError(fallo.get());
            if (respuesta.equals("Sí")) {
                fx(() -> {
                    assertNotSame(antes, v.stage.getScene());
                    assertEquals("Cerrando sesión...", ((Label)v.stage.getScene().lookup("#titulo")).getText());
                    assertTrue(Navigator.bloqueaCargas()); return null;
                });
                esperar(() -> fx(() -> v.stage.getScene().lookup("#txtUsuario") != null));
                fx(() -> {
                    assertEquals(1, antes.getRoot().getOpacity()); assertFalse(antes.getRoot().isDisabled());
                    assertNotNull(v.stage.getScene().lookup("#txtUsuario"));
                    assertFalse(Window.getWindows().stream().anyMatch(w -> w instanceof Stage s && s.getOwner() == v.stage));
                    return null;
                });
            }
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @ParameterizedTest @ValueSource(strings = {"login:Sí", "login:No", "login:X", "shell:Sí", "shell:No", "shell:X"})
    void salidaDesdeBotonONativa(String caso) throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.context.registerBean(AlertManager.class); v.sesion.setUsuarioActual(usuario("salida"));
            if (caso.startsWith("shell")) shell(v);
            var fallo = new AtomicReference<Throwable>(); var respuesta = caso.split(":")[1];
            responder(v.stage, respuesta, fallo);
            if (caso.startsWith("login")) {
                var method = LoginController.class.getDeclaredMethod("cerrar"); method.setAccessible(true); method.invoke(v.controller);
            } else Event.fireEvent(v.stage, new WindowEvent(v.stage, WindowEvent.WINDOW_CLOSE_REQUEST));
            if (fallo.get() != null) throw new AssertionError(fallo.get());
            assertEquals(!respuesta.equals("Sí"), v.stage.isShowing());
            assertEquals(!respuesta.equals("Sí"), v.sesion.haySesionActiva());
        } return null; });
    }
    @ParameterizedTest @ValueSource(strings = {"normal", "maximizado", "fullscreen"})
    void logoutYLuegoAccesoDeOtraCuenta(String estado) throws Exception {
        Vista v = fx(Vista::new);
        try {
            fx(() -> {
                var alertas = mock(AlertManager.class); when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
                v.context.registerBean(AlertManager.class, () -> alertas); v.sesion.setUsuarioActual(usuario("primera")); shell(v);
                if (estado.equals("maximizado")) v.stage.setMaximized(true);
                if (estado.equals("fullscreen")) v.stage.setFullScreen(true);
                return null;
            });
            // Dejar que el gestor nativo aplique la geometría antes de pedir logout.
            Thread.sleep(180);
            fx(() -> {
                var alertas = v.context.getBean(AlertManager.class);
                Navigator.solicitarLogout(v.stage); Navigator.solicitarLogout(v.stage);
                verify(alertas, times(1)).confirmar(any(), anyString(), anyString());
                return null;
            });
            Thread.sleep(300);
            fx(() -> { capturar(v.stage, "splash-logout-" + estado); return null; });
            esperar(() -> fx(() -> v.stage.getScene().lookup("#txtUsuario") != null));
            var segunda = usuario("segunda");
            when(v.auth.autenticar(anyString(), anyString())).thenReturn(segunda);
            fx(() -> {
                assertFalse(v.stage.isMaximized()); assertFalse(v.stage.isFullScreen()); assertFalse(v.stage.isResizable());
                assertTrue(v.stage.getWidth() >= v.stage.getMinWidth()); assertTrue(v.stage.getHeight() >= v.stage.getMinHeight());
                assertSame(v.stage.getScene().lookup("#txtUsuario"), v.stage.getScene().getFocusOwner());
                if (estado.equals("normal")) capturar(v.stage, "login-tras-logout");
                ((TextField)v.stage.getScene().lookup("#txtUsuario")).setText("segunda");
                ((PasswordField)v.stage.getScene().lookup("#txtPassword")).setText("prueba");
                ((Button)v.stage.getScene().lookup("#btnIngresar")).fire(); FxTestSupport.awaitAll(); return null;
            });
            esperar(() -> fx(() -> v.sesion.getUsuarioActual() == segunda));
            esperar(() -> fx(() -> v.stage.getScene().lookup("#btnUsuario") != null));
            fx(() -> {
                assertEquals("segunda Prueba", ((Button)v.stage.getScene().lookup("#btnUsuario")).getText());
                assertTrue(v.stage.isResizable());
                return null;
            });
            verify(v.auth, times(1)).autenticar(anyString(), anyString());
        } finally { fx(() -> { v.close(); return null; }); }
    }

    private static void capturar(Stage stage, String nombre) throws Exception {
        var root = stage.getScene().getRoot(); root.applyCss(); root.layout();
        var imagen = stage.getScene().snapshot(null);
        var salida = new BufferedImage((int)imagen.getWidth(), (int)imagen.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < salida.getHeight(); y++) for (int x = 0; x < salida.getWidth(); x++)
            salida.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
        Path destino = Path.of("docs/tdd/login-shell-ventanas-5b/visuals-ajustes", nombre + ".png");
        Files.createDirectories(destino.getParent()); ImageIO.write(salida, "png", destino.toFile());
    }
    @Test void confirmacionesReentrantesNoSeDuplican() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var alertas = mock(AlertManager.class); v.context.registerBean(AlertManager.class, () -> alertas);
            v.sesion.setUsuarioActual(usuario("prueba"));
            when(alertas.confirmar(any(), anyString(), anyString())).thenAnswer(inv -> {
                Navigator.solicitarLogout(v.stage); Navigator.solicitarSalida(); return false;
            });
            Navigator.solicitarLogout(v.stage); verify(alertas, times(1)).confirmar(any(), anyString(), anyString());
            clearInvocations(alertas);
            Navigator.solicitarSalida(); verify(alertas, times(1)).confirmar(any(), anyString(), anyString());
            assertTrue(v.sesion.haySesionActiva()); assertTrue(v.stage.isShowing());
        } return null; });
    }
    @Test void cuentaRevocadaConPerfilAbiertoNoOfreceConfirmacionCancelableNiAnimacion() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var alertas = mock(AlertManager.class); v.context.registerBean(AlertManager.class, () -> alertas);
            v.context.registerBean(AutorizacionUi.class, () -> new AutorizacionUi(v.sesion, alertas));
            v.sesion.setUsuarioActual(usuario("revocada"));
            when(v.context.getBean(AccesoService.class).cargoVigente()).thenThrow(new SesionInvalidaException("revocada"));
            var escena = v.stage.getScene();
            Navigator.solicitarLogout(v.stage);
            assertFalse(v.sesion.haySesionActiva()); assertNotSame(escena, v.stage.getScene());
            assertNotNull(v.stage.getScene().lookup("#txtUsuario"));
            verify(alertas, never()).confirmar(any(), anyString(), anyString());
            verify(alertas).advertencia(any(), eq("Sesión no válida"), anyString());
        } return null; });
    }
    @Test void resultadoDeAutenticacionTrasCerrarVentanaNoReabreNiCreaSesion() throws Exception {
        Vista v = fx(Vista::new);
        var inicio = new CountDownLatch(1); var liberar = new CountDownLatch(1); var fin = new CountDownLatch(1);
        try {
            when(v.auth.autenticar(anyString(), anyString())).thenAnswer(inv -> {
                assertFalse(Platform.isFxApplicationThread()); inicio.countDown();
                try { liberar.await(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) { /* Simula driver que retorna pese a cancelar. */ }
                fin.countDown(); return usuario("tardia");
            });
            fx(() -> { v.credenciales(); ingresar(v.controller); return null; });
            assertTrue(inicio.await(10, TimeUnit.SECONDS));
            fx(() -> { v.stage.close(); return null; }); liberar.countDown(); assertTrue(fin.await(10, TimeUnit.SECONDS));
            Thread.sleep(1000);
            fx(() -> { assertFalse(v.stage.isShowing()); assertFalse(v.sesion.haySesionActiva()); return null; });
        } finally { liberar.countDown(); fx(() -> { v.close(); return null; }); }
    }
    @Test void loginCorrectoDespuesDeErrorYUnSoloCallback() throws Exception {
        Vista v = fx(Vista::new); var segunda = usuario("recuperada");
        try {
            when(v.auth.autenticar(anyString(), anyString())).thenThrow(new RuntimeException("fallo simulado")).thenReturn(segunda);
            fx(() -> { v.credenciales(); ingresar(v.controller); return null; });
            esperar(() -> fx(() -> !v.boton().isDisabled()));
            fx(() -> { ingresar(v.controller); ingresar(v.controller); v.boton().fire(); FxTestSupport.awaitAll(); return null; });
            esperar(() -> fx(() -> v.sesion.getUsuarioActual() == segunda));
            fx(() -> { assertTrue(v.boton().isDisabled()); return null; });
            verify(v.auth, times(2)).autenticar(anyString(), anyString());
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @Test void abandonarSplashCancelaNavegacionDiferida() throws Exception {
        Vista v = fx(Vista::new);
        try {
            fx(() -> {
                v.context.registerBean(SplashController.class, SplashController::new, bd -> bd.setScope("prototype"));
                Navigator.showSplash(); Navigator.showLogin(); return null;
            });
            Thread.sleep(2100);
            fx(() -> { assertNotNull(v.stage.getScene().lookup("#txtUsuario")); return null; });
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @Test void cerrarVentanaDuranteLogoutCancelaTransicionYRestableceRaiz() throws Exception {
        Vista v = fx(Vista::new);
        try {
            var scene = fx(() -> {
                var alertas = mock(AlertManager.class); when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
                v.context.registerBean(SplashController.class, SplashController::new, bd -> bd.setScope("prototype"));
                v.context.registerBean(AlertManager.class, () -> alertas); v.sesion.setUsuarioActual(usuario("prueba"));
                Navigator.solicitarLogout(v.stage); var actual = v.stage.getScene(); v.stage.close(); return actual;
            });
            Thread.sleep(1100);
            fx(() -> { assertSame(scene, v.stage.getScene()); assertEquals(1, scene.getRoot().getOpacity()); assertFalse(scene.getRoot().isDisabled()); return null; });
        } finally { fx(() -> { v.close(); return null; }); }
    }

    @Test void tresCiclosCompletosNoAcumulanNavegacionesNiAutenticaciones() throws Exception {
        Vista v = fx(Vista::new);
        var shells = new AtomicInteger(); var splashes = new AtomicInteger();
        var falloIconos = new AtomicReference<AssertionError>();
        try {
            fx(() -> {
                var alertas = mock(AlertManager.class); when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
                v.context.registerBean(AlertManager.class, () -> alertas); v.sesion.setUsuarioActual(usuario("inicial")); shell(v);
                Navigator.showLogin();
                var iconos = List.copyOf(v.stage.getIcons());
                assertEquals(6, iconos.size());
                assertTrue(iconos.stream().noneMatch(javafx.scene.image.Image::isError));
                v.stage.sceneProperty().addListener((obs, anterior, actual) -> {
                    if (!iconos.equals(v.stage.getIcons())) falloIconos.set(
                            new AssertionError("Login, Splash y Shell deben conservar el icono del Stage"));
                    if (actual.getRoot().lookup("#btnUsuario") != null) shells.incrementAndGet();
                    if (actual.getRoot().lookup("#logoWrap") != null) splashes.incrementAndGet();
                });
                return null;
            });
            for (int ciclo = 1; ciclo <= 3; ciclo++) {
                var cuenta = usuario("cuenta" + ciclo);
                when(v.auth.autenticar(anyString(), anyString())).thenReturn(cuenta);
                fx(() -> {
                    ((TextField)v.stage.getScene().lookup("#txtUsuario")).setText(cuenta.getNombreUsuario());
                    ((PasswordField)v.stage.getScene().lookup("#txtPassword")).setText("prueba");
                    ((Button)v.stage.getScene().lookup("#btnIngresar")).fire(); FxTestSupport.awaitAll(); return null;
                });
                esperar(() -> fx(() -> v.stage.getScene().lookup("#btnUsuario") != null));
                fx(() -> {
                    assertSame(cuenta, v.sesion.getUsuarioActual()); Navigator.solicitarLogout(v.stage); Navigator.solicitarLogout(v.stage);
                    assertEquals("Cerrando sesión...", ((Label)v.stage.getScene().lookup("#titulo")).getText());
                    assertFalse(v.sesion.haySesionActiva()); return null;
                });
                esperar(() -> fx(() -> v.stage.getScene().lookup("#txtUsuario") != null));
                assertEquals(ciclo, shells.get()); assertEquals(2 * ciclo, splashes.get());
            }
            Thread.sleep(2000); // Ningún Splash anterior debe reabrir Shell.
            fx(() -> {
                assertNotNull(v.stage.getScene().lookup("#txtUsuario")); assertFalse(v.sesion.haySesionActiva());
                assertEquals(1, v.stage.getScene().getRoot().getOpacity());
                assertTrue(Window.getWindows().stream().noneMatch(w -> w instanceof Stage s && s.getOwner() == v.stage));
                verify(v.context.getBean(AlertManager.class), times(3)).confirmar(any(), eq("Cerrar sesión"), anyString());
                return null;
            });
            verify(v.auth, times(3)).autenticar(anyString(), anyString()); assertEquals(3, shells.get());
            assertNull(falloIconos.get(), "Propagar al test cualquier fallo observado en el listener JavaFX");
        } finally { fx(() -> { v.close(); return null; }); }
    }

    @ParameterizedTest @ValueSource(strings = {"inicio:Sí", "inicio:No", "logout:Sí", "logout:No", "logout:X"})
    void cierreNativoDuranteSplashNoDejaCallbacksPosteriores(String caso) throws Exception {
        Vista v = fx(Vista::new); var fallo = new AtomicReference<Throwable>();
        boolean salir = caso.endsWith("Sí");
        try {
            var escenaSplash = fx(() -> {
                var alertas = spy(new AlertManager());
                doReturn(true).when(alertas).confirmar(any(), eq("Cerrar sesión"), anyString());
                v.context.registerBean(AlertManager.class, () -> alertas); v.sesion.setUsuarioActual(usuario("prueba")); shell(v);
                if (caso.startsWith("inicio")) Navigator.showSplash(); else Navigator.solicitarLogout(v.stage);
                var actual = v.stage.getScene();
                if (caso.equals("logout:No")) {
                    var pausa = new javafx.animation.PauseTransition(javafx.util.Duration.millis(1000));
                    pausa.setOnFinished(e -> {
                        if (actual != v.stage.getScene()) fallo.set(new AssertionError("Splash navegó durante la confirmación de salida"));
                        responder(v.stage, "No", fallo);
                    });
                    pausa.play();
                } else responder(v.stage, caso.split(":")[1], fallo);
                Navigator.solicitarSalida();
                assertEquals(!salir, v.stage.isShowing()); return actual;
            });
            if (fallo.get() != null) throw new AssertionError(fallo.get());
            Thread.sleep(2100);
            fx(() -> {
                if (salir) { assertSame(escenaSplash, v.stage.getScene()); assertFalse(v.stage.isShowing()); }
                else if (caso.startsWith("inicio")) assertNotNull(v.stage.getScene().lookup("#btnUsuario"));
                else { assertNotNull(v.stage.getScene().lookup("#txtUsuario")); assertFalse(v.sesion.haySesionActiva()); }
                return null;
            });
        } finally { fx(() -> { v.close(); return null; }); }
    }

    @ParameterizedTest @ValueSource(strings = {"inicio", "logout"})
    void invalidacionObligatoriaDuranteSplashVuelveDirectamenteALogin(String contexto) throws Exception {
        Vista v = fx(Vista::new);
        try {
            fx(() -> {
                var alertas = mock(AlertManager.class); when(alertas.confirmar(any(), anyString(), anyString())).thenReturn(true);
                v.context.registerBean(AlertManager.class, () -> alertas);
                v.context.registerBean(AutorizacionUi.class, () -> new AutorizacionUi(v.sesion, alertas));
                v.sesion.setUsuarioActual(usuario("revocada")); shell(v);
                if (contexto.equals("inicio")) Navigator.showSplash(); else Navigator.solicitarLogout(v.stage);
                clearInvocations(alertas);
                assertTrue(Navigator.tratarAutorizacion(new SesionInvalidaException("revocación simulada")));
                assertNotNull(v.stage.getScene().lookup("#txtUsuario")); assertFalse(v.sesion.haySesionActiva());
                verify(alertas).advertencia(any(), eq("Sesión no válida"), anyString());
                verify(alertas, never()).confirmar(any(), anyString(), anyString());
                return null;
            });
            Thread.sleep(2100);
            fx(() -> { assertNotNull(v.stage.getScene().lookup("#txtUsuario")); return null; });
        } finally { fx(() -> { v.close(); return null; }); }
    }
}
