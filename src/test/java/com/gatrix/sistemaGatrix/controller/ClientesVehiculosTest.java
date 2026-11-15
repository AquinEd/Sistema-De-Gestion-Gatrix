package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.ClientesVehiculosController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.data.domain.*;
import java.util.*;
import java.util.concurrent.*;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** JavaFX y Spring reales; servicio simulado y datos sintéticos, sin datasource. */
class ClientesVehiculosTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }
    static final ClienteResumen A = new ClienteResumen(7,"Cliente sintético A",TipoDocumento.DNI,"10000001");
    static final ClienteResumen B = new ClienteResumen(8,"Cliente sintético B",TipoDocumento.CE,"Ab-123");
    static Page<ClienteResumen> pagina(List<ClienteResumen> filas, int indice, long total) {
        return new PageImpl<>(filas, PageRequest.of(indice,15),total);
    }
    static ClienteConsultaService.Ficha ficha(ClienteResumen c, int cantidad) {
        return new ClienteConsultaService.Ficha(new ClienteDetalle(c.id(),c.nombreRazon(),c.tipoDocumento(),c.nroDocumento(),"900000001",null),
                java.util.stream.IntStream.range(0,cantidad).mapToObj(i -> new VehiculoResumen(i,"SYN-"+i,"Marca","Modelo","Azul","Sedán")).toList());
    }

    @Test void seleccionVehiculosVaciosBusquedaDebounceYLimpiar() throws Exception {
        fx(() -> { try(var v = new Vista()) {
            v.esperarFilas();
            v.tabla().getSelectionModel().select(0); pausa(150);
            assertEquals(A.nombreRazon(),v.label("detalleNombre").getText());
            assertEquals(3,v.vehiculos().getChildren().size());
            v.tabla().getSelectionModel().select(1); pausa(150);
            assertTrue(((Label)v.vehiculos().getChildren().getFirst()).getText().contains("no tiene vehículos"));
            clearInvocations(v.servicio);
            v.buscar().setText("s"); v.buscar().setText("sin"); v.buscar().setText("sin resultado");
            assertEquals("Selecciona un cliente",v.label("detalleNombre").getText());
            pausa(200); verifyNoInteractions(v.servicio);
            pausa(300);
            verify(v.servicio).buscar("sin resultado",0);
            assertTrue(v.tabla().getItems().isEmpty());
            assertNull(v.tabla().getSelectionModel().getSelectedItem());
            clearInvocations(v.servicio);
            v.boton("btnLimpiar").fire(); pausa(200);
            assertEquals("",v.buscar().getText());
            assertEquals(2,v.tabla().getItems().size());
            verify(v.servicio).buscar("",0);
            verifyNoMoreInteractions(v.servicio);
        }});
    }

    @Test void refrescarConservaBusquedaPaginaYSeleccionPorIdYEliminacionLimpia() throws Exception {
        fx(() -> { try(var v = new Vista()) {
            v.esperarFilas();
            when(v.servicio.buscar("Cliente",0)).thenReturn(pagina(List.of(A,B),0,16));
            when(v.servicio.buscar("Cliente",1)).thenReturn(pagina(List.of(B),1,16));
            v.buscar().setText("Cliente"); pausa(550);
            v.boton("siguiente").fire(); pausa(200);
            v.tabla().getSelectionModel().select(0); pausa(150);
            when(v.servicio.detalle(8)).thenReturn(ficha(B,5));
            clearInvocations(v.servicio);
            v.boton("btnRefrescar").fire(); pausa(200);
            assertEquals("Cliente",v.buscar().getText());
            assertEquals("2 / 2",v.label("paginaActual").getText());
            assertEquals(B,v.tabla().getSelectionModel().getSelectedItem());
            assertEquals(5,v.vehiculos().getChildren().size());
            verify(v.servicio).buscar("Cliente",1); verify(v.servicio).detalle(8);
            verifyNoMoreInteractions(v.servicio);
            when(v.servicio.buscar("Cliente",1)).thenReturn(pagina(List.of(A),0,1));
            v.boton("btnRefrescar").fire(); pausa(200);
            assertNull(v.tabla().getSelectionModel().getSelectedItem());
            assertEquals("Selecciona un cliente",v.label("detalleNombre").getText());
            assertEquals("1 / 1",v.label("paginaActual").getText());
            clearInvocations(v.servicio);
            v.buscar().setText("nuevo"); pausa(550);
            verify(v.servicio).buscar("nuevo",0);
        }});
    }

    @Test void detalleTardioNoReemplazaClienteActualNiSesionAnterior() throws Exception {
        fx(() -> { try(var v = new Vista()) {
            v.esperarFilas();
            var iniciada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
            when(v.servicio.detalle(7)).thenAnswer(i -> { iniciada.countDown(); assertTrue(liberar.await(5,TimeUnit.SECONDS)); return ficha(A,3); });
            v.tabla().getSelectionModel().select(0);
            assertTrue(iniciada.await(2,TimeUnit.SECONDS));
            v.tabla().getSelectionModel().select(1); pausa(150);
            liberar.countDown(); pausa(150);
            assertEquals(B.nombreRazon(),v.label("detalleNombre").getText());
            when(v.servicio.detalle(7)).thenAnswer(i -> { v.sesion.cerrarSesion(); return ficha(A,3); });
            v.tabla().getSelectionModel().select(0); pausa(150);
            assertNotEquals(A.nombreRazon(),v.label("detalleNombre").getText());
        }});
    }

    @Test void busquedaTardiaDesacopleYReaperturaNoAcumulanConsultas() throws Exception {
        fx(() -> { try(var v = new Vista()) {
            v.esperarFilas();
            var iniciada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
            when(v.servicio.buscar("vieja",0)).thenAnswer(i -> { iniciada.countDown(); assertTrue(liberar.await(5,TimeUnit.SECONDS)); return pagina(List.of(A),0,1); });
            v.buscar().setText("vieja"); pausa(450); assertTrue(iniciada.await(2,TimeUnit.SECONDS));
            v.buscar().setText("nueva"); pausa(500); liberar.countDown(); pausa(150);
            assertTrue(v.tabla().getItems().isEmpty());
            v.buscar().setText("pendiente");
            v.stage.getScene().setRoot(new StackPane()); pausa(500);
            verify(v.servicio,never()).buscar("pendiente",0);
            assertTrue(v.tabla().getItems().isEmpty());
            v.stage.getScene().setRoot(v.root); pausa(200);
            clearInvocations(v.servicio);
            v.boton("btnRefrescar").fire(); pausa(150);
            verify(v.servicio).buscar("pendiente",0); verifyNoMoreInteractions(v.servicio);
        }});
    }

    @Test void clienteEliminadoYDenegacionLimpianDatosSinMensajeTecnicoSensible() throws Exception {
        fx(() -> { try(var v = new Vista()) {
            v.esperarFilas();
            when(v.servicio.detalle(7)).thenThrow(new NoSuchElementException("interno"));
            v.tabla().getSelectionModel().select(0); pausa(150);
            assertNull(v.tabla().getSelectionModel().getSelectedItem());
            assertTrue(v.label("detalleNombre").getText().contains("ya no está disponible"));
            verifyNoInteractions(v.alertas);
            when(v.servicio.buscar("",0)).thenThrow(new IllegalStateException("SQL datos privados"));
            v.boton("btnRefrescar").fire(); pausa(150);
            assertTrue(v.tabla().getItems().isEmpty());
            verify(v.alertas).error(any(),eq("Clientes y vehículos"),eq("No se pudo consultar la información. Inténtalo de nuevo."));
        }});
    }

    @Test void estilosSoloConsultaResponsividadYMuchosVehiculos() throws Exception {
        fx(() -> { try(var v = new Vista()) {
            v.esperarFilas();
            verify(v.servicio).buscar("",0);
            assertTrue(v.contexto.isPrototype("clientesVehiculosController"));
            when(v.servicio.detalle(7)).thenReturn(ficha(A,35));
            v.tabla().getSelectionModel().select(0); pausa(200);
            assertEquals(35,v.vehiculos().getChildren().size());
            for (int ancho : new int[]{740,1060,1380,740,1060}) {
                v.stage.setWidth(ancho); v.stage.setHeight(620); pausa(180);
                v.root.applyCss(); v.root.layout();
                var paneles = (FlowPane)v.nodo("paneles");
                var tabla = (VBox)v.nodo("tablaPanel"); var detalle = (VBox)v.nodo("detallePanel");
                assertTrue(tabla.getBoundsInParent().getMaxX() <= paneles.getWidth()+1);
                assertTrue(detalle.getBoundsInParent().getMaxX() <= paneles.getWidth()+1);
                if (ancho < 1100) assertTrue(detalle.getLayoutY() > tabla.getLayoutY());
                assertTrue(v.root.getContent().getBoundsInLocal().getHeight() > v.root.getViewportBounds().getHeight());
                for (String id : List.of("buscar","btnLimpiar","btnRefrescar")) {
                    var caja = v.nodo(id).localToScene(v.nodo(id).getBoundsInLocal());
                    assertTrue(caja.getMaxX() <= v.stage.getScene().getWidth()+1,id);
                }
            }
            assertTrue(v.root.getStylesheets().getFirst().endsWith("/css/finanzas.css"));
            assertTrue(v.root.getStylesheets().getLast().endsWith("/css/empleados.css"));
            assertTrue(v.tabla().getStyleClass().contains("gatrix-selection-table"));
            var botones = v.root.getContent().lookupAll(".button").stream().map(Button.class::cast).map(Button::getText).toList();
            assertEquals(Set.of("Limpiar","Refrescar","‹","›"),new HashSet<>(botones));
            assertFalse(v.tabla().getColumns().stream().anyMatch(TableColumn::isSortable));
            var captura = System.getProperty("gatrix.captureDir");
            if (captura != null) {
                v.stage.setWidth(1380); pausa(200);
                guardar(v.stage.getScene().snapshot(null),java.nio.file.Path.of(captura,"clientes-1380.png"));
                v.stage.setWidth(740); pausa(200);
                guardar(v.stage.getScene().snapshot(null),java.nio.file.Path.of(captura,"clientes-740.png"));
            }
        }});
    }

    @Test @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="gatrix.resourceJar",matches=".+")
    void recursosCarganDesdeJar() throws Exception {
        fx(() -> { try(var v = new Vista()) {
            String base = "jar:"+java.nio.file.Path.of(System.getProperty("gatrix.resourceJar")).toAbsolutePath().toUri()+"!/BOOT-INF/classes/";
            var loader = new FXMLLoader(java.net.URI.create(base+"views/modulos/clientes-vehiculos.fxml").toURL());
            loader.setControllerFactory(v.contexto::getBean);
            ScrollPane root = loader.load();
            assertEquals(List.of(base+"css/finanzas.css",base+"css/empleados.css"),root.getStylesheets());
            for (var n : root.getContent().lookupAll("ImageView")) {
                var imagen = ((javafx.scene.image.ImageView)n).getImage();
                assertTrue(imagen.getUrl().startsWith(base)); assertFalse(imagen.isError());
            }
        }});
    }

    static void guardar(javafx.scene.image.WritableImage imagen, java.nio.file.Path ruta) throws Exception {
        int w=(int)imagen.getWidth(),h=(int)imagen.getHeight();
        var rgb=new java.awt.image.BufferedImage(w,h,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        int[] pixeles=new int[w*h];
        imagen.getPixelReader().getPixels(0,0,w,h,javafx.scene.image.PixelFormat.getIntArgbInstance(),pixeles,0,w);
        rgb.setRGB(0,0,w,h,pixeles,0,w); javax.imageio.ImageIO.write(rgb,"png",ruta.toFile());
    }
    static void pausa(int ms) {
        var clave=new Object(); var p=new javafx.animation.PauseTransition(javafx.util.Duration.millis(ms));
        p.setOnFinished(e -> Platform.exitNestedEventLoop(clave,null)); p.play(); Platform.enterNestedEventLoop(clave);
    }
    static class Vista implements AutoCloseable {
        final AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext();
        final ClienteConsultaService servicio = mock(ClienteConsultaService.class);
        final SesionManager sesion = new SesionManager();
        final AlertManager alertas = mock(AlertManager.class);
        final org.springframework.context.ApplicationContext previo = Navigator.getApplicationContext();
        final Stage stage = new Stage(); final FXMLLoader loader; final ScrollPane root;
        Vista() throws Exception {
            sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
            when(servicio.buscar(anyString(),anyInt())).thenReturn(pagina(List.of(),0,0));
            when(servicio.buscar("",0)).thenReturn(pagina(List.of(A,B),0,2));
            when(servicio.detalle(7)).thenReturn(ficha(A,3)); when(servicio.detalle(8)).thenReturn(ficha(B,0));
            contexto.getBeanFactory().registerSingleton("consultas",servicio);
            contexto.getBeanFactory().registerSingleton("sesion",sesion);
            contexto.getBeanFactory().registerSingleton("alertas",alertas);
            contexto.register(ClientesVehiculosController.class); contexto.refresh();
            Navigator.setApplicationContext(contexto);
            loader = new FXMLLoader(getClass().getResource("/views/modulos/clientes-vehiculos.fxml"));
            loader.setControllerFactory(contexto::getBean); root=loader.load();
            var scene=new Scene(root,1060,680); StyleManager.applyModules(scene); stage.setScene(scene); stage.show();
        }
        void esperarFilas() { pausa(250); assertEquals(2,tabla().getItems().size()); }
        javafx.scene.Node nodo(String id) { return (javafx.scene.Node)loader.getNamespace().get(id); }
        Label label(String id) { return (Label)nodo(id); }
        Button boton(String id) { return (Button)nodo(id); }
        TextField buscar() { return (TextField)nodo("buscar"); }
        VBox vehiculos() { return (VBox)nodo("vehiculos"); }
        @SuppressWarnings("unchecked") TableView<ClienteResumen> tabla() { return (TableView<ClienteResumen>)nodo("tabla"); }
        public void close() { stage.close(); stage.setScene(null); contexto.close(); Navigator.setApplicationContext(previo); }
    }
}
