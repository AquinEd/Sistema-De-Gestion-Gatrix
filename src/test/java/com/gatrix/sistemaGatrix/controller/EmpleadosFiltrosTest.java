package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.EmpleadosController;
import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.scene.Parent;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FXML y controles reales, fábrica Spring y servicios simulados; sin datasource. */
class EmpleadosFiltrosTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void limpiarReconstruyeUnaSolaVezSinConsultar() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.buscar().setText("ana"); v.estado().setValue("Activos");
            var cambios = new AtomicInteger();
            v.tabla().itemsProperty().addListener((javafx.beans.InvalidationListener)o -> { v.tabla().getItems(); cambios.incrementAndGet(); });
            clearInvocations(v.service);
            v.limpiar().fire(); FxTestSupport.awaitAll();
            assertEquals(1, cambios.get(), "Limpiar debe aplicar una sola vez ambos valores");
            assertEquals("", v.buscar().getText()); assertEquals("Todos", v.estado().getValue());
            assertEquals(3, v.tabla().getItems().size());
            assertEquals("3 registros", v.label("lblResultados").getText());
            verifyNoInteractions(v.service);
        }});
    }

    @Test void refrescoDeEmpleadoEliminadoLimpiaSeleccionYDetalle() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.tabla().getSelectionModel().select(1); FxTestSupport.awaitAll();
            when(v.service.listarEmpleados()).thenReturn(List.of(v.datos.getFirst()));
            v.controller.actualizar(); FxTestSupport.awaitAll();
            assertNull(v.tabla().getSelectionModel().getSelectedItem());
            assertEquals("Selecciona un empleado", v.label("detalleNombre").getText());
            assertTrue(((Button)v.loader.getNamespace().get("btnEditarSeleccionado")).isDisabled());
        }});
    }

    @Test void caracterizacionBusquedaPorNombreDniCodigoYUsuarioEnMemoria() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            clearInvocations(v.service);
            for (String texto : List.of(" ANA ", "10000001", "EMP-0001", "ana.admin", "Ana Prueba")) {
                v.buscar().setText(texto);
                assertEquals(List.of(v.datos.getFirst()), List.copyOf(v.tabla().getItems()), texto);
                assertEquals("1 registros", v.label("lblResultados").getText());
            }
            v.buscar().setText("sin coincidencias");
            assertTrue(v.tabla().getItems().isEmpty());
            assertNull(v.tabla().getSelectionModel().getSelectedItem());
            assertEquals("Selecciona un empleado", v.label("detalleNombre").getText());
            assertEquals("0 registros", v.label("lblResultados").getText());
            assertEquals("3", v.label("mTotal").getText(), "Los indicadores generales no dependen del filtro");
            verifyNoInteractions(v.service);
        }});
    }

    @Test void caracterizacionEstadosRealesYBusquedaCombinadaAutomatica() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            assertEquals(List.of("Todos","Activos","Inactivos","Con usuario","Sin usuario"), v.estado().getItems());
            clearInvocations(v.service);
            String[] estados = {"Activos","Inactivos","Con usuario","Sin usuario","Todos"};
            int[] cantidades = {2,1,2,1,3};
            var cambios = new AtomicInteger();
            v.tabla().itemsProperty().addListener((javafx.beans.InvalidationListener)o -> { v.tabla().getItems(); cambios.incrementAndGet(); });
            for (int i=0; i<estados.length; i++) {
                v.estado().setValue(estados[i]);
                assertEquals(1, cambios.getAndSet(0));
                assertEquals(cantidades[i], v.tabla().getItems().size());
                assertEquals(cantidades[i] + " registros", v.label("lblResultados").getText());
            }
            v.buscar().setText("Prueba"); v.estado().setValue("Inactivos");
            assertTrue(v.tabla().getItems().isEmpty());
            v.estado().setValue("Con usuario"); assertEquals(2, v.tabla().getItems().size());
            v.limpiar().fire(); FxTestSupport.awaitAll(); assertEquals(3, v.tabla().getItems().size());
            verifyNoInteractions(v.service);
        }});
    }

    @Test void refrescarConservaFiltrosSeleccionPorIdYUnaReconstruccion() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.buscar().setText("Prueba"); v.estado().setValue("Activos");
            v.tabla().getSelectionModel().select(v.datos.get(2)); FxTestSupport.awaitAll();
            var nueva = new EmpleadoVista(3,"30000003","Carla nueva","Prueba",Cargo.RECEPCIONISTA,true,"carla.rec",false,null);
            when(v.service.listarEmpleados()).thenReturn(List.of(v.datos.getFirst(), nueva));
            var cambios = new AtomicInteger();
            v.tabla().itemsProperty().addListener((javafx.beans.InvalidationListener)o -> { v.tabla().getItems(); cambios.incrementAndGet(); });
            clearInvocations(v.service);
            for (int i=0; i<3; i++) {
                v.refrescar().fire(); FxTestSupport.awaitAll();
                assertEquals(1, cambios.getAndSet(0));
                assertEquals("Prueba", v.buscar().getText());
                assertEquals("Activos", v.estado().getValue());
                assertEquals("Activos", v.estado().getSelectionModel().getSelectedItem());
                assertSame(nueva, v.tabla().getSelectionModel().getSelectedItem());
                assertEquals("Carla nueva Prueba", v.label("detalleNombre").getText());
            }
            verify(v.service,times(3)).listarEmpleados();
            verify(v.service,times(3)).ultimasAtenciones(3);
            verifyNoMoreInteractions(v.service);
            clearInvocations(v.service);
            cambios.set(0); v.buscar().setText("Carla");
            assertEquals(1, cambios.get()); verifyNoInteractions(v.service);
            assertEquals("1 registros", v.label("lblResultados").getText());
            assertEquals("2", v.label("mTotal").getText());
        }});
    }

    @Test void refrescoMantieneSeleccionEnOtraPaginaYLaLimpiaSiDejaDeCumplirFiltro() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var empleados = new ArrayList<EmpleadoVista>(v.datos);
            for (int i=4; i<=12; i++) empleados.add(new EmpleadoVista(i,"40000000","Persona","Prueba " + i,Cargo.OPERARIO,true,null,false,null));
            when(v.service.listarEmpleados()).thenReturn(empleados);
            v.refrescar().fire(); FxTestSupport.awaitAll();
            ((Button)v.loader.getNamespace().get("btnSiguiente")).fire(); FxTestSupport.awaitAll();
            v.tabla().getSelectionModel().select(2); FxTestSupport.awaitAll();
            var seleccionado = v.tabla().getSelectionModel().getSelectedItem();
            var cambios = new AtomicInteger();
            v.tabla().itemsProperty().addListener((javafx.beans.InvalidationListener)o -> { v.tabla().getItems(); cambios.incrementAndGet(); });
            v.refrescar().fire(); FxTestSupport.awaitAll();
            assertEquals(1,cambios.get()); assertEquals("2 / 2",v.label("lblPagina").getText());
            assertEquals(seleccionado.idEmpleado(),v.tabla().getSelectionModel().getSelectedItem().idEmpleado());
            v.estado().setValue("Inactivos");
            assertNull(v.tabla().getSelectionModel().getSelectedItem());
            assertEquals("Selecciona un empleado",v.label("detalleNombre").getText());
        }});
    }

    @Test void ordenacionPorCabeceraSeConservaTrasRefresco() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var columna = v.tabla().getColumns().get(1);
            columna.setSortType(TableColumn.SortType.DESCENDING);
            v.tabla().getSortOrder().setAll(columna); v.tabla().sort();
            assertEquals("carla.rec",v.tabla().getItems().getFirst().nombreUsuario());
            v.tabla().getSelectionModel().select(v.datos.get(2)); FxTestSupport.awaitAll();
            v.controller.actualizar(); FxTestSupport.awaitAll();
            assertEquals(List.of(columna),v.tabla().getSortOrder());
            assertEquals("carla.rec",v.tabla().getItems().getFirst().nombreUsuario());
            assertEquals(3,v.tabla().getSelectionModel().getSelectedItem().idEmpleado());
            assertTrue(v.tabla().getStyleClass().contains("gatrix-selection-table"));
        }});
    }

    @Test void refrescoDenegadoLimpiaDatosYDelegaAutorizacionSinAvisoDuplicado() throws Exception {
        fx(() -> { try (var v = new Vista(); var nav = mockStatic(com.gatrix.sistemaGatrix.util.navigation.Navigator.class)) {
            var error = new com.gatrix.sistemaGatrix.security.AccesoDenegadoException("Sin permiso");
            when(v.service.listarEmpleados()).thenThrow(error);
            nav.when(() -> com.gatrix.sistemaGatrix.util.navigation.Navigator.tratarAutorizacion(error)).thenReturn(true);
            v.refrescar().fire(); FxTestSupport.awaitAll();
            nav.verify(() -> com.gatrix.sistemaGatrix.util.navigation.Navigator.tratarAutorizacion(error),times(1));
            assertTrue(v.tabla().getItems().isEmpty()); assertNull(v.tabla().getSelectionModel().getSelectedItem());
            assertEquals("Selecciona un empleado",v.label("detalleNombre").getText());
            assertEquals("0 registros",v.label("lblResultados").getText());
            assertEquals("0",v.label("mTotal").getText());
            verifyNoInteractions(v.alerts);
        }});
    }

    static class Vista implements AutoCloseable {
        final EmpleadoGestionService service = mock(EmpleadoGestionService.class);
        final GenericApplicationContext context = new GenericApplicationContext();
        final FXMLLoader loader;
        final List<EmpleadoVista> datos = List.of(
                new EmpleadoVista(1,"10000001","Ana","Prueba",Cargo.ADMINISTRADOR,true,"ana.admin",true,null),
                new EmpleadoVista(2,"20000002","Bruno","Ejemplo",Cargo.OPERARIO,false,null,false,null),
                new EmpleadoVista(3,"30000003","Carla","Prueba",Cargo.RECEPCIONISTA,true,"carla.rec",false,null));
        final AlertManager alerts = mock(AlertManager.class);
        final EmpleadosController controller = new EmpleadosController(service, alerts, FxTestSupport.executor());
        final Parent root;
        Vista() throws Exception { this(EmpleadosFiltrosTest.class.getResource("/views/modulos/empleados.fxml")); }
        Vista(java.net.URL recurso) throws Exception {
            loader = new FXMLLoader(recurso);
            when(service.listarEmpleados()).thenReturn(datos);
            when(service.ultimasAtenciones(anyInt())).thenReturn(List.of());
            context.registerBean(EmpleadosController.class, () -> controller);
            FxTestSupport.register(context); context.refresh(); loader.setControllerFactory(context::getBean); root = loader.load(); FxTestSupport.await(loader.getController());
            var scene = new javafx.scene.Scene(root, 1000, 800);
            com.gatrix.sistemaGatrix.util.style.StyleManager.applyModules(scene);
            root.applyCss(); root.layout();
        }
        TextField buscar() { return (TextField)loader.getNamespace().get("buscar"); }
        @SuppressWarnings("unchecked") ComboBox<String> estado() { return (ComboBox<String>)loader.getNamespace().get("filtroEstado"); }
        @SuppressWarnings("unchecked") TableView<EmpleadoVista> tabla() { return (TableView<EmpleadoVista>)loader.getNamespace().get("tabla"); }
        Label label(String id) { return (Label)loader.getNamespace().get(id); }
        Button limpiar() { return (Button)loader.getNamespace().get("btnLimpiar"); }
        Button refrescar() { return (Button)loader.getNamespace().get("btnRefrescar"); }
        public void close() { context.close(); }
    }
}
