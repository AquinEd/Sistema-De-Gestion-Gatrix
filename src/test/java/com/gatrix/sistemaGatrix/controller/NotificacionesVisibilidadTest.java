package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.NotificacionesController;
import com.gatrix.sistemaGatrix.controller.modulos.DashboardController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FXML y servicios reales; sin conexión a PostgreSQL. */
class NotificacionesVisibilidadTest {
    @Test void dashboardTieneContenedorRealDeActividadYVacioPorVisibilidad() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.OPERARIO, "modulos/dashboard", DashboardController.class);
            assertNotNull(f.loader.getNamespace().get("listaActividad"), "Falta la lista real de actividad");
            assertEquals("No hay actividad reciente visible para tu cargo.", f.etiqueta("estadoActividad").getText());
        });
    }
    @Test void tarjetasDeResumenAplicanElFiltro() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.ADMINISTRADOR, "dialogos/notificaciones", NotificacionesController.class);
            javafx.scene.Parent root = f.loader.getRoot();
            assertTrue(root.lookupAll(".gx-mark-read").isEmpty());
            assertTrue(root.lookupAll(".gx-filter-button").isEmpty());
            for (String id : List.of("btnInventario", "btnAtencion", "btnTodas")) {
                Button tarjeta = f.boton(id);
                assertNotNull(tarjeta.getGraphic());
                assertNotNull(tarjeta.getAccessibleText());
                assertTrue(tarjeta.isFocusTraversable());
                tarjeta.fire(); FxTestSupport.awaitAll();
                assertEquals(id.equals("btnTodas") ? 2 : 1, f.lista().getChildren().size());
                assertTrue(tarjeta.getStyleClass().contains("gx-filter-active"));
            }
        });
    }

    @BeforeAll static void iniciarFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException ex) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @ParameterizedTest
    @CsvSource({"ADMINISTRADOR,2,1,1", "RECEPCIONISTA,1,0,1", "OPERARIO,1,1,0"})
    void soloPresentaAvisosContadoresYCategoriasAutorizados(Cargo cargo, int total, int inventario, int atencion) throws Exception {
        enFx(() -> {
            var f = new Vista(cargo, "dialogos/notificaciones", NotificacionesController.class);
            f.comprobar(total, inventario, atencion);
            assertEquals(cargo != Cargo.RECEPCIONISTA, f.boton("btnInventario").isVisible());
            assertEquals(cargo != Cargo.OPERARIO, f.boton("btnAtencion").isVisible());
            if (cargo == Cargo.RECEPCIONISTA) verify(f.productos, never()).findAllByOrderByNombreAsc();
            if (cargo == Cargo.OPERARIO) verify(f.ordenes, never()).findAllConDetalle();
        });
    }

    @Test void cambiarCargoActualizaAvisosSinReutilizarPrivilegiosDeSesion() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.ADMINISTRADOR, "dialogos/notificaciones", NotificacionesController.class);
            f.comprobar(2, 1, 1);
            f.vigente.getEmpleado().setCargo(Cargo.OPERARIO);
            assertDoesNotThrow(() -> ((NotificacionesController) f.controlador).initialize());
            f.comprobar(1, 1, 0);
        });
    }

    @ParameterizedTest @CsvSource({"true", "false"})
    void revocacionOSesionAusenteLimpiaAvisosSinExcepcionJavaFx(boolean desactivar) throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.ADMINISTRADOR, "dialogos/notificaciones", NotificacionesController.class);
            if (desactivar) f.vigente.setActivo(false); else f.sesion.cerrarSesion();
            assertDoesNotThrow(() -> ((NotificacionesController) f.controlador).initialize());
            assertTrue(f.lista().getChildren().isEmpty());
            verify(f.alertas).advertencia(any(), anyString(), anyString());
        });
    }

    @Test void dashboardConservaAgregadosDelOperarioYNoExponeDatosTrasRevocacion() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.OPERARIO, "modulos/dashboard", DashboardController.class);
            assertTrue(f.etiqueta("ingresos").getText().contains("10"));
            f.vigente.setActivo(false);
            assertDoesNotThrow(() -> ((DashboardController) f.controlador).initialize());
            FxTestSupport.await(f.controlador);
            for (String id : List.of("servicios", "productos", "ingresos", "programadas")) {
                assertEquals("—", f.etiqueta(id).getText());
            }
            verify(f.alertas).advertencia(any(), anyString(), anyString());
        });
    }

    @Test void filtrosRevalidanCargoYRestablecenCategoriaQueDejoDeEstarPermitida() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.ADMINISTRADOR, "dialogos/notificaciones", NotificacionesController.class);
            f.boton("btnAtencion").fire(); FxTestSupport.awaitAll();
            assertEquals(1, f.lista().getChildren().size());
            f.vigente.getEmpleado().setCargo(Cargo.OPERARIO);
            clearInvocations(f.ordenes);
            f.boton("btnAtencion").fire(); FxTestSupport.awaitAll();
            f.comprobar(1, 1, 0);
            assertFalse(f.boton("btnAtencion").isManaged());
            assertTrue(f.boton("btnTodas").getStyleClass().contains("gx-filter-active"));
            verifyNoInteractions(f.ordenes);
        });
    }

    @Test void sinAvisosMuestraVacioSinInventarAlertasNiOcultarCategoriasPermitidas() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.RECEPCIONISTA, "dialogos/notificaciones", NotificacionesController.class);
            when(f.ordenes.findAvisosProgramados(any(), any(), any())).thenReturn(List.of());
            ((NotificacionesController) f.controlador).actualizar();
            f.comprobar(0, 0, 0);
            assertTrue(((VBox) f.loader.getNamespace().get("estadoVacio")).isVisible());
            assertFalse(((ScrollPane) f.loader.getNamespace().get("scrollNotificaciones")).isVisible());
            assertTrue(f.boton("btnAtencion").isVisible());
            assertFalse(f.boton("btnInventario").isManaged());
        });
    }

    @Test void falloTecnicoLimpiaAvisosYNoSePresentaComoDenegacion() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.ADMINISTRADOR, "dialogos/notificaciones", NotificacionesController.class);
            when(f.productos.findAvisosBajoStock()).thenThrow(new IllegalStateException("Fallo simulado"));
            assertDoesNotThrow(() -> ((NotificacionesController) f.controlador).actualizar());
            assertTrue(f.lista().getChildren().isEmpty());
            verify(f.alertas).error(any(), anyString(), anyString());
            verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
        });
    }

    @Test void panelConservaTarjetasVisiblesEnVentanaNormalYMaximizada() throws Exception {
        enFx(() -> {
            var f = new Vista(Cargo.ADMINISTRADOR, "dialogos/notificaciones", NotificacionesController.class);
            javafx.scene.Parent root = f.loader.getRoot();
            var stage = new javafx.stage.Stage();
            stage.setScene(new javafx.scene.Scene(root, 900, 600));
            stage.show();
            try {
                for (boolean maximizada : List.of(false, true)) {
                    stage.setMaximized(maximizada);
                    if (maximizada) {
                        Object espera = new Object();
                        var pulso = new javafx.animation.PauseTransition(javafx.util.Duration.millis(200));
                        pulso.setOnFinished(e -> Platform.exitNestedEventLoop(espera, null));
                        pulso.play();
                        Platform.enterNestedEventLoop(espera);
                        assertTrue(stage.isMaximized());
                    }
                    com.gatrix.sistemaGatrix.util.style.StyleManager.applyForms(stage.getScene());
                    root.applyCss();
                    root.layout();
                    for (String id : List.of("btnTodas", "btnInventario", "btnAtencion")) {
                        var b = f.boton(id);
                        var bounds = b.localToScene(b.getBoundsInLocal());
                        assertTrue(bounds.getMinX() >= 0 && bounds.getMaxX() <= root.getLayoutBounds().getWidth());
                        assertTrue(bounds.getMinY() >= 0 && bounds.getMaxY() <= root.getLayoutBounds().getHeight());
                    }
                    for (String id : List.of("btnTodas", "btnInventario", "btnAtencion")) {
                        var tarjeta = f.boton(id);
                        tarjeta.fire(); FxTestSupport.awaitAll();
                        tarjeta.requestFocus();
                        root.applyCss();
                        assertTrue(tarjeta.isFocused());
                        assertNotNull(tarjeta.getEffect(), "El foco conserva un halo visible");
                        var fondo = tarjeta.getBackground().getFills().getFirst().getFill();
                        tarjeta.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("hover"), true);
                        root.applyCss();
                        assertNotEquals(fondo, tarjeta.getBackground().getFills().getFirst().getFill());
                        assertEquals(javafx.scene.Cursor.HAND, tarjeta.getCursor());
                        assertEquals(javafx.scene.layout.BorderStrokeStyle.SOLID,
                                tarjeta.getBorder().getStrokes().getFirst().getTopStyle());
                        assertEquals(javafx.scene.paint.Color.web("#287ac0"),
                                tarjeta.getBorder().getStrokes().getFirst().getTopStroke());
                        tarjeta.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("hover"), false);
                        f.boton("btnTodas").requestFocus();
                        root.applyCss();
                        assertEquals(javafx.scene.paint.Color.web("#287ac0"),
                                tarjeta.getBorder().getStrokes().getFirst().getTopStroke());
                    }
                    var actualizar = (Button) root.lookupAll(".secondary-btn").stream()
                            .filter(n -> n instanceof Button b && b.getText().equals("Actualizar")).findFirst().orElseThrow();
                    assertNotNull(actualizar.getGraphic());
                    clearInvocations(f.productos);
                    actualizar.fire(); FxTestSupport.awaitAll();
                    verify(f.productos).findAvisosBajoStock();
                    assertTrue(f.boton("btnAtencion").getStyleClass().contains("gx-filter-active"));
                    f.boton("btnTodas").fire(); FxTestSupport.awaitAll();
                    var imagen = root.snapshot(null, null);
                    int w = (int) imagen.getWidth(), h = (int) imagen.getHeight();
                    var pixels = new int[w * h];
                    imagen.getPixelReader().getPixels(0, 0, w, h,
                            javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, w);
                    var png = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    png.setRGB(0, 0, w, h, pixels, 0, w);
                    javax.imageio.ImageIO.write(png, "png", new java.io.File("target/notificaciones-"
                            + (maximizada ? "maximizada" : "normal") + ".png"));
                }
            } finally {
                stage.close();
            }
        });
    }

    static final class Vista {
        final DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        final SesionManager sesion = new SesionManager();
        final UsuarioRepository usuarios = repo(UsuarioRepository.class);
        final ProductoRepository productos = repo(ProductoRepository.class);
        final OrdenAtencionRepository ordenes = repo(OrdenAtencionRepository.class);
        final PagoRepository pagos = repo(PagoRepository.class);
        final AlertManager alertas = mock(AlertManager.class);
        final Usuario vigente;
        final FXMLLoader loader;
        final Object controlador;

        Vista(Cargo cargo, String vista, Class<?> tipo) throws Exception {
            vigente = Usuario.builder().idUsuario(1).activo(true)
                    .empleado(Empleado.builder().activo(true).cargo(cargo).build()).build();
            sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
            when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(vigente));
            beans.registerSingleton("sesion", sesion);
            beans.registerSingleton("fxExecutor", FxTestSupport.executor());
            beans.registerSingleton("acceso", new AccesoService(sesion, usuarios));
            beans.registerSingleton("alertas", alertas);
            beans.registerSingleton("clock", Clock.systemDefaultZone());
            for (Class<?> repositorio : List.of(DetalleOrdenRepository.class, EmpleadoRepository.class,
                    ClienteRepository.class, VehiculoRepository.class, ServicioRepository.class,
                    MetodoPagoRepository.class, MovimientoInventarioRepository.class)) repo(repositorio);
            beans.registerSingleton("finanzas", crear(PagoService.class));
            beans.registerSingleton("atencion", crear(AtencionService.class));
            beans.registerSingleton("almacen", crear(ProductoService.class));
            when(productos.findAllByOrderByNombreAsc()).thenReturn(List.of(
                    Producto.builder().idProducto(1).nombre("Producto sintético").stock(0).minimo(2).build()));
            when(ordenes.findAllConDetalle()).thenReturn(List.of(OrdenAtencion.builder().idOrden(1)
                    .estado(EstadoOrden.REGISTRADA).fechaHoraIngreso(LocalDate.now().atTime(12, 0)).build()));
            when(pagos.findAllConDetalle()).thenReturn(List.of(Pago.builder().monto(BigDecimal.TEN)
                    .estadoPago(EstadoPago.CONFIRMADO).fechaHora(LocalDateTime.now()).build()));
            var stock = mock(ProductoRepository.AvisoStock.class);
            when(stock.getNombre()).thenReturn("Producto sintético");
            when(stock.getStock()).thenReturn(0);
            when(stock.getMinimo()).thenReturn(2);
            when(productos.findAvisosBajoStock()).thenReturn(List.of(stock));
            var programada = mock(OrdenAtencionRepository.AvisoProgramado.class);
            when(programada.getIdOrden()).thenReturn(1);
            when(programada.getFechaHoraIngreso()).thenReturn(LocalDate.now().atTime(12, 0));
            when(ordenes.findAvisosProgramados(any(), any(), any())).thenReturn(List.of(programada));
            when(pagos.sumarEnPeriodo(any(), any(), any())).thenReturn(BigDecimal.TEN);
            beans.registerSingleton("notificaciones", crear(NotificacionesService.class));
            beans.registerSingleton("actividad", crear(ActividadRecienteService.class));
            controlador = crear(tipo);
            loader = new FXMLLoader(getClass().getResource("/views/" + vista + ".fxml"));
            loader.setControllerFactory(ignorado -> controlador);
            loader.load(); FxTestSupport.await(loader.getController());
        }

        <T> T repo(Class<T> tipo) {
            T doble = mock(tipo);
            beans.registerSingleton(tipo.getSimpleName(), doble);
            return doble;
        }
        <T> T crear(Class<T> tipo) {
            return tipo.cast(beans.autowire(tipo, DefaultListableBeanFactory.AUTOWIRE_CONSTRUCTOR, false));
        }
        Label etiqueta(String id) { return (Label) loader.getNamespace().get(id); }
        Button boton(String id) { return (Button) loader.getNamespace().get(id); }
        VBox lista() { return (VBox) loader.getNamespace().get("listaNotificaciones"); }
        void comprobar(int total, int inventario, int atencion) {
            assertEquals(String.format("%02d", total), etiqueta("totalPendientes").getText());
            assertEquals(String.format("%02d", inventario), etiqueta("totalInventario").getText());
            assertEquals(String.format("%02d", atencion), etiqueta("totalAtencion").getText());
            assertEquals(total, lista().getChildren().size());
        }
    }

    static void enFx(Accion accion) throws Exception {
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
