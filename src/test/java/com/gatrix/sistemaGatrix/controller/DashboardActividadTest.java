package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.DashboardController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.scene.layout.TilePane;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Controlador/FXML/CSS reales con fábrica Spring y repositorios dobles; sin PostgreSQL. */
class DashboardActividadTest {
    @BeforeAll static void fx() throws Exception { NotificacionesVisibilidadTest.iniciarFx(); }

    @Test void tarjetasRealesSeActualizanSinAcumularseYLimpianTrasRevocacion() throws Exception {
        NotificacionesVisibilidadTest.enFx(() -> {
            var f = vista();
            var repo = f.beans.getBean(MovimientoInventarioRepository.class);
            when(repo.findActividad(any(), any())).thenReturn(List.of(movimiento()));
            var c = (DashboardController) f.controlador;
            c.actualizar(); FxTestSupport.awaitAll();
            assertEquals(1, lista(f).getChildren().size());
            assertEquals("Salida de inventario", ((Label) tarjeta(f).lookup(".activity-title")).getText());
            assertTrue(((Label) tarjeta(f).lookup(".activity-reference")).getText().contains("Producto #7"));
            assertFalse(f.etiqueta("estadoActividad").isManaged());
            clearInvocations(repo);
            c.actualizar(); FxTestSupport.awaitAll();
            assertEquals(1, lista(f).getChildren().size());
            verify(repo, times(1)).findActividad(any(), any());
            f.vigente.getEmpleado().setCargo(Cargo.RECEPCIONISTA);
            clearInvocations(repo);
            c.actualizar(); FxTestSupport.awaitAll();
            assertTrue(lista(f).getChildren().isEmpty());
            verifyNoInteractions(repo);
            f.vigente.setActivo(false);
            c.actualizar(); FxTestSupport.awaitAll();
            assertTrue(lista(f).getChildren().isEmpty());
        });
    }

    @Test void falloDeActividadConservaIndicadoresYNoSeConfundeConVacio() throws Exception {
        NotificacionesVisibilidadTest.enFx(() -> {
            var f = vista();
            when(f.beans.getBean(MovimientoInventarioRepository.class).findActividad(any(), any()))
                    .thenThrow(new IllegalStateException("Fallo técnico de prueba"));
            ((DashboardController) f.controlador).actualizar(); FxTestSupport.awaitAll();
            assertTrue(lista(f).getChildren().isEmpty());
            assertTrue(f.etiqueta("estadoActividad").getText().startsWith("No se pudo cargar"));
            assertTrue(f.etiqueta("ingresos").getText().contains("10"));
            assertEquals("0", f.etiqueta("servicios").getText());
        });
    }

    @Test void accionAbreModuloYRevalidaAntesDeNavegar() throws Exception {
        NotificacionesVisibilidadTest.enFx(() -> {
            var f = vista();
            when(f.beans.getBean(MovimientoInventarioRepository.class).findActividad(any(), any()))
                    .thenReturn(List.of(movimiento()));
            ((DashboardController) f.controlador).actualizar(); FxTestSupport.awaitAll();
            try (var nav = mockStatic(Navigator.class)) {
                nav.when(() -> Navigator.showModule("/views/modulos/almacen.fxml")).thenReturn(true);
                accion(f).fire(); FxTestSupport.awaitAll();
                nav.verify(() -> Navigator.showModule("/views/modulos/almacen.fxml"));
            }
            ((DashboardController) f.controlador).actualizar(); FxTestSupport.awaitAll();
            f.vigente.getEmpleado().setCargo(Cargo.RECEPCIONISTA);
            try (var nav = mockStatic(Navigator.class)) {
                accion(f).fire(); FxTestSupport.awaitAll();
                nav.verify(() -> Navigator.showModule(anyString()), never());
                assertTrue(lista(f).getChildren().isEmpty());
            }
        });
    }

