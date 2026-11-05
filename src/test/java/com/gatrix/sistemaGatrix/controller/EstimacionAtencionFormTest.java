package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;

import com.gatrix.sistemaGatrix.controller.formularios.AtencionFormController;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
        final FormValidationSession session = new FormValidationSession();
        final AtencionService atencion = mock(AtencionService.class);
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
            controller = new AtencionFormController(mock(com.gatrix.sistemaGatrix.security.AccesoService.class), catalogo, empleados, atencion, factory, alertas, RELOJ);
            var loader = new FXMLLoader(getClass().getResource("/views/formularios/atencion-form.fxml"));
            loader.setControllerFactory(tipo -> controller);
            Parent root = loader.load();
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
        }
    }
}

