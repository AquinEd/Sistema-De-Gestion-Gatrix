package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;

import com.gatrix.sistemaGatrix.controller.dialogos.BoletaInternaController;
import com.gatrix.sistemaGatrix.controller.dialogos.NotificacionesController;
import com.gatrix.sistemaGatrix.controller.formularios.EmpleadoFormController;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FinanzasFormRegressionTest {
    @BeforeAll static void iniciar() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); latch.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException ex) { Platform.runLater(inicio); }
        assertTrue(latch.await(20, TimeUnit.SECONDS));
    }

    @Test void formularioRechazaClaveDeSoloEspaciosSinInvocarServicio() throws Exception {
        enFx(() -> {
            var service = mock(EmpleadoGestionService.class);
            var factory = mock(FormValidationSessionFactory.class);
            var alertas = mock(AlertManager.class);
            try (var session = new FormValidationSession()) {
                when(factory.create()).thenReturn(session);
                var controller = new EmpleadoFormController(service, factory, alertas);
                var loader = new FXMLLoader(getClass().getResource("/views/formularios/empleado-form.fxml"));
                loader.setControllerFactory(tipo -> controller);
                loader.load(); FxTestSupport.await(loader.getController());
                Stage stage = new Stage();
                controller.setDialogStage(stage);
                controller.configure(null, null);
                ((TextField) loader.getNamespace().get("dni")).setText("12345678");
                ((TextField) loader.getNamespace().get("nombres")).setText("Ana");
                ((TextField) loader.getNamespace().get("apellidos")).setText("Perez");
                ((ComboBox<Cargo>) loader.getNamespace().get("cargo")).setValue(Cargo.OPERARIO);
                ((CheckBox) loader.getNamespace().get("asociarCuenta")).setSelected(true);
                ((TextField) loader.getNamespace().get("nombreUsuario")).setText("ana.perez");
                ((PasswordField) loader.getNamespace().get("clave")).setText("        ");
                var guardar = EmpleadoFormController.class.getDeclaredMethod("guardar");
                guardar.setAccessible(true);
                guardar.invoke(controller);
                verifyNoInteractions(service);
                verify(alertas).advertencia(eq(stage), anyString(), anyString());
                stage.close();
            }
        });
    }

    @Test void facturaInvalidaNoAbreSelectorNiEmiteNiExporta() throws Exception {
        enFx(() -> {
            var service = mock(ComprobanteService.class);
            var exporter = mock(ComprobanteExportacionService.class);
            var alertas = mock(AlertManager.class);
            var controller = new BoletaInternaController(mock(AccesoService.class), service, exporter, alertas, FxTestSupport.executor());
            var loader = new FXMLLoader(getClass().getResource("/views/dialogos/boleta-interna.fxml"));
            loader.setControllerFactory(tipo -> controller);
            loader.load(); FxTestSupport.await(loader.getController());
            when(service.vistaPrevia(anyInt(), any())).thenThrow(new IllegalArgumentException("RUC inválido"));
            controller.configure(Pago.builder().idPago(5).build());
            FxTestSupport.await(controller);
            ((ComboBox<TipoComprobante>) loader.getNamespace().get("tipoComprobante")).setValue(TipoComprobante.FACTURA);
            FxTestSupport.await(controller);
            try (var chooser = mockConstruction(FileChooser.class, (mock, context) ->
                    when(mock.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()))) {
                var guardar = BoletaInternaController.class.getDeclaredMethod("guardarWord");
                guardar.setAccessible(true);
                guardar.invoke(controller);
                FxTestSupport.await(controller);
                assertTrue(chooser.constructed().isEmpty(), "Validar antes de abrir el selector de destino");
                verify(service, never()).emitirOConsultar(anyInt(), any());
                verifyNoInteractions(exporter);
                verify(alertas).advertencia(isNull(), anyString(), contains("RUC"));
                assertFalse(((Label) loader.getNamespace().get("mensajeImpresion")).getText().contains("guardado"));
            }
        });
    }

    @Test void notificacionNavegaEnLaShellVisible() throws Exception {
        enFx(() -> {
            var productos = mock(ProductoService.class);
            when(productos.listarProductos()).thenReturn(java.util.List.of(
                    Producto.builder().nombre("Champú").stock(0).minimo(2).build()));
            var notificaciones = mock(NotificacionesService.class);
            var stock = mock(com.gatrix.sistemaGatrix.model.repository.ProductoRepository.AvisoStock.class);
            when(stock.getIdProducto()).thenReturn(37);
            when(stock.getNombre()).thenReturn("Producto sintético");
            when(stock.getStock()).thenReturn(0);
            when(stock.getMinimo()).thenReturn(2);
            when(notificaciones.consultar()).thenReturn(new NotificacionesService.Resumen(java.util.List.of(stock),
                    java.util.List.of(), java.util.Set.of(AccesoService.Modulo.ALMACEN), java.time.LocalDate.now()));
            var controller = new NotificacionesController(notificaciones, mock(AlertManager.class));
            var loader = new FXMLLoader(getClass().getResource("/views/dialogos/notificaciones.fxml"));
            loader.setControllerFactory(tipo -> controller);
            javafx.scene.Parent root = loader.load(); FxTestSupport.await(loader.getController());
            Stage stage = new Stage();
            stage.setScene(new javafx.scene.Scene(root));
            controller.setDialogStage(stage);
            try (var navegador = mockStatic(Navigator.class)) {
                root.applyCss();
                Button abrir = (Button) root.lookup(".gx-alert-link");
                assertNotNull(abrir);
                abrir.fire(); FxTestSupport.awaitAll();
                navegador.verify(() -> Navigator.showModule("/views/modulos/almacen.fxml", 37));
            } finally { stage.close(); }
        });
    }

    @Test void vistasIntegradasCarganConSusControladoresReales() throws Exception {
        enFx(() -> {
            Stage stage = new Stage();
            Navigator.init(stage);
            try {
                for (String vista : new String[]{"global/shell", "global/login", "usuario/perfil", "dialogos/notificaciones",
                        "modulos/finanzas", "modulos/empleados", "modulos/almacen",
                        "formularios/producto-form", "formularios/pago-form",
                        "formularios/movimiento-inventario", "dialogos/historial-producto", "modulos/filtros-almacen"}) {
                    var loader = new FXMLLoader(getClass().getResource("/views/" + vista + ".fxml"));
                    loader.setControllerFactory(tipo -> {
                        try {
                            var constructor = tipo.getConstructors()[0];
                            Object[] args = java.util.Arrays.stream(constructor.getParameterTypes())
                                    .map(dependencia -> {
                                        if (dependencia == java.time.Clock.class) return (Object) java.time.Clock.systemDefaultZone();
                                        if (dependencia == com.gatrix.sistemaGatrix.util.concurrent.FxExecutor.class) return FxTestSupport.executor();
                                        if (dependencia == FormValidationSessionFactory.class) {
                                            var factory = mock(FormValidationSessionFactory.class);
                                            when(factory.create()).thenAnswer(inv -> new FormValidationSession());
                                            return (Object) factory;
                                        }
                                        return (Object) mock(dependencia);
                                    }).toArray();
                            return constructor.newInstance(args);
                        } catch (ReflectiveOperationException ex) { throw new RuntimeException(ex); }
                    });
                    assertNotNull(loader.load(), vista);
                    FxTestSupport.await(loader.getController());
                }
            } finally { stage.close(); }
        });
    }

    private static void enFx(Accion accion) throws Exception {
        var task = new FutureTask<Void>(() -> { accion.run(); return null; });
        Platform.runLater(task);
        try { task.get(20, TimeUnit.SECONDS); }
        catch (ExecutionException ex) {
            if (ex.getCause() instanceof AssertionError assertion) throw assertion;
            throw ex;
        }
    }
    interface Accion { void run() throws Exception; }
}