    @Test void fxmlCssYTarjetasSeAdaptanATamanosNormalYAmplio() throws Exception {
        NotificacionesVisibilidadTest.enFx(() -> {
            var f = vista();
            when(f.beans.getBean(MovimientoInventarioRepository.class).findActividad(any(), any()))
                    .thenReturn(List.of(movimiento()));
            ((DashboardController) f.controlador).actualizar(); FxTestSupport.awaitAll();
            Parent root = f.loader.getRoot();
            Scene scene = new Scene(root, 860, 720);
            StyleManager.applyModules(scene);
            for (int ancho : new int[]{860, 1380}) {
                root.resize(ancho, 720);
                root.applyCss(); root.layout();
                assertTrue(tarjeta(f).getWidth() >= 280);
                assertTrue(tarjeta(f).getWidth() < lista(f).getWidth() / 1.5);
                comprobarTarjeta(tarjeta(f));
                var imagen = root.snapshot(null, null);
                var salida = new java.awt.image.BufferedImage((int) imagen.getWidth(), (int) imagen.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                for (int y=0;y<salida.getHeight();y++) for(int x=0;x<salida.getWidth();x++)
                    salida.setRGB(x,y,imagen.getPixelReader().getArgb(x,y));
                var ruta = java.nio.file.Path.of("target/dashboard-actividad-5e/ajuste-visual/dashboard-" + ancho + ".png");
                java.nio.file.Files.createDirectories(ruta.getParent());
                javax.imageio.ImageIO.write(salida,"png",ruta.toFile());
            }
        });
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 3, 8})
    void distribuyeEventosSinDuplicarNiDesbordarAlCambiarAncho(int cantidad) throws Exception {
        NotificacionesVisibilidadTest.enFx(() -> {
            var f = vista();
            var datos = java.util.stream.IntStream.range(0, cantidad).mapToObj(i -> movimiento(i + 1,
                    "Producto con una descripción muy larga para comprobar la referencia completa y su identificación "
                            + "sin superponer texto, fecha ni controles ".repeat(5))).toList();
            when(f.beans.getBean(MovimientoInventarioRepository.class).findActividad(any(), any())).thenReturn(datos);
            var c = (DashboardController) f.controlador;
            c.actualizar(); FxTestSupport.awaitAll();
            Parent root = f.loader.getRoot();
            Scene scene = new Scene(root, 1100, 800);
            StyleManager.applyModules(scene);
            // Se reutilizan las mismas tarjetas: el tamaño no vuelve a consultar ni reordena los hechos.
            var nodos = List.copyOf(lista(f).getChildren());
            clearInvocations(f.beans.getBean(MovimientoInventarioRepository.class));
            for (int ancho : new int[]{1100, 760, 430, 1100}) {
                root.resize(ancho, 800);
                for (int paso = 0; paso < 4; paso++) { root.applyCss(); root.layout(); }
                assertEquals(nodos, lista(f).getChildren());
                assertEquals(cantidad, lista(f).getChildren().size());
                assertEquals(cantidad == 0, f.etiqueta("estadoActividad").isManaged());
                int columnasEsperadas = ancho == 1100 ? 3 : ancho == 760 ? 2 : 1;
                for (int i = 0; i < cantidad; i++) {
                    VBox tarjeta = (VBox) lista(f).getChildren().get(i);
                    comprobarTarjeta(tarjeta);
                    assertTrue(tarjeta.getBoundsInParent().getMaxX() <= lista(f).getWidth() + 1);
                    Label referencia = (Label) tarjeta.lookup(".activity-reference");
                    assertTrue(referencia.getText().startsWith("Movimiento #" + (i + 1)));
                    assertEquals(referencia.getText(), referencia.getTooltip().getText());
                    if (i < columnasEsperadas) assertEquals(nodos.getFirst().getLayoutY(), tarjeta.getLayoutY(), 1);
                    else assertTrue(tarjeta.getLayoutY() > nodos.getFirst().getLayoutY());
                }
                capturar(lista(f).getParent(), cantidad + "-eventos-" + ancho);
            }
            verifyNoInteractions(f.beans.getBean(MovimientoInventarioRepository.class));
        });
    }

