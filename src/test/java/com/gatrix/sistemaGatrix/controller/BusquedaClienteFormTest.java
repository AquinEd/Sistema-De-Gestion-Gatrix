package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.formularios.AtencionFormController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.validation.*;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import java.time.Clock;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class BusquedaClienteFormTest {
    @BeforeAll static void iniciarFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }
    static <T> T fx(Callable<T> accion) throws Exception {
        var task = new FutureTask<>(accion); Platform.runLater(task); return task.get(20, TimeUnit.SECONDS);
    }
    @Test void fxmlOfreceBotonAccesible() throws Exception {
        try (var f = fx(Fixture::new)) { fx(() -> {
            assertNotNull(f.buscar); assertEquals("Buscar cliente", f.buscar.getText());
            f.stage.getScene().getRoot().applyCss(); f.stage.getScene().getRoot().layout();
            assertTrue(f.buscar.getWidth() > 0);
            assertEquals(3, f.stage.getScene().getStylesheets().size());
            if (Boolean.getBoolean("gatrix.busqueda.capture")) {
                var imagen = f.stage.getScene().snapshot(null);
                var png = new java.awt.image.BufferedImage((int) imagen.getWidth(), (int) imagen.getHeight(),
                        java.awt.image.BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < png.getHeight(); y++) for (int x = 0; x < png.getWidth(); x++)
                    png.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
                javax.imageio.ImageIO.write(png, "png", new java.io.File("target/busqueda-cliente-6a.png"));
            }
            return null;
        }); }
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "gatrix.testJar", matches = ".+")
    void formularioYCssCarganDesdeJarConSpring() throws Exception {
        String base = "jar:" + java.nio.file.Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath().toUri()
                + "!/BOOT-INF/classes/";
        try (var f = fx(() -> new Fixture(java.net.URI.create(base + "views/formularios/atencion-form.fxml").toURL()))) {
            fx(() -> {
                f.stage.getScene().getStylesheets().setAll(base + "css/general.css", base + "css/modules.css", base + "css/forms.css");
                f.stage.getScene().getRoot().applyCss(); f.stage.getScene().getRoot().layout();
                assertEquals("Buscar cliente", f.buscar.getText()); assertTrue(f.buscar.getWidth() > 0);
                return null;
            });
        }
    }

    static Cliente existente() {
        return Cliente.builder().idCliente(42).tipoDocumento(TipoDocumento.DNI).nroDocumento("12345678")
                .nombreRazon("Cliente existente").telefono("987654321").correo("cliente@ejemplo.com").build();
    }

    @Test void completaSoloClienteYConservaIdAlGuardar() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                f.documento("12345678"); f.campo("placa").setText("ABC-123");
                f.campo("vehiculo").setText("Toyota");
                when(f.servicio.buscarCliente(TipoDocumento.DNI, "12345678")).thenAnswer(i -> {
                    assertFalse(Platform.isFxApplicationThread()); return Optional.of(existente());
                }); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                assertEquals("Cliente existente", f.campo("cliente").getText());
                assertEquals("987654321", f.campo("telefono").getText());
                assertEquals("cliente@ejemplo.com", f.campo("correo").getText());
                assertEquals("ABC-123", f.campo("placa").getText());
                assertEquals("Toyota", f.campo("vehiculo").getText());
                assertFalse(f.campo("cliente").isEditable());
                ((ComboBox<Empleado>) f.ns.get("operario")).getSelectionModel().selectFirst();
                ((ListView<Servicio>) f.ns.get("servicios")).getSelectionModel().selectFirst();
                ((Button) f.ns.get("btnGuardar")).fire();
                verify(f.servicio).guardarOrden(isNull(), eq("Cliente existente"), eq(TipoDocumento.DNI),
                        eq("12345678"), eq("987654321"), eq("cliente@ejemplo.com"), eq("ABC-123"), eq("Toyota"),
                        anyString(), anyString(), anyString(), any(), any(), any(), anyList(), anyString(), any(), eq(42));
                verify(f.alertas, never()).confirmar(any(), anyString(), anyString()); return null;
            });
        }
    }

    @Test void confirmaAntesDeReemplazarYCancelarConservaManual() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                f.documento("12345678"); f.campo("cliente").setText("Nombre manual");
                when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente())); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                verify(f.alertas).confirmar(eq(f.stage), eq("Reemplazar datos del cliente"), anyString());
                assertEquals("Nombre manual", f.campo("cliente").getText());
                assertTrue(f.campo("telefono").getText().isEmpty());
                assertTrue(f.campo("cliente").isEditable());
                when(f.alertas.confirmar(any(), anyString(), anyString())).thenReturn(true); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> { assertEquals("Cliente existente", f.campo("cliente").getText()); return null; });
        }
    }

    @Test void datosIgualesNoPidenConfirmacionYCambioDeDocumentoInvalida() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                f.documento("12345678"); f.campo("cliente").setText(existente().getNombreRazon());
                when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente())); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                verify(f.alertas, never()).confirmar(any(), anyString(), anyString());
                // Incluso un cambio programático manual se conserva al invalidar la asociación.
                f.campo("correo").setText("manual@ejemplo.com");
                f.campo("documento").setText("87654321");
                assertEquals("", f.campo("cliente").getText());
                assertEquals("", f.campo("telefono").getText());
                assertEquals("manual@ejemplo.com", f.campo("correo").getText());
                assertTrue(f.campo("cliente").isEditable()); return null;
            });
        }
    }

    @Test void documentoVacioOInvalidoNoConsulta() throws Exception {
        try (var f = fx(Fixture::new)) { fx(() -> {
            for (String numero : List.of("", "123")) { f.documento(numero); f.buscar.fire(); }
            verifyNoInteractions(f.servicio);
            verify(f.alertas, times(2)).advertencia(eq(f.stage), eq("Revisa el documento"), anyString()); return null;
        }); }
    }

    @Test void inexistentePermiteContinuarYErrorTecnicoUsaOtraAlerta() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> { f.documento("12345678"); f.campo("cliente").setText("Manual"); return null; });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                verify(f.alertas).informacion(eq(f.stage), eq("Cliente no encontrado"), anyString());
                assertEquals("Manual", f.campo("cliente").getText());
                assertEquals("12345678", f.campo("documento").getText());
                when(f.servicio.buscarCliente(any(), anyString())).thenThrow(new IllegalStateException("SQL secreto"));
                clearInvocations(f.alertas); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                verify(f.alertas).error(eq(f.stage), eq("No se pudo buscar el cliente"), argThat(s -> !s.contains("SQL")));
                verify(f.alertas, never()).informacion(any(), anyString(), anyString()); return null;
            });
        }
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
    void respuestaTardiaNoRellenaOtroDocumentoNiDuplicaConsulta(boolean vuelveA) throws Exception {
        try (var f = fx(Fixture::new)) {
            var iniciada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
            when(f.servicio.buscarCliente(any(), anyString())).thenAnswer(i -> {
                iniciada.countDown(); assertTrue(liberar.await(10, TimeUnit.SECONDS)); return Optional.of(existente());
            });
            var fin = fx(() -> {
                f.documento("12345678"); var terminado = f.finBusqueda();
                f.buscar.fire(); f.buscar.fire(); return terminado;
            });
            assertTrue(iniciada.await(10, TimeUnit.SECONDS));
            fx(() -> {
                f.campo("documento").setText("87654321");
                if (vuelveA) f.campo("documento").setText("12345678");
                return null;
            });
            liberar.countDown(); fin.get(10, TimeUnit.SECONDS);
            fx(() -> {
                assertEquals(vuelveA ? "12345678" : "87654321", f.campo("documento").getText());
                assertEquals("", f.campo("cliente").getText());
                verify(f.servicio, times(1)).buscarCliente(any(), anyString()); return null;
            });
        }
    }

    @Test void cambioDeDocumentoGuardaPorFlujoAnteriorSinIdRecuperado() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> { f.documento("12345678");
                when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente())); return null; });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                f.campo("documento").setText("87654321");
                f.campo("cliente").setText("Nuevo cliente"); f.campo("telefono").setText("999999999");
                f.campo("placa").setText("ABC-123"); f.campo("vehiculo").setText("Toyota");
                ((ComboBox<Empleado>) f.ns.get("operario")).getSelectionModel().selectFirst();
                ((ListView<Servicio>) f.ns.get("servicios")).getSelectionModel().selectFirst();
                ((Button) f.ns.get("btnGuardar")).fire();
                verify(f.servicio).guardarOrden(isNull(), eq("Nuevo cliente"), eq(TipoDocumento.DNI), eq("87654321"),
                        eq("999999999"), anyString(), anyString(), anyString(), anyString(), anyString(), anyString(),
                        any(), any(), any(), anyList(), anyString(), any());
                verify(f.servicio, never()).guardarOrden(any(), anyString(), any(), anyString(), anyString(), anyString(),
                        anyString(), anyString(), anyString(), anyString(), anyString(), any(), any(), any(), anyList(),
                        anyString(), any(), anyInt()); return null;
            });
        }
    }

    @Test void conflictoDeUnicidadAlGuardarNoMuestraSqlNiDocumento() throws Exception {
        try (var f = fx(Fixture::new)) { fx(() -> {
            f.documento("12345678"); f.campo("cliente").setText("Cliente manual");
            f.campo("telefono").setText("999999999"); f.campo("placa").setText("ABC-123");
            f.campo("vehiculo").setText("Toyota");
            ((ComboBox<Empleado>) f.ns.get("operario")).getSelectionModel().selectFirst();
            ((ListView<Servicio>) f.ns.get("servicios")).getSelectionModel().selectFirst();
            when(f.servicio.guardarOrden(any(), anyString(), any(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), anyString(), anyString(), any(), any(), any(), anyList(), anyString(), any()))
                    .thenThrow(new org.springframework.dao.DataIntegrityViolationException("conflicto",
                            new RuntimeException("ERROR: uq_cliente_documento documento=12345678 SQL interno")));
            ((Button) f.ns.get("btnGuardar")).fire();
            verify(f.alertas).error(eq(f.stage), eq("No se pudo guardar la atención"),
                    argThat(s -> !s.contains("12345678") && !s.contains("SQL") && !s.contains("uq_cliente")));
            return null;
        }); }
    }

    static void ctrlB(Node destino, boolean presionada) {
        Event.fireEvent(destino, new KeyEvent(presionada ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
                "", "", KeyCode.B, false, true, false, false));
    }

    @Test void ctrlBLocalYReinstalacionNoDuplicaHandlers() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                f.documento("12345678");
                for (int i = 0; i < 4; i++) f.controller.setDialogStage(f.stage);
                f.campo("cliente").requestFocus(); return null;
            });
            fx(() -> { ctrlB(f.campo("cliente"), true); verifyNoInteractions(f.servicio);
                f.campo("documento").requestFocus(); return null; });
            f.consultar(() -> { assertTrue(f.campo("documento").isFocused()); ctrlB(f.campo("documento"), true); });
            fx(() -> {
                ctrlB(f.campo("documento"), true); // Repetición sin KEY_RELEASED.
                verify(f.servicio, times(1)).buscarCliente(any(), anyString());
                ctrlB(f.campo("documento"), false);
                f.stage.close(); ctrlB(f.campo("documento"), true);
                verify(f.servicio, times(1)).buscarCliente(any(), anyString()); return null;
            });
        }
    }

    @Test void normalizacionCeConservaAsociacionYCambioDeTipoLaInvalida() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> {
                ((ComboBox<TipoDocumento>) f.ns.get("tipoDocumento")).setValue(TipoDocumento.CE);
                f.campo("documento").setText("Ab-123");
                Cliente ce = existente(); ce.setTipoDocumento(TipoDocumento.CE); ce.setNroDocumento("Ab-123");
                when(f.servicio.buscarCliente(TipoDocumento.CE, "Ab-123")).thenReturn(Optional.of(ce)); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                f.campo("documento").setText(" Ab-123 ");
                assertFalse(f.campo("cliente").isEditable());
                assertEquals("Cliente existente", f.campo("cliente").getText());
                ((ComboBox<TipoDocumento>) f.ns.get("tipoDocumento")).setValue(TipoDocumento.RUC);
                assertEquals("", f.campo("cliente").getText());
                assertTrue(f.campo("cliente").isEditable()); return null;
            });
        }
    }

    @Test void falloTrasCambiarDocumentoNoConservaDatosAnteriores() throws Exception {
        try (var f = fx(Fixture::new)) {
            fx(() -> { f.documento("12345678");
                when(f.servicio.buscarCliente(any(), anyString())).thenReturn(Optional.of(existente())); return null; });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                f.campo("documento").setText("87654321");
                when(f.servicio.buscarCliente(any(), anyString())).thenThrow(new IllegalStateException("fallo")); return null;
            });
            f.consultar(() -> f.buscar.fire());
            fx(() -> {
                assertTrue(f.campo("cliente").isEditable());
                assertEquals("", f.campo("cliente").getText());
                verify(f.alertas).error(eq(f.stage), eq("No se pudo buscar el cliente"), anyString()); return null;
            });
        }
    }

    @Test void cerrarDuranteBusquedaCancelaYNoRellena() throws Exception {
        try (var f = fx(Fixture::new)) {
            var iniciada = new CountDownLatch(1); var interrumpida = new CountDownLatch(1);
            when(f.servicio.buscarCliente(any(), anyString())).thenAnswer(i -> {
                iniciada.countDown();
                try { new CountDownLatch(1).await(); }
                catch (InterruptedException e) { interrumpida.countDown(); }
                return Optional.of(existente());
            });
            fx(() -> { f.documento("12345678"); f.buscar.fire(); return null; });
            assertTrue(iniciada.await(10, TimeUnit.SECONDS));
            fx(() -> { f.stage.close(); return null; });
            assertTrue(interrumpida.await(10, TimeUnit.SECONDS));
            fx(() -> { assertEquals("", f.campo("cliente").getText());
                verifyNoInteractions(f.alertas); return null; });
        }
    }

    @Test void autorizacionAsincronaSeDelegaANavigator() throws Exception {
        try (var f = fx(Fixture::new)) {
            var previo = com.gatrix.sistemaGatrix.util.navigation.Navigator.getApplicationContext();
            var ui = mock(com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi.class);
            when(ui.manejar(any())).thenReturn(true);
            fx(() -> {
                f.context.registerBean(com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi.class, () -> ui);
                com.gatrix.sistemaGatrix.util.navigation.Navigator.setApplicationContext(f.context);
                f.documento("12345678");
                when(f.servicio.buscarCliente(any(), anyString()))
                        .thenThrow(new com.gatrix.sistemaGatrix.security.SesionInvalidaException("Sesión inválida"));
                return null;
            });
            try {
                f.consultar(() -> f.buscar.fire());
                fx(() -> { verify(ui).manejar(any()); verifyNoInteractions(f.alertas); return null; });
            } finally {
                fx(() -> { com.gatrix.sistemaGatrix.util.navigation.Navigator.setApplicationContext(previo); return null; });
            }
        }
    }
    static class Fixture implements AutoCloseable {
        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        final AtencionService servicio = mock(AtencionService.class);
        final AlertManager alertas = mock(AlertManager.class);
        final Stage stage = new Stage();
        final Map<String,Object> ns;
        final AtencionFormController controller;
        final Button buscar;
        Fixture() throws Exception {
            this(BusquedaClienteFormTest.class.getResource("/views/formularios/atencion-form.fxml"));
        }
        Fixture(java.net.URL recurso) throws Exception {
            var factory = mock(FormValidationSessionFactory.class);
            when(factory.create()).thenAnswer(i -> new FormValidationSession());
            context.registerBean(AccesoService.class, () -> mock(AccesoService.class));
            var catalogo = mock(ServicioService.class);
            var empleados = mock(EmpleadoService.class);
            when(catalogo.listarServiciosActivos()).thenReturn(List.of(Servicio.builder().idServicio(1)
                    .nombre("Lavado").activo(true).duracionEstimadaMinutos(30).precioBase(java.math.BigDecimal.TEN).build()));
            when(empleados.listarOperariosActivos()).thenReturn(List.of(Empleado.builder().idEmpleado(3)
                    .nombres("Operario").apellidos("Prueba").cargo(Cargo.OPERARIO).activo(true).build()));
            when(alertas.confirmarAdvertencias(any(), any())).thenReturn(true);
            context.registerBean(ServicioService.class, () -> catalogo);
            context.registerBean(EmpleadoService.class, () -> empleados);
            context.registerBean(AtencionService.class, () -> servicio);
            context.registerBean(AlertManager.class, () -> alertas);
            context.registerBean(FormValidationSessionFactory.class, () -> factory);
            context.registerBean(Clock.class, Clock::systemUTC);
            context.register(AtencionFormController.class); context.refresh();
            var loader = new FXMLLoader(recurso);
            loader.setControllerFactory(context::getBean);
            Parent root = loader.load(); ns = loader.getNamespace(); controller = loader.getController();
            stage.setScene(new Scene(root, 1000, 850));
            com.gatrix.sistemaGatrix.util.style.StyleManager.applyForms(stage.getScene());
            controller.setDialogStage(stage); controller.configure(null, null);
            stage.show(); buscar = (Button) ns.get("btnBuscarCliente");
        }
        TextField campo(String nombre) { return (TextField) ns.get(nombre); }
        CompletableFuture<Void> finBusqueda() {
            var fin = new CompletableFuture<Void>();
            javafx.beans.value.ChangeListener<Boolean> listener = new javafx.beans.value.ChangeListener<>() {
                @Override public void changed(javafx.beans.value.ObservableValue<? extends Boolean> obs, Boolean anterior, Boolean nuevo) {
                    if (!nuevo) { buscar.disableProperty().removeListener(this); fin.complete(null); }
                }
            };
            buscar.disableProperty().addListener(listener); return fin;
        }
        void consultar(Runnable accion) throws Exception {
            var fin = fx(() -> { var terminado = finBusqueda(); accion.run(); return terminado; });
            fin.get(10, TimeUnit.SECONDS);
        }
        @SuppressWarnings("unchecked") void documento(String numero) {
            ((ComboBox<TipoDocumento>) ns.get("tipoDocumento")).setValue(TipoDocumento.DNI);
            campo("documento").setText(numero);
        }
        @Override public void close() throws Exception { fx(() -> { stage.close(); context.close(); return null; }); }
    }
}
