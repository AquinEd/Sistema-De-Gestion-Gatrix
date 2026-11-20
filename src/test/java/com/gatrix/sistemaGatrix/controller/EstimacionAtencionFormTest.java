package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;

import com.gatrix.sistemaGatrix.controller.formularios.AtencionFormController;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.security.SesionInvalidaException;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.event.Event;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EstimacionAtencionFormTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-10-24T15:00:00Z"), ZoneId.of("America/Lima"));
    private static final LocalDateTime INGRESO = LocalDateTime.of(2026, 10, 24, 10, 10);

    @BeforeAll
    static void iniciarJavaFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> {
            Platform.setImplicitExit(false);
            listo.countDown();
        };
        try {
            Platform.startup(inicio);
        } catch (IllegalStateException yaIniciado) {
            Platform.runLater(inicio);
        }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test
    void dialogManagerReabrePrototypeSinAccionesTrasCerrar() throws Exception {
        enFx(f -> {
            var contextoAnterior = Navigator.getApplicationContext();
            var stageAnterior = Navigator.stage();
            var campo = DialogManager.class.getDeclaredField("applicationContext");
            campo.setAccessible(true);
            var dialogosAnterior = (org.springframework.context.ApplicationContext) campo.get(null);
            when(f.context.getBean(FormValidationSessionFactory.class).create())
                    .thenAnswer(invocacion -> new FormValidationSession());
            Navigator.init(f.stage);
            Navigator.setApplicationContext(f.context);
            DialogManager.setApplicationContext(f.context);
            try {
                f.stage.show();
                AtencionFormController anterior = null;
                for (int i = 1; i <= 3; i++) {
                    var controller = DialogManager.<AtencionFormController>show(
                            "/views/formularios/atencion-form.fxml",
                            c -> c.configure(f.orden(EstadoOrden.EN_PROCESO), null));
                    assertNotNull(controller);
                    assertNotSame(anterior, controller);
                    anterior = controller;
                    var dialogo = (Stage) Window.getWindows().stream()
                            .filter(w -> w instanceof Stage s && s.getOwner() == f.stage).findFirst().orElseThrow();
                    assertEquals(javafx.stage.Modality.WINDOW_MODAL, dialogo.getModality());
                    var scene = dialogo.getScene();
                    tecla(scene, KeyCode.ENTER);
                    assertFalse(dialogo.isShowing());
                    tecla(scene, KeyCode.ENTER);
                    verify(f.atencion, times(i)).guardarOrden(any(), anyString(), any(), anyString(),
                            anyString(), anyString(), anyString(), anyString(), anyString(), anyString(),
                            anyString(), any(), any(), any(), anyList(), anyString(), any());
                }
            } finally {
                for (var ventana : List.copyOf(Window.getWindows())) {
                    if (ventana instanceof Stage s && s.getOwner() == f.stage) s.close();
                }
                if (stageAnterior != null) Navigator.init(stageAnterior);
                else {
                    // La prueba también debe poder ejecutarse sola, sin un Navigator previo.
                    var stageNavigator = Navigator.class.getDeclaredField("stage");
                    stageNavigator.setAccessible(true);
                    stageNavigator.set(null, null);
                }
                Navigator.setApplicationContext(contextoAnterior);
                DialogManager.setApplicationContext(dialogosAnterior);
            }
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void enterDelegaDenegacionOSesionInvalidaSinGuardar(boolean invalidada) throws Exception {
        enFx(f -> {
            var anterior = Navigator.getApplicationContext();
            var ui = mock(AutorizacionUi.class);
            when(ui.manejar(any())).thenReturn(true);
            f.context.registerBean(AutorizacionUi.class, () -> ui);
            var rechazo = invalidada ? new SesionInvalidaException("Sesión de prueba")
                    : new AccesoDenegadoException("Permiso de prueba");
            doThrow(rechazo).when(f.acceso).verificarAccesoModulo(anyString());
            Navigator.setApplicationContext(f.context);
            try {
                f.controller.configure(f.orden(EstadoOrden.EN_PROCESO), null);
                f.stage.show();
                tecla(f.stage.getScene(), KeyCode.ENTER);
                verify(ui).manejar(rechazo);
                verifyNoInteractions(f.atencion);
            } finally { Navigator.setApplicationContext(anterior); }
        });
    }

    @Test
    void caracterizacionAtajoEnterGuardaUnaVezConValidacionesYPermiso() throws Exception {
        enFx(f -> {
            f.controller.configure(f.orden(EstadoOrden.EN_PROCESO), null);
            f.stage.show();
            ((TextArea) f.stage.getScene().lookup("#observaciones")).setText("Cambio guardado");
            tecla(f.stage.getScene(), KeyCode.ENTER);
            verify(f.acceso).verificarAccesoModulo("/views/modulos/atencion.fxml");
            verify(f.atencion).guardarOrden(any(), anyString(), any(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), anyString(), anyString(), any(), any(), any(),
                    anyList(), anyString(), any());
            assertFalse(f.stage.isShowing());
            verify(f.context.getBean(AlertManager.class), never()).confirmar(any(), eq("Descartar cambios"), anyString());
            tecla(f.stage.getScene(), KeyCode.ENTER);
            verifyNoMoreInteractions(f.atencion);
        });
    }

    @Test
    void caracterizacionAtajoNoOmiteValidacionNiEstadoCerrado() throws Exception {
        enFx(f -> {
            f.controller.configure(null, null);
            f.stage.show();
            tecla(f.stage.getScene(), KeyCode.ENTER);
            verifyNoInteractions(f.atencion, f.acceso);
            assertTrue(f.stage.isShowing());
            f.controller.configure(f.orden(EstadoOrden.ENTREGADA), null);
            tecla(f.stage.getScene(), KeyCode.ENTER);
            verifyNoInteractions(f.atencion, f.acceso);
        });
    }

    @Test
    void caracterizacionEscapeCierraSinGuardar() throws Exception {
        enFx(f -> {
            f.controller.configure(null, null);
            f.stage.show();
            tecla(f.stage.getScene(), KeyCode.ESCAPE);
            assertFalse(f.stage.isShowing());
            verifyNoInteractions(f.atencion);
        });
    }

    @Test void cancelarEscapeYCierreExternoPreservanLaMismaOrden() throws Exception {
        enFx(f -> {
            f.controller.configure(f.orden(EstadoOrden.EN_PROCESO), null);
            f.controller.setDialogStage(f.stage);
            f.stage.show();
            var alertas = f.context.getBean(AlertManager.class);
            var notas = (TextArea) f.stage.getScene().lookup("#observaciones");
            String inicial = notas.getText();
            notas.setText("Trabajo pendiente");
            tecla(f.stage.getScene(), KeyCode.ESCAPE);
            f.stage.getScene().getRoot().lookupAll(".button").stream().filter(Button.class::isInstance)
                    .map(Button.class::cast).filter(b -> "Cancelar".equals(b.getText())).findFirst().orElseThrow().fire();
            f.stage.fireEvent(new javafx.stage.WindowEvent(f.stage, javafx.stage.WindowEvent.WINDOW_CLOSE_REQUEST));
            assertTrue(f.stage.isShowing());
            assertEquals("Trabajo pendiente", notas.getText());
            notas.setText(inicial);
            tecla(f.stage.getScene(), KeyCode.ESCAPE);
            assertFalse(f.stage.isShowing());
            verify(alertas, times(3)).confirmar(eq(f.stage), eq("Descartar cambios"), anyString());
            verifyNoInteractions(f.atencion);
        });
    }

    @Test void falloAlGuardarPermiteSeguirEditandoODescartar() throws Exception {
        enFx(f -> {
            f.controller.configure(f.orden(EstadoOrden.EN_PROCESO), null);
            f.stage.show();
            var notas = (TextArea) f.stage.getScene().lookup("#observaciones");
            notas.setText("Conservar esta nota");
            doThrow(new IllegalStateException("Error de prueba")).when(f.atencion).guardarOrden(
                    any(), anyString(), any(), anyString(), anyString(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), any(), any(), any(), anyList(), anyString(), any());
            f.guardar.fire();
            assertTrue(f.stage.isShowing());
            assertEquals("Conservar esta nota", notas.getText());
            assertTrue(((Label) f.stage.getScene().lookup("#error")).getText().contains("Verifica"));
            assertTrue(f.guardar.isDisabled(), "Un fallo técnico sin resultado conocido exige verificar antes de reenviar");
            var alertas = f.context.getBean(AlertManager.class);
            verify(alertas, never()).confirmar(any(), eq("Descartar cambios"), anyString());
            when(alertas.confirmar(eq(f.stage), eq("Descartar cambios"), anyString())).thenReturn(true);
            tecla(f.stage.getScene(), KeyCode.ESCAPE);
            assertFalse(f.stage.isShowing());
        });
    }

    private static void tecla(Scene scene, KeyCode code) {
        Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    @Test
    void nuevaRecalculaServiciosEIngresoYBloqueaCamposAutomaticos() throws Exception {
        enFx(f -> {
            f.controller.configure(null, null);
            f.servicios.getSelectionModel().select(0);
            assertEquals(INGRESO.plusMinutes(30), f.estimada());
            f.servicios.getSelectionModel().select(1);
            assertEquals(INGRESO.plusMinutes(90), f.estimada());
            f.hora.setText("31/12/2026 23:45");
            assertEquals(LocalDateTime.of(2027, 1, 1, 1, 15), f.estimada());
            assertTrue(f.fecha.isDisabled());
            assertTrue(f.horaEntrega.isDisabled());
            assertFalse(f.manual.isSelected());
        });
    }

    @Test
    void ajusteManualNoSeSobrescribeYAutomaticoSeRecuperaExplicitamente() throws Exception {
        enFx(f -> {
            f.controller.configure(null, null);
            f.servicios.getSelectionModel().select(0);
            f.manual.setSelected(true);
            assertFalse(f.fecha.isDisabled());
            f.fecha.setValue(INGRESO.toLocalDate());
            f.horaEntrega.setText("13:00");
            f.servicios.getSelectionModel().select(1);
            f.hora.setText("24/10/2026 11:00");
            assertEquals(INGRESO.withHour(13).withMinute(0), f.estimada());
            f.manual.setSelected(false);
            assertEquals(INGRESO.withHour(12).withMinute(30), f.estimada());
        });
    }

    @Test
    void editarConservaEstimacionEIngresoExactosAlGuardar() throws Exception {
        enFx(f -> {
            OrdenAtencion orden = f.orden(EstadoOrden.EN_PROCESO);
            f.controller.configure(orden, null);
            f.servicios.getSelectionModel().select(1);
            assertTrue(f.manual.isSelected());
            f.guardar.fire();
            var ingreso = ArgumentCaptor.forClass(LocalDateTime.class);
            var estimada = ArgumentCaptor.forClass(LocalDateTime.class);
            verify(f.atencion).guardarOrden(eq(orden), anyString(), any(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), anyString(), anyString(), ingreso.capture(),
                    estimada.capture(), any(), anyList(), anyString(), eq(ModoEstimacion.CONSERVAR));
            assertEquals(orden.getFechaHoraIngreso(), ingreso.getValue());
            assertEquals(orden.getFechaHoraEntregaEstimada(), estimada.getValue());
        });
    }

    @Test
    void edicionOptaPorAutomaticoYGuardaSumaTrasCambiarServicios() throws Exception {
        enFx(f -> {
            OrdenAtencion orden = f.orden(EstadoOrden.EN_PROCESO);
            f.controller.configure(orden, null);
            f.manual.setSelected(false);
            f.servicios.getSelectionModel().select(1);
            assertEquals(orden.getFechaHoraIngreso().withSecond(0).withNano(0).plusMinutes(90), f.estimada());
            f.guardar.fire();
            verify(f.atencion).guardarOrden(eq(orden), anyString(), any(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), anyString(), anyString(), eq(orden.getFechaHoraIngreso()),
                    any(), any(), argThat(lista -> lista.size() == 2), anyString(), eq(ModoEstimacion.AUTOMATICA));
        });
    }

    @Test
    void editarConEstimacionNulaLaConservaSinRecalcular() throws Exception {
        enFx(f -> {
            OrdenAtencion orden = f.orden(EstadoOrden.REGISTRADA);
            orden.setFechaHoraEntregaEstimada(null);
            f.controller.configure(orden, null);
            assertNull(f.estimada());
            f.guardar.fire();
            verify(f.atencion).guardarOrden(eq(orden), anyString(), any(), anyString(), anyString(), anyString(),
                    anyString(), anyString(), anyString(), anyString(), anyString(), any(), isNull(), any(),
                    anyList(), anyString(), eq(ModoEstimacion.CONSERVAR));
        });
    }

    @Test
    void ordenCerradaTieneGuardadoYRecalculoBloqueados() throws Exception {
        enFx(f -> {
            f.controller.configure(f.orden(EstadoOrden.ENTREGADA), null);
            assertTrue(f.guardar.isDisabled());
            assertTrue(f.manual.isDisabled());
            assertTrue(f.servicios.isDisabled());
            assertTrue(f.hora.isDisabled());
            f.guardar.fire();
            verifyNoInteractions(f.atencion);
        });
    }

    @Test
    void ingresoInvalidoLimpiaPrevisualizacionYBloqueaGuardado() throws Exception {
        enFx(f -> {
            f.controller.configure(null, null);
            f.servicios.getSelectionModel().select(0);
            f.hora.setText("incorrecto");
            assertNull(f.estimada());
            f.guardar.fire();
            verifyNoInteractions(f.atencion);
        });
    }

    private static void enFx(Comprobacion comprobacion) throws Exception {
        var tarea = new FutureTask<Void>(() -> {
            try (var fixture = new Fixture()) {
                comprobacion.ejecutar(fixture);
            }
            return null;
        });
        Platform.runLater(tarea);
        try {
            tarea.get(20, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof AssertionError assertion) throw assertion;
            throw e;
        }
    }

    @FunctionalInterface
    interface Comprobacion { void ejecutar(Fixture fixture) throws Exception; }

    private static class Fixture implements AutoCloseable {
        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        final FormValidationSession session = new FormValidationSession();
        final AtencionService atencion = mock(AtencionService.class);
        final com.gatrix.sistemaGatrix.security.AccesoService acceso = mock(com.gatrix.sistemaGatrix.security.AccesoService.class);
        final AtencionFormController controller;
        final Stage stage = new Stage();
        final ListView<Servicio> servicios;
        final TextField hora;
        final TextField horaEntrega;
        final DatePicker fecha;
        final CheckBox manual;
        final Button guardar;
        final Empleado operario = Empleado.builder().idEmpleado(3).nombres("Operario").apellidos("Prueba").build();
        final Servicio lavado = Servicio.builder().idServicio(1).nombre("Lavado básico").activo(true)
                .precioBase(new BigDecimal("20.00")).duracionEstimadaMinutos(30).build();

        @SuppressWarnings("unchecked")
        Fixture() throws Exception {
            var catalogo = mock(ServicioService.class);
            var empleados = mock(EmpleadoService.class);
            var factory = mock(FormValidationSessionFactory.class);
            var alertas = mock(AlertManager.class);
            when(factory.create()).thenReturn(session);
            when(alertas.confirmarAdvertencias(any(), any())).thenReturn(true);
            when(empleados.listarOperariosActivos()).thenReturn(List.of(operario));
            var completo = Servicio.builder().idServicio(2).nombre("Lavado completo").activo(true)
                    .precioBase(new BigDecimal("35.00")).duracionEstimadaMinutos(60).build();
            when(catalogo.listarServiciosActivos()).thenReturn(List.of(lavado, completo));
            context.registerBean(com.gatrix.sistemaGatrix.security.AccesoService.class, () -> acceso);
            context.registerBean(ServicioService.class, () -> catalogo);
            context.registerBean(EmpleadoService.class, () -> empleados);
            context.registerBean(AtencionService.class, () -> atencion);
            context.registerBean(FormValidationSessionFactory.class, () -> factory);
            context.registerBean(AlertManager.class, () -> alertas);
            context.registerBean(Clock.class, () -> RELOJ);
            context.register(AtencionFormController.class);
            context.refresh();
            var loader = new FXMLLoader(getClass().getResource("/views/formularios/atencion-form.fxml"));
            loader.setControllerFactory(context::getBean);
            Parent root = loader.load();
            controller = loader.getController();
            stage.setScene(new Scene(root));
            controller.setDialogStage(stage);
            servicios = (ListView<Servicio>) loader.getNamespace().get("servicios");
            hora = (TextField) loader.getNamespace().get("hora");
            horaEntrega = (TextField) loader.getNamespace().get("horaEntrega");
            fecha = (DatePicker) loader.getNamespace().get("fechaEntrega");
            manual = (CheckBox) loader.getNamespace().get("ajusteManual");
            guardar = (Button) loader.getNamespace().get("btnGuardar");
        }

        OrdenAtencion orden(EstadoOrden estado) {
            return OrdenAtencion.builder().idOrden(10).estado(estado).operario(operario)
                    .cliente(Cliente.builder().nombreRazon("Cliente prueba").tipoDocumento(TipoDocumento.DNI)
                            .nroDocumento("12345678").telefono("999999999").build())
                    .vehiculo(Vehiculo.builder().placa("ABC-123").marca("Toyota").build())
                    .fechaHoraIngreso(INGRESO.minusDays(5).plusSeconds(37))
                    .fechaHoraEntregaEstimada(INGRESO.minusDays(5).plusHours(2).plusSeconds(43).plusNanos(123))
                    .detalles(List.of(DetalleOrden.builder().servicio(lavado).cantidad((short) 1).build()))
                    .build();
        }

        LocalDateTime estimada() {
            if (fecha.getValue() == null || horaEntrega.getText().isBlank()) return null;
            return LocalDateTime.of(fecha.getValue(), LocalTime.parse(horaEntrega.getText()));
        }

        @Override public void close() {
            session.close();
            stage.close();
            context.close();
        }
    }
}