    @Test void categoriasConservanTextoIconoYColorDiferenciado() throws Exception {
        NotificacionesVisibilidadTest.enFx(() -> {
            var f = new NotificacionesVisibilidadTest.Vista(Cargo.ADMINISTRADOR, "modulos/dashboard", DashboardController.class);
            when(f.beans.getBean(MovimientoInventarioRepository.class).findActividad(any(), any())).thenReturn(List.of(movimiento()));
            when(f.pagos.findActividad(any(), any(), any())).thenReturn(List.of(movimiento()));
            when(f.ordenes.findActividadEntregada(any(), any())).thenReturn(List.of(movimiento()));
            ((DashboardController) f.controlador).actualizar(); FxTestSupport.awaitAll();
            Parent root = f.loader.getRoot();
            Scene scene = new Scene(root, 1100, 800); StyleManager.applyModules(scene);
            root.applyCss(); root.layout();
            var colores = new java.util.HashSet<javafx.scene.paint.Paint>();
            for (String categoria : List.of("atencion", "almacen", "finanzas")) {
                var tarjeta = (VBox) lista(f).lookup(".activity-" + categoria);
                assertNotNull(tarjeta);
                assertNotNull(tarjeta.lookup(".activity-symbol"));
                colores.add(((Label) tarjeta.lookup(".activity-category")).getTextFill());
                assertTrue(((Button) tarjeta.lookup(".activity-action")).getText().startsWith("Abrir "));
            }
            assertEquals(3, colores.size());
            capturar(lista(f).getParent(), "categorias");
        });
    }

    static void comprobarTarjeta(VBox tarjeta) {
        assertTrue(tarjeta.getHeight() <= 130, "La tarjeta debe conservar una altura compacta sin crecer con textos largos");
        Button boton = (Button) tarjeta.lookup(".activity-action");
        Label fecha = (Label) tarjeta.lookup(".activity-date");
        assertTrue(boton.getBoundsInParent().getMaxX() <= ((javafx.scene.layout.Region) boton.getParent()).getWidth() + 1);
        assertTrue(fecha.getBoundsInParent().getMaxX() <= boton.getBoundsInParent().getMinX());
        assertTrue(boton.getHeight() >= boton.minHeight(-1));
    }

    static void capturar(Node nodo, String nombre) throws Exception {
        var imagen = nodo.snapshot(null, null);
        var salida = new java.awt.image.BufferedImage((int) imagen.getWidth(), (int) imagen.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < salida.getHeight(); y++) for (int x = 0; x < salida.getWidth(); x++)
            salida.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
        var ruta = java.nio.file.Path.of("target/dashboard-actividad-5e/ajuste-visual/" + nombre + ".png");
        java.nio.file.Files.createDirectories(ruta.getParent());
        javax.imageio.ImageIO.write(salida, "png", ruta.toFile());
    }

    @Test void shellRealPermiteMaximizarRestaurarYReabrirDashboardConControladoresDistintos() throws Exception {
        var estado = new ShellVista[1];
        try {
            NotificacionesVisibilidadTest.enFx(() -> {
                estado[0] = new ShellVista();
            });
            esperarAnimacion();
            NotificacionesVisibilidadTest.enFx(() -> {
                estado[0].comprobar();
                capturar(estado[0].stage.getScene().getRoot(), "shell-normal");
                estado[0].stage.setMaximized(true);
            });
            esperarAnimacion();
            NotificacionesVisibilidadTest.enFx(() -> {
                assertTrue(estado[0].stage.isMaximized());
                estado[0].comprobar();
                capturar(estado[0].stage.getScene().getRoot(), "shell-maximizada");
                estado[0].stage.setMaximized(false);
            });
            esperarAnimacion();
            NotificacionesVisibilidadTest.enFx(() -> {
                assertFalse(estado[0].stage.isMaximized());
                estado[0].comprobar();
                capturar(estado[0].stage.getScene().getRoot(), "shell-restaurada");
                var anterior = estado[0].stage.getScene().lookup("#listaActividad");
                assertTrue(Navigator.showModule("/views/modulos/dashboard.fxml"));
                assertNotSame(anterior, estado[0].stage.getScene().lookup("#listaActividad"));
                estado[0].comprobar();
            });
        } finally {
            NotificacionesVisibilidadTest.enFx(() -> { if (estado[0] != null) estado[0].close(); });
        }
    }

