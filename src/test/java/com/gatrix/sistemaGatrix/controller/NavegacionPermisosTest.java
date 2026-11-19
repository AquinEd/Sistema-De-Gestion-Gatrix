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
    @CsvSource({"RECEPCIONISTA,almacen", "OPERARIO,atencion", "OPERARIO,finanzas", "OPERARIO,clientes-vehiculos", "ADMINISTRADOR,mis-atenciones", "RECEPCIONISTA,mis-atenciones"})
    void shellDeniegaSinCargarNiAlterarContenidoOSeleccion(Cargo cargo, String modulo) throws Exception {
        enFx(() -> {
            try (var f = new Vista(cargo)) {
                assertDoesNotThrow(() -> f.shell.showContent(ruta(modulo)));
                f.comprobarDenegacion();
            }
        });
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(Cargo.class)
    void clientesVehiculosMenuRutaYSeleccionActiva(Cargo cargo) throws Exception {
        enFx(() -> { try(var f = new Vista(cargo)) {
            var boton = f.botonShell("btnClientesVehiculos");
            assertEquals(cargo != Cargo.OPERARIO,boton.isVisible());
            assertEquals(cargo != Cargo.OPERARIO,boton.isManaged());
            assertTrue(boton.getStyleClass().contains("nav-btn"));
            if (cargo == Cargo.OPERARIO) {
                assertFalse(f.shell.showContent(ruta("clientes-vehiculos")));
                verifyNoInteractions(f.clientes);
                verify(f.contexto,never()).getBean(com.gatrix.sistemaGatrix.controller.modulos.ClientesVehiculosController.class);
            } else {
                boton.fire(); FxTestSupport.awaitAll(); pulsar(200);
                assertTrue(boton.getStyleClass().contains("nav-active"));
                assertFalse(f.botonShell("btnDashboard").getStyleClass().contains("nav-active"));
                assertInstanceOf(javafx.scene.control.ScrollPane.class,f.host.getChildren().getFirst());
                verify(f.clientes).buscar("",0);
            }
        }});
    }

    @Test void clientesShellMinimaNormalYMaximizadaMantieneNavegacionAccesible() throws Exception {
        enFx(() -> { try(var f = new Vista(Cargo.ADMINISTRADOR)) {
            com.gatrix.sistemaGatrix.util.style.StyleManager.applyModules(f.stage.getScene());
            f.botonShell("btnClientesVehiculos").fire(); FxTestSupport.awaitAll();
            f.stage.show();
            for (int ancho : new int[]{960,1280,0,1080,960}) {
                f.stage.setMaximized(ancho == 0);
                if (ancho != 0) { f.stage.setWidth(ancho); f.stage.setHeight(ancho == 960 ? 620 : 800); }
                pulsar(200);
                var ultimo = f.botonShell("btnFinanzas");
                var caja = ultimo.localToScene(ultimo.getBoundsInLocal());
                var scroll = f.stage.getScene().lookup("#menuScroll");
                assertTrue(caja.getMaxY() <= f.stage.getScene().getHeight() || scroll instanceof javafx.scene.control.ScrollPane,
                        "El menú completo debe ser visible o desplazable en Shell mínima");
                var captura = System.getProperty("gatrix.captureDir");
                if (captura != null && (ancho == 960 || ancho == 0))
                    ClientesVehiculosTest.guardar(f.stage.getScene().snapshot(null),java.nio.file.Path.of(captura,"shell-"+ancho+".png"));
            }
        }});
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
                boton(root, "Ver producto").fire(); FxTestSupport.awaitAll();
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
                abrir.fire(); FxTestSupport.awaitAll();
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
    void falloDeCargaAsincronaSeInformaComoErrorEnElModuloAbierto() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.ADMINISTRADOR)) {
                Parent root = f.notificaciones();
                when(f.productos.listarProductos()).thenThrow(new IllegalStateException("Inicialización simulada"));
                assertDoesNotThrow(() -> boton(root, "Ver producto").fire());
                FxTestSupport.awaitAll();
                assertFalse(f.dialogo.isShowing());
                assertNotSame(f.contenido, f.host.getChildren().getFirst());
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

    @Test void misAtencionesNavegaFiltraSeleccionaYConfirmaConLaShellReal() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.OPERARIO)) {
                var trabajo = new TrabajoAsignado(32, LocalDateTime.now().minusHours(1), null, null,
                        "ABC-123", "Lavado", EstadoOrden.EN_PROCESO);
                when(f.trabajos.pagina(any(), anyInt(), anyList())).thenReturn(List.of(trabajo));
                when(f.trabajos.detalle(32)).thenReturn(trabajo);
                assertTrue(f.botonShell("btnMisAtenciones").isVisible());
                assertFalse(f.botonShell("btnAtencion").isManaged());
                assertTrue(f.botonShell("btnAlmacen").isVisible());
                f.stage.setOpacity(0);
                f.stage.show();
                com.gatrix.sistemaGatrix.util.style.StyleManager.applyModules(f.stage.getScene());
                f.botonShell("btnMisAtenciones").fire(); FxTestSupport.awaitAll();
                assertTrue(f.botonShell("btnMisAtenciones").getStyleClass().contains("nav-active"));
                var root = (javafx.scene.control.ScrollPane)f.host.getChildren().getFirst();
                var contenido = root.getContent();
                var tabla = (javafx.scene.control.TableView<?>)contenido.lookup("#tabla");
                assertTrue(tabla.getStyleClass().contains("gatrix-selection-table"));
                assertTrue(root.getStylesheets().getLast().endsWith("/atencion.css"));
                pulsar(200);
                tabla.getSelectionModel().select(0);
                pulsar(150);
                String captura = System.getProperty("gatrix.misAtenciones.capturas");
                int paso = 0;
                for (int ancho : new int[]{960, 1280, 0, 960}) {
                    f.stage.setMaximized(ancho == 0);
                    if (ancho != 0) { f.stage.setWidth(ancho); f.stage.setHeight(ancho == 960 ? 620 : 900); }
                    pulsar(200);
                    if (captura != null) {
                        var imagen = f.stage.getScene().snapshot(null);
                        int w = (int)imagen.getWidth(), h = (int)imagen.getHeight();
                        var rgb = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        int[] pixeles = new int[w*h];
                        imagen.getPixelReader().getPixels(0,0,w,h,javafx.scene.image.PixelFormat.getIntArgbInstance(),pixeles,0,w);
                        rgb.setRGB(0,0,w,h,pixeles,0,w);
                        javax.imageio.ImageIO.write(rgb, "png", java.nio.file.Path.of(captura, ++paso + "-shell.png").toFile());
                    }
                    var panel = contenido.lookup("#filtrosPanel");
                    var limites = panel.localToScene(panel.getBoundsInLocal());
                    for (String id : List.of("buscar", "periodo", "estadoFiltro", "btnLimpiar", "btnRefrescar")) {
                        var nodo = contenido.lookup("#" + id);
                        var caja = nodo.localToScene(nodo.getBoundsInLocal());
                        assertTrue(caja.getMinX() >= limites.getMinX() && caja.getMaxX() <= limites.getMaxX(), id);
                    }
                }
                assertEquals(List.of(trabajo), tabla.getItems());
                tabla.getSelectionModel().select(0);
                pulsar(150);
                var boton = (Button)contenido.lookup("#finalizar");
                assertTrue(boton.isVisible());
                boton.fire(); FxTestSupport.awaitAll();
                verify(f.trabajos, never()).finalizar(any(), any());
                when(f.trabajos.pagina(any(), anyInt(), anyList())).thenReturn(List.of());
                when(f.alertas.confirmar(any(), anyString(), contains("#32"))).thenAnswer(inv -> {
                    boton.fire(); FxTestSupport.awaitAll();
                    return true;
                });
                var enHiloFx = new java.util.concurrent.atomic.AtomicBoolean(true);
                doAnswer(inv -> { enHiloFx.set(Platform.isFxApplicationThread()); return null; })
                        .when(f.trabajos).finalizar(trabajo, f.usuario);
                boton.fire(); FxTestSupport.awaitAll();
                pulsar(200);
                verify(f.trabajos).finalizar(trabajo, f.usuario);
                assertFalse(enHiloFx.get(), "Esperar un bloqueo de fila debe liberar el hilo JavaFX");
                assertTrue(tabla.getItems().isEmpty());
                assertFalse(boton.isManaged());
                assertNull(tabla.getSelectionModel().getSelectedItem());
                var buscar = (javafx.scene.control.TextField)contenido.lookup("#buscar");
                clearInvocations(f.trabajos);
                buscar.setText("la");
                buscar.setText("lavado");
                pulsar(550);
                verify(f.trabajos).pagina(argThat(x -> x.texto().equals("lavado")), eq(0), anyList());
            }
        });
    }

    @Test void detalleTardioNoSustituyeLaSeleccionYLasCabecerasOrdenanTodasLasPaginas() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.OPERARIO)) {
                var filas = java.util.stream.IntStream.rangeClosed(1, 11)
                        .mapToObj(i -> new TrabajoAsignado(i, LocalDateTime.now(), null, null,
                                "ABC-123", "Trabajo " + i, EstadoOrden.EN_PROCESO)).toList();
                when(f.trabajos.pagina(any(), eq(0), anyList())).thenReturn(filas);
                when(f.trabajos.pagina(any(), eq(1), anyList())).thenReturn(List.of(filas.getLast()));
                var liberar = new CountDownLatch(1);
                var iniciada = new CountDownLatch(1);
                when(f.trabajos.detalle(1)).thenAnswer(inv -> {
                    iniciada.countDown();
                    assertTrue(liberar.await(5, TimeUnit.SECONDS));
                    return filas.getFirst();
                });
                when(f.trabajos.detalle(2)).thenReturn(filas.get(1));
                f.botonShell("btnMisAtenciones").fire(); FxTestSupport.awaitAll();
                var root = (javafx.scene.control.ScrollPane)f.host.getChildren().getFirst();
                var tabla = (javafx.scene.control.TableView<?>)root.getContent().lookup("#tabla");
                pulsar(150);
                tabla.getSelectionModel().select(0);
                assertTrue(iniciada.await(2, TimeUnit.SECONDS));
                tabla.getSelectionModel().select(1);
                pulsar(150);
                liberar.countDown();
                pulsar(150);
                assertTrue(((javafx.scene.control.Label)root.getContent().lookup("#detalle")).getText().startsWith("#2 "));
                ((javafx.scene.control.TextField)root.getContent().lookup("#buscar")).setText("trabajo");
                pulsar(500);
                var cabecera = tabla.getColumns().get(2);
                cabecera.setSortType(javafx.scene.control.TableColumn.SortType.DESCENDING);
                ordenarPor(tabla, 2);
                pulsar(150);
                ((Button)root.getContent().lookup("#siguiente")).fire(); FxTestSupport.awaitAll();
                pulsar(150);
                assertEquals(List.of(filas.getLast()), tabla.getItems());
                verify(f.trabajos).pagina(argThat(x -> x.texto().equals("trabajo")), eq(1),
                        eq(List.of(new com.gatrix.sistemaGatrix.model.repository.TrabajosAsignadosRepository.Orden(
                                com.gatrix.sistemaGatrix.model.repository.TrabajosAsignadosRepository.Columna.PLACA, false))));
                assertNull(tabla.getSelectionModel().getSelectedItem());
                ((Button)root.getContent().lookup("#btnLimpiar")).fire(); FxTestSupport.awaitAll();
                pulsar(150);
                assertEquals(10, tabla.getItems().size());
                f.botonShell("btnDashboard").fire(); FxTestSupport.awaitAll();
                f.botonShell("btnMisAtenciones").fire(); FxTestSupport.awaitAll();
                pulsar(150);
                clearInvocations(f.trabajos);
                var nueva = (javafx.scene.control.ScrollPane)f.host.getChildren().getFirst();
                ((Button)nueva.getContent().lookup("#btnRefrescar")).fire(); FxTestSupport.awaitAll();
                pulsar(150);
                verify(f.trabajos).pagina(any(), eq(0), anyList());
            }
        });
    }

    private static <T> void ordenarPor(javafx.scene.control.TableView<T> tabla, int columna) {
        tabla.getSortOrder().setAll(List.of(tabla.getColumns().get(columna)));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="gatrix.resourceJar", matches=".+")
    void misAtencionesCargaRecursosRelativosDesdeJar() throws Exception {
        enFx(() -> {
            try (var f = new Vista(Cargo.OPERARIO)) {
                var base = "jar:" + java.nio.file.Path.of(System.getProperty("gatrix.resourceJar")).toAbsolutePath()
                        .toUri() + "!/BOOT-INF/classes/";
                var loader = new FXMLLoader(java.net.URI.create(base + "views/modulos/mis-atenciones.fxml").toURL());
                loader.setControllerFactory(f.contexto::getBean);
                javafx.scene.control.ScrollPane root = loader.load(); FxTestSupport.await(loader.getController());
                assertEquals(List.of(base+"css/finanzas.css", base+"css/atencion.css"), root.getStylesheets());
                for (var nodo : root.getContent().lookupAll("ImageView")) {
                    var img = ((javafx.scene.image.ImageView)nodo).getImage();
                    assertTrue(img.getUrl().startsWith(base));
                    assertFalse(img.isError());
                }
            }
        });
    }

    private static void pulsar(int ms) {
        var clave = new Object();
        var pausa = new javafx.animation.PauseTransition(javafx.util.Duration.millis(ms));
        pausa.setOnFinished(e -> Platform.exitNestedEventLoop(clave, null));
        pausa.play();
        Platform.enterNestedEventLoop(clave);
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
        final MisAtencionesService trabajos = mock(MisAtencionesService.class);
        final ClienteConsultaService clientes = mock(ClienteConsultaService.class);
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
                    .empleado(Empleado.builder().activo(true).cargo(cargo).nombres("Usuario").apellidos("Demo").build()).build();
            sesion.setUsuarioActual(usuario);
            when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(usuario));
            var acceso = new AccesoService(sesion, usuarios);
            contexto.getBeanFactory().registerSingleton("sesion", sesion);
            contexto.getBeanFactory().registerSingleton("acceso", acceso);
            contexto.getBeanFactory().registerSingleton("alertas", alertas);
            contexto.getBeanFactory().registerSingleton("auth", mock(AuthService.class));
            contexto.getBeanFactory().registerSingleton("dashboard", new DashboardController(atencion, productos, mock(PagoService.class), alertas, mock(com.gatrix.sistemaGatrix.model.service.ActividadRecienteService.class), FxTestSupport.executor()));
            contexto.getBeanFactory().registerSingleton("notificaciones", new NotificacionesController(notificaciones, alertas));
            contexto.getBeanFactory().registerSingleton("almacen", new AlmacenController(productos, mock(JdbcTemplate.class), FxTestSupport.executor(), alertas));
            contexto.getBeanFactory().registerSingleton("servicioAvisos", notificaciones);
            contexto.getBeanFactory().registerSingleton("trabajos", trabajos);
            when(clientes.buscar(anyString(),anyInt())).thenReturn(org.springframework.data.domain.Page.empty());
            contexto.getBeanFactory().registerSingleton("clientes", clientes);
            contexto.register(com.gatrix.sistemaGatrix.controller.modulos.ClientesVehiculosController.class);
            contexto.getBeanFactory().registerSingleton("reloj", java.time.Clock.systemDefaultZone());
            contexto.register(com.gatrix.sistemaGatrix.controller.modulos.MisAtencionesController.class);
            contexto.register(ShellController.class, LoginController.class,
                    com.gatrix.sistemaGatrix.controller.modulos.FiltrosAlmacenController.class);
            contexto.scan("com.gatrix.sistemaGatrix.util.navigation");
            FxTestSupport.register(contexto); contexto.refresh();
            assertTrue(contexto.isPrototype("shellController"));
            Navigator.init(stage);
            Navigator.setApplicationContext(contexto);
            loader = new FXMLLoader(getClass().getResource("/views/global/shell.fxml"));
            loader.setControllerFactory(contexto::getBean);
            Parent root = loader.load(); FxTestSupport.await(loader.getController());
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
            Parent root = notificaciones.load(); FxTestSupport.await(notificaciones.getController());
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
