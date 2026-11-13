package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.NotificacionesController;
import com.gatrix.sistemaGatrix.controller.global.ShellController;
import com.gatrix.sistemaGatrix.controller.global.LoginController;
import com.gatrix.sistemaGatrix.controller.modulos.AlmacenController;
import com.gatrix.sistemaGatrix.controller.modulos.DashboardController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FXML real, fábrica de Spring y autorización real; repositorios y servicios de datos simulados. */
class NavegacionPermisosTest {
    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); }
        catch (IllegalStateException ex) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @ParameterizedTest
    @CsvSource({"RECEPCIONISTA,almacen", "OPERARIO,atencion", "OPERARIO,finanzas"})
    void shellDeniegaSinCargarNiAlterarContenidoOSeleccion(Cargo cargo, String modulo) throws Exception {
        enFx(() -> {
            try (var f = new Vista(cargo)) {
                assertDoesNotThrow(() -> f.shell.showContent(ruta(modulo)));
                f.comprobarDenegacion();
            }
        });
    }

    @ParameterizedTest
    @CsvSource({"RECEPCIONISTA,1", "OPERARIO,0", "OPERARIO,2"})
    void dashboardGestionaDestinoRestringido(Cargo cargo, int indice) throws Exception {
        enFx(() -> {
            try (var f = new Vista(cargo)) {
                // Recorrer el FXML por sus tarjetas sin depender del skin de ScrollPane.
                var scroll = (javafx.scene.control.ScrollPane) f.contenido;
                var pagina = (javafx.scene.layout.VBox) scroll.getContent();
                var tarjetas = (javafx.scene.layout.GridPane) pagina.getChildren().get(2);
                var tarjeta = (javafx.scene.layout.VBox) tarjetas.getChildren().get(indice);
                Button abrir = (Button) tarjeta.getChildren().getLast();
                assertDoesNotThrow(abrir::fire);
                f.comprobarDenegacion();
            }
        });
    }

    @ParameterizedTest
    @CsvSource({"RECEPCIONISTA,Ver producto", "OPERARIO,Ver atención"})
    void notificacionDenegadaConservaDialogoYModulo(Cargo cargo, String texto) throws Exception {
        enFx(() -> {
            try (var f = new Vista(cargo)) {
                Parent root = f.notificaciones();
                assertDoesNotThrow(() -> boton(root, texto).fire());
                assertTrue(f.dialogo.isShowing(), "La denegación no debe cerrar Notificaciones");
                f.comprobarDenegacion();
            }
        });
    }

    @Test
    void notificacionAutorizadaAbreFxmlYDespuesCierraDialogo() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.ADMINISTRADOR)) {
                Parent root = f.notificaciones();
                boton(root, "Ver producto").fire();
                assertFalse(f.dialogo.isShowing());
                assertNotSame(f.contenido, f.host.getChildren().getFirst());
                assertTrue(f.botonShell("btnAlmacen").getStyleClass().contains("nav-active"));
                assertFalse(f.botonShell("btnDashboard").getStyleClass().contains("nav-active"));
                var almacen = (javafx.scene.control.ScrollPane) f.host.getChildren().getFirst();
                var tabla = (javafx.scene.control.TableView<?>) almacen.getContent().lookup("#tabla");
                assertEquals(37, ((Producto) tabla.getSelectionModel().getSelectedItem()).getIdProducto());
                verify(f.contexto).getBean(AlmacenController.class);
                verifyNoInteractions(f.alertas);
            }
        });
    }

    @Test void puntoDeShellSigueElResultadoYDescartaLaSesionAnterior() throws Exception {
        Vista[] fixture = new Vista[1];
        var entrar = new CountDownLatch(1);
        var continuar = new CountDownLatch(1);
        try {
            enFx(() -> {
                fixture[0] = new Vista(Cargo.OPERARIO);
                when(fixture[0].notificaciones.hayPendientes()).thenAnswer(inv -> {
                    entrar.countDown();
                    return continuar.await(5, TimeUnit.SECONDS);
                });
                fixture[0].shell.actualizarIndicador();
            });
            assertTrue(entrar.await(5, TimeUnit.SECONDS));
            enFx(() -> fixture[0].contexto.getBean(SesionManager.class).setUsuarioActual(
                    Usuario.builder().idUsuario(2).build()));
            continuar.countDown();
            enFx(() -> assertFalse(fixture[0].puntoVisible()));
            for (boolean valor : List.of(true, false)) {
                enFx(() -> {
                    doReturn(valor).when(fixture[0].notificaciones).hayPendientes();
                    fixture[0].shell.actualizarIndicador();
                });
                long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                var observado = new java.util.concurrent.atomic.AtomicBoolean();
                do {
                    enFx(() -> observado.set(fixture[0].puntoVisible() == valor));
                } while (!observado.get() && System.nanoTime() < limite);
                assertTrue(observado.get());
            }
        } finally {
            continuar.countDown();
            if (fixture[0] != null) enFx(fixture[0]::close);
        }
    }

    @Test
    void avisoResueltoAlPulsarConservaModuloYDialogo() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.ADMINISTRADOR)) {
                var root = f.notificaciones();
                var abrir = boton(root, "Ver producto");
                when(f.notificaciones.consultar()).thenReturn(new NotificacionesService.Resumen(
                        List.of(), List.of(), java.util.Set.of(AccesoService.Modulo.ALMACEN), java.time.LocalDate.now()));
                abrir.fire();
                f.comprobarVistaIntacta();
                assertTrue(f.dialogo.isShowing());
                verify(f.alertas).advertencia(any(), eq("Aviso actualizado"), anyString());
            }
        });
    }

    @Test
    void falloTecnicoDeAutorizacionNoSeDisfrazaDePermiso() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.RECEPCIONISTA)) {
                when(f.usuarios.findActualConEmpleado(1)).thenThrow(new IllegalStateException("Fallo técnico simulado"));
                assertDoesNotThrow(() -> Navigator.showModule(ruta("almacen")));
                f.comprobarVistaIntacta();
                verify(f.alertas).error(eq(f.stage), anyString(), anyString());
                verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
            }
        });
    }

    @Test
    void falloDeInicializacionConservaVistaYDialogoYSeInformaComoError() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.ADMINISTRADOR)) {
                Parent root = f.notificaciones();
                when(f.productos.listarProductos()).thenThrow(new IllegalStateException("Inicialización simulada"));
                assertDoesNotThrow(() -> boton(root, "Ver producto").fire());
                assertTrue(f.dialogo.isShowing());
                f.comprobarVistaIntacta();
                verify(f.alertas).error(eq(f.stage), anyString(), anyString());
                verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
            }
        });
    }

    @Test
    void cuentaRevocadaSeDeniegaSinPropagarExcepcion() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.ADMINISTRADOR)) {
                f.usuario.setActivo(false);
                assertDoesNotThrow(() -> Navigator.showModule(ruta("dashboard")));
                assertFalse(f.contexto.getBean(SesionManager.class).haySesionActiva());
                assertNotNull(f.stage.getScene().lookup("#txtUsuario"));
                verify(f.alertas).advertencia(eq(f.stage), anyString(), contains("Se cerrará la sesión"));
            }
        });
    }

    @Test
    void primeraNavegacionDenegadaNoReemplazaEscena() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.RECEPCIONISTA)) {
                campoNavigator("shell").set(null, null);
                Scene anterior = f.stage.getScene();
                assertDoesNotThrow(() -> Navigator.showModule(ruta("almacen")));
                assertSame(anterior, f.stage.getScene());
                verify(f.alertas).advertencia(eq(f.stage), anyString(), anyString());
            }
        });
    }

    private static String ruta(String modulo) { return "/views/modulos/" + modulo + ".fxml"; }

    private static Button boton(Parent root, String texto) {
        return root.lookupAll(".gx-alert-link").stream().map(Button.class::cast)
                .filter(b -> b.getText().equals(texto)).findFirst().orElseThrow();
    }

    private static Field campoNavigator(String nombre) throws Exception {
        Field campo = Navigator.class.getDeclaredField(nombre);
        campo.setAccessible(true);
        return campo;
    }

    private static final class Vista implements AutoCloseable {
        final Stage stage = new Stage();
        final Stage dialogo = new Stage();
        final AlertManager alertas = mock(AlertManager.class);
        final UsuarioRepository usuarios = mock(UsuarioRepository.class);
        final AtencionService atencion = mock(AtencionService.class);
        final ProductoService productos = mock(ProductoService.class);
        final NotificacionesService notificaciones = mock(NotificacionesService.class);
        final AnnotationConfigApplicationContext contexto = spy(new AnnotationConfigApplicationContext());
        final Usuario usuario;
        final ShellController shell;
        final FXMLLoader loader;
        final StackPane host;
        final Parent contenido;
        final Object shellAnterior;
        final Stage stageAnterior = Navigator.stage();
        final org.springframework.context.ApplicationContext contextoAnterior = Navigator.getApplicationContext();

        Vista(Cargo cargo) throws Exception {
            shellAnterior = campoNavigator("shell").get(null);
            var sesion = new SesionManager();
            usuario = Usuario.builder().idUsuario(1).activo(true)
                    .empleado(Empleado.builder().activo(true).cargo(cargo).build()).build();
            sesion.setUsuarioActual(usuario);
            when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(usuario));
            var acceso = new AccesoService(sesion, usuarios);
            contexto.getBeanFactory().registerSingleton("sesion", sesion);
            contexto.getBeanFactory().registerSingleton("acceso", acceso);
            contexto.getBeanFactory().registerSingleton("alertas", alertas);
            contexto.getBeanFactory().registerSingleton("auth", mock(AuthService.class));
            contexto.getBeanFactory().registerSingleton("dashboard", new DashboardController(atencion, productos, mock(PagoService.class), alertas, mock(com.gatrix.sistemaGatrix.model.service.ActividadRecienteService.class)));
            contexto.getBeanFactory().registerSingleton("notificaciones", new NotificacionesController(notificaciones, alertas));
            contexto.getBeanFactory().registerSingleton("almacen", new AlmacenController(productos, mock(JdbcTemplate.class)));
            contexto.getBeanFactory().registerSingleton("servicioAvisos", notificaciones);
            contexto.register(ShellController.class, LoginController.class,
                    com.gatrix.sistemaGatrix.controller.modulos.FiltrosAlmacenController.class);
            contexto.scan("com.gatrix.sistemaGatrix.util.navigation");
            contexto.refresh();
            assertTrue(contexto.isPrototype("shellController"));
            Navigator.init(stage);
            Navigator.setApplicationContext(contexto);
            loader = new FXMLLoader(getClass().getResource("/views/global/shell.fxml"));
            loader.setControllerFactory(contexto::getBean);
            Parent root = loader.load();
            shell = loader.getController();
            campoNavigator("shell").set(null, shell);
            stage.setScene(new Scene(root));
            shell.showContent(ruta("dashboard"));
            host = (StackPane) loader.getNamespace().get("contentHost");
            contenido = (Parent) host.getChildren().getFirst();
            clearInvocations(contexto, alertas);
        }

        Parent notificaciones() throws Exception {
            // Avisos antiguos de administrador: 3A debe seguir rechazando el destino tras cambiar el cargo.
            var stock = mock(com.gatrix.sistemaGatrix.model.repository.ProductoRepository.AvisoStock.class);
            when(stock.getIdProducto()).thenReturn(37);
            when(stock.getNombre()).thenReturn("Producto sintético");
            when(stock.getStock()).thenReturn(0);
            when(stock.getMinimo()).thenReturn(1);
            var orden = mock(com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository.AvisoProgramado.class);
            when(orden.getIdOrden()).thenReturn(1);
            when(orden.getFechaHoraIngreso()).thenReturn(LocalDateTime.now());
            when(notificaciones.consultar()).thenReturn(new NotificacionesService.Resumen(List.of(stock), List.of(orden),
                    java.util.Set.of(AccesoService.Modulo.ALMACEN, AccesoService.Modulo.ATENCION), java.time.LocalDate.now()));
            when(productos.listarProductos()).thenReturn(List.of(
                    Producto.builder().idProducto(37).nombre("Producto sintético").stock(0).minimo(1).build()));
            when(atencion.listarOrdenes()).thenReturn(List.of(OrdenAtencion.builder().idOrden(1)
                    .estado(EstadoOrden.REGISTRADA).fechaHoraIngreso(LocalDateTime.now()).build()));
            var notificaciones = new FXMLLoader(getClass().getResource("/views/dialogos/notificaciones.fxml"));
            notificaciones.setControllerFactory(contexto::getBean);
            Parent root = notificaciones.load();
            ((NotificacionesController) notificaciones.getController()).setDialogStage(dialogo);
            dialogo.setScene(new Scene(root));
            dialogo.setOpacity(0);
            dialogo.show();
            clearInvocations(contexto);
            return root;
        }

        boolean puntoVisible() { return ((javafx.scene.shape.Circle) loader.getNamespace().get("puntoAvisos")).isVisible(); }

        Button botonShell(String id) { return (Button) loader.getNamespace().get(id); }

        void comprobarVistaIntacta() {
            assertEquals(List.of(contenido), host.getChildren());
            assertTrue(botonShell("btnDashboard").getStyleClass().contains("nav-active"));
            for (String id : List.of("btnAtencion", "btnAlmacen", "btnFinanzas", "btnEmpleados")) {
                assertFalse(botonShell(id).getStyleClass().contains("nav-active"));
            }
        }

        void comprobarDenegacion() {
            comprobarVistaIntacta();
            verify(alertas).advertencia(eq(stage), anyString(), anyString());
            verify(alertas, never()).error(any(), anyString(), anyString());
            verify(contexto, never()).getBean(AlmacenController.class);
            verify(contexto, never()).getBean(com.gatrix.sistemaGatrix.controller.modulos.AtencionController.class);
            verify(contexto, never()).getBean(com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.class);
        }

        @Override public void close() throws Exception {
            dialogo.close();
            stage.close();
            campoNavigator("shell").set(null, shellAnterior);
            if (stageAnterior == null) campoNavigator("stage").set(null, null);
            else Navigator.init(stageAnterior);
            Navigator.setApplicationContext(contextoAnterior);
            contexto.close();
        }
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