    static void esperarAnimacion() throws Exception {
        var fin = new java.util.concurrent.CountDownLatch(1);
        NotificacionesVisibilidadTest.enFx(() -> {
            var espera = new javafx.animation.PauseTransition(javafx.util.Duration.millis(450));
            espera.setOnFinished(e -> fin.countDown());
            espera.play();
        });
        assertTrue(fin.await(5, java.util.concurrent.TimeUnit.SECONDS), "JavaFX debe completar sus transiciones sin bloquear el hilo UI");
    }

    static class ShellVista implements AutoCloseable {
        final javafx.stage.Stage anterior = Navigator.stage();
        final org.springframework.context.ApplicationContext contextoAnterior = Navigator.getApplicationContext();
        final Object shellAnterior;
        final javafx.stage.Stage stage = new javafx.stage.Stage();
        final org.springframework.context.support.GenericApplicationContext contexto;
        final java.util.List<DashboardController> dashboards = new java.util.ArrayList<>();
        ShellVista() throws Exception {
            var campo = Navigator.class.getDeclaredField("shell"); campo.setAccessible(true);
            shellAnterior = campo.get(null);
            var f = vista();
            when(f.beans.getBean(MovimientoInventarioRepository.class).findActividad(any(), any()))
                    .thenReturn(java.util.stream.IntStream.rangeClosed(1, 8)
                            .mapToObj(i -> movimiento(i, "Producto de prueba visual")).toList());
            contexto = new org.springframework.context.support.GenericApplicationContext(f.beans);
            contexto.registerBean(DashboardController.class, () -> {
                var controller = f.crear(DashboardController.class); dashboards.add(controller); return controller;
            }, d -> d.setScope("prototype"));
            contexto.registerBean(com.gatrix.sistemaGatrix.controller.global.ShellController.class,
                    () -> f.crear(com.gatrix.sistemaGatrix.controller.global.ShellController.class));
            FxTestSupport.register(contexto); contexto.refresh();
            assertTrue(contexto.isPrototype("com.gatrix.sistemaGatrix.controller.modulos.DashboardController"));
            Navigator.init(stage); Navigator.setApplicationContext(contexto);
            stage.setWidth(1080); stage.setHeight(800);
            assertTrue(Navigator.showShell("/views/modulos/dashboard.fxml"));
            stage.setOpacity(0); stage.show();
        }
        void comprobar() {
            FxTestSupport.await(dashboards.getLast());
            var root = stage.getScene().getRoot(); root.applyCss(); root.layout();
            var lista = (TilePane) root.lookup("#listaActividad");
            assertNotNull(lista); assertEquals(8, lista.getChildren().size());
            assertTrue(lista.getWidth() > 500);
            for (var nodo : lista.getChildren()) comprobarTarjeta((VBox) nodo);
        }
        public void close() throws Exception {
            stage.close();
            if (anterior != null) Navigator.init(anterior);
            else { var campo = Navigator.class.getDeclaredField("stage"); campo.setAccessible(true); campo.set(null, null); }
            Navigator.setApplicationContext(contextoAnterior);
            var campo = Navigator.class.getDeclaredField("shell"); campo.setAccessible(true); campo.set(null, shellAnterior);
            contexto.close();
        }
    }

    static NotificacionesVisibilidadTest.Vista vista() throws Exception {
        return new NotificacionesVisibilidadTest.Vista(Cargo.OPERARIO, "modulos/dashboard", DashboardController.class);
    }
    static TilePane lista(NotificacionesVisibilidadTest.Vista f) { return (TilePane) f.loader.getNamespace().get("listaActividad"); }
    static Button accion(NotificacionesVisibilidadTest.Vista f) { return (Button) tarjeta(f).lookup(".activity-action"); }
    static VBox tarjeta(NotificacionesVisibilidadTest.Vista f) { return (VBox) lista(f).getChildren().getFirst(); }
    static ActividadDato movimiento() {
        return movimiento(3, "Producto de prueba visual");
    }
    static ActividadDato movimiento(int id, String nombre) {
        return new ActividadDato() {
            public Integer getId() { return id; }
            public Integer getReferencia() { return 7; }
            public String getNombre() { return nombre; }
            public TipoMovimiento getTipo() { return TipoMovimiento.SALIDA; }
            public LocalDateTime getFecha() { return LocalDateTime.now().minusMinutes(id); }
        };
    }
}
