package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.global.LoginController;
import com.gatrix.sistemaGatrix.controller.usuario.PerfilController;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Optional;
import com.gatrix.sistemaGatrix.model.service.AuthService;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.CredencialesInvalidasException;
import com.gatrix.sistemaGatrix.util.animation.Animator;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.*;
import org.springframework.context.support.GenericApplicationContext;
import java.lang.reflect.Method;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Stage, Scene y FXML reales con fábrica Spring; autenticación simulada, sin datasource. */
class LoginVentanasTest {
    @BeforeAll static void iniciar() throws Exception {
        var latch = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); latch.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(latch.await(20, TimeUnit.SECONDS));
    }
    static <T> T fx(Callable<T> action) throws Exception {
        if (Platform.isFxApplicationThread()) return action.call();
        var task = new FutureTask<>(action); Platform.runLater(task); return task.get(15, TimeUnit.SECONDS);
    }
    static void ingresar(LoginController controller) throws Exception {
        Method method = LoginController.class.getDeclaredMethod("ingresar");
        method.setAccessible(true); method.invoke(controller);
    }
    static class Vista implements AutoCloseable {
        final AuthService auth;
        final AlertManager loginAlertas = mock(AlertManager.class);
        final SesionManager sesion = new SesionManager();
        final GenericApplicationContext context = new GenericApplicationContext();
        final Stage stage = new Stage(StageStyle.UNDECORATED);
        final LoginController controller;
        final Scene scene;
        Vista() throws Exception {
            this(mock(AuthService.class));
        }
        Vista(AuthService servicio) throws Exception {
            auth = servicio;
            context.registerBean(LoginController.class, () -> new LoginController(auth, sesion, loginAlertas), bd -> bd.setScope("prototype"));
            context.registerBean(SesionManager.class, () -> sesion); context.refresh();
            context.getBeanFactory().registerSingleton("acceso", mock(AccesoService.class));
            Navigator.init(stage); Navigator.setApplicationContext(context);
            var loader = new FXMLLoader(getClass().getResource("/views/global/login.fxml"));
            loader.setControllerFactory(context::getBean);
            scene = new Scene(loader.load(), 1080, 680); controller = loader.getController(); stage.setScene(scene); stage.show();
        }
        <T> T node(String id) { return (T)scene.lookup("#" + id); }
        Button boton() { return (Button)scene.lookup(".login-submit"); }
        void credenciales() { this.<TextField>node("txtUsuario").setText("prueba"); this.<PasswordField>node("txtPassword").setText("clave-de-prueba"); }
        public void close() { stage.close(); Navigator.setApplicationContext(null); context.close(); }
    }
    @Test void caracterizacionVaciosValidanAmbosSinConsultarServicio() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            ingresar(v.controller);
            assertEquals("Completa este campo.", v.<Label>node("errorUsuario").getText());
            assertEquals("Completa este campo.", v.<Label>node("errorPassword").getText());
            verifyNoInteractions(v.auth);
        } return null; });
    }
    @ParameterizedTest @ValueSource(strings = {"usuario", "password", "passwordVisible", "ambos"})
    void caracterizacionShakeDirigidoAlCampoVacio(String caso) throws Exception {
        fx(() -> { try (var v = new Vista(); var animaciones = mockStatic(Animator.class)) {
            v.credenciales();
            boolean faltaUsuario = caso.equals("usuario") || caso.equals("ambos");
            boolean faltaPassword = !caso.equals("usuario");
            if (faltaUsuario) v.<TextField>node("txtUsuario").clear();
            if (faltaPassword) v.<PasswordField>node("txtPassword").clear();
            if (caso.equals("passwordVisible")) v.<Button>node("btnOjo").fire();
            ingresar(v.controller);
            if (faltaUsuario) animaciones.verify(() -> Animator.shake(v.node("txtUsuario")));
            if (faltaPassword) animaciones.verify(() -> Animator.shake(v.node(caso.equals("passwordVisible") ? "txtPasswordVisible" : "txtPassword")));
            animaciones.verifyNoMoreInteractions(); verifyNoInteractions(v.auth);
        } return null; });
    }
    @Test void shakeTerminaEnSuPosicionOriginalInclusoAlRepetir() throws Exception {
        var node = fx(() -> { var n = new StackPane(); Animator.shake(n); Animator.shake(n); return n; });
        Thread.sleep(450);
        assertEquals(0, fx(node::getTranslateX), .001);
    }
    @Test void reentradaDuranteAutenticacionNoDuplicaYBotonEstaDeshabilitado() throws Exception {
        Vista v = fx(Vista::new);
        var reentrada = new AtomicBoolean();
        var deshabilitado = new AtomicBoolean();
        var fin = new CountDownLatch(1);
        try {
            when(v.auth.autenticar(anyString(), anyString())).thenAnswer(inv -> {
                if (reentrada.compareAndSet(false, true)) fx(() -> {
                    deshabilitado.set(v.boton().isDisabled()); ingresar(v.controller); return null;
                });
                fin.countDown(); throw new RuntimeException("detalle interno no publicable");
            });
            fx(() -> { v.credenciales(); ingresar(v.controller); return null; });
            assertTrue(fin.await(10, TimeUnit.SECONDS));
            verify(v.auth, times(1)).autenticar(anyString(), anyString());
            assertTrue(deshabilitado.get(), "Deshabilitar antes de llamar al servicio");
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @Test void credencialesIncorrectasMantienenMensajeGenericoYRecuperanBoton() throws Exception {
        Vista v = fx(Vista::new); var fin = new CountDownLatch(1);
        try {
            when(v.auth.autenticar(anyString(), anyString())).thenAnswer(inv -> { fin.countDown(); throw new CredencialesInvalidasException(); });
            fx(() -> { v.credenciales(); ingresar(v.controller); return null; });
            assertTrue(fin.await(10, TimeUnit.SECONDS));
            esperar(() -> fx(() -> !v.boton().isDisabled()));
            fx(() -> {
                assertEquals("Usuario o contraseña incorrectos. Inténtalo de nuevo.", v.<Label>node("errorPassword").getText());
                assertEquals(v.<Label>node("errorPassword").getText(), v.<Label>node("errorUsuario").getText());
                return null;
            });
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @Test void errorTecnicoNoRevelaDetalleNiSeConfundeConCuentaDeshabilitada() throws Exception {
        Vista v = fx(Vista::new);
        try {
            when(v.auth.autenticar(anyString(), anyString())).thenThrow(new IllegalStateException("detalle técnico simulado"));
            fx(() -> { v.credenciales(); ingresar(v.controller); return null; });
            esperar(() -> fx(() -> !v.boton().isDisabled()));
            fx(() -> {
                verify(v.loginAlertas).error(v.stage, "No se pudo iniciar sesión",
                        "No se pudo completar el inicio de sesión. Inténtalo de nuevo.");
                verifyNoMoreInteractions(v.loginAlertas);
                assertEquals("", v.<Label>node("errorPassword").getText());
                assertFalse(v.sesion.haySesionActiva()); return null;
            });
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @ParameterizedTest @ValueSource(strings = {"usuario", "empleado"})
    void cuentaDeshabilitadaConClaveValidaAdvierteSinInstalarSesion(String estado) throws Exception {
        var usuarios = mock(UsuarioRepository.class); var encoder = mock(PasswordEncoder.class);
        var empleado = Empleado.builder().activo(!estado.equals("empleado")).build();
        var usuario = Usuario.builder().activo(!estado.equals("usuario")).empleado(empleado).claveHash("hash-de-prueba").build();
        when(usuarios.findByNombreUsuario(anyString())).thenReturn(Optional.of(usuario));
        when(encoder.matches(anyString(), anyString())).thenReturn(true);
        Vista v = fx(() -> new Vista(new AuthService(usuarios, encoder)));
        try {
            fx(() -> { v.credenciales(); ingresar(v.controller); return null; });
            esperar(() -> fx(() -> !v.boton().isDisabled()));
            fx(() -> {
                verify(v.loginAlertas).advertencia(v.stage, "Cuenta deshabilitada",
                        "Tu cuenta se encuentra deshabilitada. Comunícate con el administrador del sistema.");
                assertFalse(v.sesion.haySesionActiva()); assertSame(v.scene, v.stage.getScene());
                assertEquals("", v.<Label>node("errorUsuario").getText());
                assertEquals("", v.<Label>node("errorPassword").getText());
                assertFalse(v.<TextField>node("txtUsuario").isDisabled());
                assertFalse(v.<PasswordField>node("txtPassword").isDisabled());
                return null;
            });
            verify(usuarios, never()).save(any());
            var segunda = Usuario.builder().activo(true).empleado(Empleado.builder().activo(true).build()).claveHash("otro-hash-de-prueba").build();
            when(usuarios.findByNombreUsuario("segunda")).thenReturn(Optional.of(segunda));
            fx(() -> { v.<TextField>node("txtUsuario").setText("segunda"); ingresar(v.controller); return null; });
            esperar(() -> fx(() -> v.sesion.getUsuarioActual() == segunda));
            verify(usuarios).save(segunda);
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @ParameterizedTest @ValueSource(strings = {"usuario", "empleado"})
    void cuentaDeshabilitadaConClaveIncorrectaSoloInformaCredenciales(String estado) throws Exception {
        var usuarios = mock(UsuarioRepository.class); var encoder = mock(PasswordEncoder.class);
        var usuario = Usuario.builder().activo(!estado.equals("usuario"))
                .empleado(Empleado.builder().activo(!estado.equals("empleado")).build()).claveHash("hash-de-prueba").build();
        when(usuarios.findByNombreUsuario(anyString())).thenReturn(Optional.of(usuario));
        Vista v = fx(() -> new Vista(new AuthService(usuarios, encoder)));
        try {
            fx(() -> { v.credenciales(); ingresar(v.controller); return null; });
            esperar(() -> fx(() -> !v.boton().isDisabled()));
            fx(() -> {
                assertEquals("Usuario o contraseña incorrectos. Inténtalo de nuevo.", v.<Label>node("errorUsuario").getText());
                assertEquals(v.<Label>node("errorUsuario").getText(), v.<Label>node("errorPassword").getText());
                verifyNoInteractions(v.loginAlertas); assertFalse(v.sesion.haySesionActiva()); return null;
            });
            verify(usuarios, never()).save(any()); assertNull(usuario.getUltimoAcceso());
        } finally { fx(() -> { v.close(); return null; }); }
    }
    @Test void logoutRestauraStageNormalDesdeMaximizadoYFullscreen() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.stage.setMaximized(true); v.stage.setFullScreen(true);
            Navigator.showLogin();
            assertFalse(v.stage.isFullScreen()); assertFalse(v.stage.isMaximized());
            assertEquals(1080, v.stage.getWidth(), 2); assertEquals(680, v.stage.getHeight(), 2);
            assertNotNull(v.stage.getScene().lookup("#txtUsuario"));
        } return null; });
    }
    @Test void cancelarLogoutDesdePerfilConservaSesionYVentana() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var alertas = mock(AlertManager.class);
            v.context.getBeanFactory().registerSingleton("alertas", alertas);
            var usuario = new Usuario(); v.sesion.setUsuarioActual(usuario);
            var perfil = new PerfilController(v.sesion);
            var dialogo = new Stage(); dialogo.initOwner(v.stage); dialogo.show(); perfil.setDialogStage(dialogo);
            try {
                Method method = PerfilController.class.getDeclaredMethod("logout"); method.setAccessible(true); method.invoke(perfil);
                assertSame(usuario, v.sesion.getUsuarioActual()); assertTrue(dialogo.isShowing());
                verify(alertas).confirmar(any(), eq("Cerrar sesión"), anyString());
            } finally { dialogo.close(); }
        } return null; });
    }
    @Test void cancelarSalidaDesdeLoginConservaAplicacion() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var alertas = mock(AlertManager.class);
            v.context.getBeanFactory().registerSingleton("alertas", alertas);
            Method method = LoginController.class.getDeclaredMethod("cerrar"); method.setAccessible(true); method.invoke(v.controller);
            assertTrue(v.stage.isShowing());
            verify(alertas).confirmar(any(), eq("Salir de la aplicación"), anyString());
        } return null; });
    }
    @Test void loginRestauradoMantieneControlesDentroDeLaEscena() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            Navigator.showLogin();
            var root = v.stage.getScene().getRoot(); root.applyCss(); root.layout();
            for (String id : new String[]{"txtUsuario", "txtPassword", "btnIngresar", "mensajeExito"}) {
                var node = root.lookup("#" + id); var bounds = node.localToScene(node.getBoundsInLocal());
                assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= v.stage.getScene().getWidth(), id + " fuera del ancho: " + bounds);
                assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= v.stage.getScene().getHeight(), id + " fuera del alto: " + bounds);
            }
        } return null; });
    }
    static void esperar(Callable<Boolean> condicion) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!condicion.call() && System.nanoTime() < limite) Thread.sleep(20);
        assertTrue(condicion.call());
    }
}
