package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.Periodo;
import javafx.scene.control.Button;
import javafx.collections.ListChangeListener;
import com.gatrix.sistemaGatrix.model.entity.Pago;
import javafx.scene.Scene;
import javafx.stage.Stage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Regresión 5G.1, FXML real con fábrica Spring y servicios simulados. */
class FinanzasAccionesFiltrosTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void metodoYEstadoSeAplicanAutomaticamenteSinRecargar() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            clearInvocations(v.service);
            v.periodo(Periodo.HOY);
            assertEquals(3, v.tabla().getItems().size());
            v.<String>combo("metodoFiltro").setValue("Yape");
            assertEquals(1, v.tabla().getItems().size(), "El método debe aplicarse sin Filtrar/Refrescar");
            v.<String>combo("estadoFiltro").setValue("Confirmado");
            assertTrue(v.tabla().getItems().isEmpty());
            verifyNoInteractions(v.service);
        }});
    }

    @Test void aplicarRangoSoloSeHabilitaConAmbasFechasValidasEnPersonalizado() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            Button aplicar = v.boton("btnFiltrar");
            assertTrue(aplicar.isDisabled(), "Fuera de personalizado no debe aplicar fechas");
            assertEquals("Aplicar rango", aplicar.getText());
            v.periodo(Periodo.PERSONALIZADO);
            assertTrue(aplicar.isDisabled());
            v.fecha("fechaInicio").setValue(HOY); assertTrue(aplicar.isDisabled());
            v.fecha("fechaFin").setValue(HOY.minusDays(1)); assertTrue(aplicar.isDisabled());
            assertTrue(v.label("mensajeFiltro").getText().contains("posterior"));
            v.fecha("fechaFin").setValue(HOY); assertFalse(aplicar.isDisabled());
        }});
    }

    @Test void salirDePersonalizadoDescartaFechasYRefrescoNoReutilizaRango() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.periodo(Periodo.PERSONALIZADO);
            v.fecha("fechaInicio").setValue(HOY); v.fecha("fechaFin").setValue(HOY);
            v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll();
            assertEquals(3, v.tabla().getItems().size());
            v.periodo(Periodo.MES_ANTERIOR);
            assertNull(v.fecha("fechaInicio").getValue(), "Descartar fechas visibles al salir de personalizado");
            assertNull(v.fecha("fechaFin").getValue());
            v.boton("btnRefrescar").fire(); FxTestSupport.awaitAll(); assertEquals(1, v.tabla().getItems().size());
            v.periodo(Periodo.PERSONALIZADO);
            assertNull(v.fecha("fechaInicio").getValue()); assertNull(v.fecha("fechaFin").getValue());
            assertEquals(1, v.tabla().getItems().size(), "Conservar período efectivo hasta aplicar un rango nuevo");
        }});
    }

    @Test void borradorNoAfectaCombosNiRefrescoHastaAplicarAmbosDiasInclusivos() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            v.periodo(Periodo.HOY);
            v.periodo(Periodo.PERSONALIZADO);
            var cambios = observar(v);
            clearInvocations(v.service);
            v.fecha("fechaInicio").setValue(HOY.withDayOfMonth(1));
            v.fecha("fechaFin").setValue(HOY);
            assertEquals(0, cambios.get()); assertEquals(3, v.tabla().getItems().size());
            assertTrue(v.label("mensajeFiltro").getText().contains("pendientes"));
            assertTrue(v.label("filtrosAplicados").getText().contains("Hoy"));
            v.<String>combo("estadoFiltro").setValue("Confirmado");
            assertEquals(1, v.tabla().getItems().size(), "Estado usa Hoy aplicado, no el borrador del mes");
            v.boton("btnRefrescar").fire(); FxTestSupport.awaitAll(); assertEquals(1, v.tabla().getItems().size());
            verify(v.service, times(1)).listarPagos(); verify(v.service, times(1)).listarMetodosPago();
            clearInvocations(v.service);
            v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll();
            assertEquals(3, v.tabla().getItems().size()); assertEquals("S/ 30.00", v.label("mCaja").getText());
            v.fecha("fechaInicio").setValue(HOY); v.fecha("fechaFin").setValue(HOY);
            v.<String>combo("estadoFiltro").setValue("Todos los estados");
            assertEquals(5, v.tabla().getItems().size(), "Fechas nuevas todavía no aplicadas");
            v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll(); assertEquals(3, v.tabla().getItems().size(), "00:00 y último nanosegundo incluidos");
            assertEquals("S/ 10.00", v.label("mCaja").getText(), "Pendiente y anulado no suman ingresos");
            assertTrue(v.label("mensajeFiltro").getText().contains("Rango aplicado"));
            v.fecha("fechaInicio").setValue(HOY.plusDays(1));
            v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll(); assertEquals(3, v.tabla().getItems().size());
            verifyNoInteractions(v.service);
        }});
    }

    @Test void todosLosPeriodosEliminanRangoAnteriorYDescartanBorradores() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            Periodo[] periodos = {Periodo.HOY, Periodo.SEMANA, Periodo.MES, Periodo.MES_ANTERIOR, Periodo.TODAS};
            int[] cantidades = {3, 4, 5, 1, 7};
            for (int i=0; i<periodos.length; i++) {
                v.periodo(Periodo.PERSONALIZADO);
                v.fecha("fechaInicio").setValue(HOY); v.fecha("fechaFin").setValue(HOY);
                v.boton("btnFiltrar").fire(); FxTestSupport.awaitAll();
                v.periodo(periodos[i]);
                assertNull(v.fecha("fechaInicio").getValue()); assertNull(v.fecha("fechaFin").getValue());
                assertTrue(v.fecha("fechaInicio").isDisabled()); assertTrue(v.boton("btnFiltrar").isDisabled());
                assertEquals(cantidades[i], v.tabla().getItems().size());
                clearInvocations(v.service);
                v.boton("btnRefrescar").fire(); FxTestSupport.awaitAll(); assertEquals(cantidades[i], v.tabla().getItems().size());
                verify(v.service, times(1)).listarPagos(); verify(v.service, times(1)).listarMetodosPago();
                verifyNoMoreInteractions(v.service);
                v.periodo(Periodo.PERSONALIZADO);
                assertNull(v.fecha("fechaInicio").getValue()); assertNull(v.fecha("fechaFin").getValue());
                v.fecha("fechaInicio").setValue(HOY.minusYears(10)); // No aplicar.
                v.periodo(Periodo.TODAS);
                assertNull(v.fecha("fechaInicio").getValue()); assertEquals(7, v.tabla().getItems().size());
            }
        }});
    }

    @Test void cadaAccionProduceUnaActualizacionSinListenersEncadenados() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var cambios = observar(v);
            clearInvocations(v.service);
            v.periodo(Periodo.HOY); assertEquals(1, cambios.getAndSet(0));
            v.<String>combo("metodoFiltro").setValue("Yape"); assertEquals(1, cambios.getAndSet(0));
            v.<String>combo("estadoFiltro").setValue("Confirmado"); assertEquals(1, cambios.getAndSet(0));
            assertTrue(v.tabla().getItems().isEmpty());
            verifyNoInteractions(v.service);
            // Una lista vacía reemplazada por otra vacía no emite un cambio observable.
            v.<String>combo("estadoFiltro").setValue("Todos los estados");
            assertEquals(1, cambios.getAndSet(0));
            for (int i=0; i<3; i++) {
                v.boton("btnRefrescar").fire(); FxTestSupport.awaitAll(); assertEquals(1, cambios.getAndSet(0));
                assertEquals("Yape", v.combo("metodoFiltro").getValue());
                assertEquals("Todos los estados", v.combo("estadoFiltro").getValue());
                assertEquals(Periodo.HOY, v.combo("periodo").getValue());
            }
            verify(v.service, times(3)).listarPagos(); verify(v.service, times(3)).listarMetodosPago();
            verifyNoMoreInteractions(v.service);
            clearInvocations(v.service);
            v.boton("btnLimpiar").fire(); FxTestSupport.awaitAll(); assertEquals(1, cambios.get());
            assertEquals(7, v.tabla().getItems().size());
            assertEquals("Todos los métodos", v.combo("metodoFiltro").getValue());
            assertEquals("Todos los estados", v.combo("estadoFiltro").getValue());
            assertEquals("Esta semana", v.combo("semanaFiltro").getValue());
            assertEquals(Periodo.TODAS, v.combo("periodo").getValue());
            assertEquals("", v.texto().getText()); verifyNoInteractions(v.service);
        }});
    }

    @Test void busquedaDebounceAplicaSoloElUltimoTextoYCombosCancelanElTimerAnterior() throws Exception {
        Vista v = fxValor(Vista::new);
        try {
            CountDownLatch resultado = new CountDownLatch(1);
            AtomicInteger cambios = fxValor(() -> {
                var contador = observar(v);
                v.tabla().getItems().addListener((ListChangeListener<Pago>) c -> resultado.countDown());
                clearInvocations(v.service);
                v.texto().setText("inexistente"); v.texto().setText("hist"); v.texto().setText("HIST-2020");
                assertEquals(7, v.tabla().getItems().size()); assertEquals(0, contador.get());
                return contador;
            });
            assertTrue(resultado.await(3, TimeUnit.SECONDS));
            fx(() -> {
                assertEquals(1, cambios.getAndSet(0)); assertEquals(1, v.tabla().getItems().size());
                v.boton("btnRefrescar").fire(); FxTestSupport.awaitAll();
                assertEquals("HIST-2020", v.texto().getText()); assertEquals(1, v.tabla().getItems().size());
                cambios.set(0); clearInvocations(v.service);
                v.texto().setText("Ana"); v.<String>combo("estadoFiltro").setValue("Confirmado");
                assertEquals(4, v.tabla().getItems().size()); assertEquals(1, cambios.getAndSet(0));
            });
            Thread.sleep(500);
            fx(() -> {
                assertEquals(0, cambios.get()); verifyNoInteractions(v.service);
                v.texto().setText("inexistente"); v.boton("btnLimpiar").fire(); FxTestSupport.awaitAll();
                assertEquals(7, v.tabla().getItems().size()); cambios.set(0);
            });
            Thread.sleep(500);
            fx(() -> { assertEquals(0, cambios.get()); assertEquals(7, v.tabla().getItems().size()); });
        } finally { fx(v::close); }
    }

    @Test void descartarVistaCancelaBusquedaPendiente() throws Exception {
        Vista v = fxValor(Vista::new);
        Stage stage = fxValor(Stage::new);
        try {
            AtomicInteger cambios = fxValor(() -> {
                stage.setScene(new Scene(v.root, 1080, 680)); stage.show();
                var contador = observar(v);
                v.texto().setText("inexistente"); stage.hide();
                return contador;
            });
            Thread.sleep(500);
            fx(() -> { assertEquals(0, cambios.get()); assertEquals(7, v.tabla().getItems().size()); });
        } finally { fx(() -> { stage.hide(); v.close(); }); }
    }

    @Test void registrarPagoRecargaUnaVezYConservaLosFiltrosEfectivos() throws Exception {
        fx(() -> { try (var v = new Vista()) {
            var existentes = new java.util.ArrayList<>(v.tabla().getItems());
            var metodo = v.service.listarMetodosPago().getFirst();
            var orden = com.gatrix.sistemaGatrix.model.entity.OrdenAtencion.builder().idOrden(8)
                    .cliente(com.gatrix.sistemaGatrix.model.entity.Cliente.builder().nombreRazon("Ana").build())
                    .vehiculo(com.gatrix.sistemaGatrix.model.entity.Vehiculo.builder().placa("ABC-123").build())
                    .estado(com.gatrix.sistemaGatrix.model.entity.EstadoOrden.FINALIZADA).total(java.math.BigDecimal.TEN).build();
            when(v.service.listarOrdenesPendientesPago()).thenReturn(java.util.List.of(orden));
            var acceso = mock(com.gatrix.sistemaGatrix.security.AccesoService.class);
            v.context.registerBean(com.gatrix.sistemaGatrix.controller.formularios.PagoFormController.class,
                    () -> new com.gatrix.sistemaGatrix.controller.formularios.PagoFormController(acceso, v.service,
                            mock(com.gatrix.sistemaGatrix.util.alert.AlertManager.class)));
            var loader = new javafx.fxml.FXMLLoader(getClass().getResource("/views/formularios/pago-form.fxml"));
            loader.setControllerFactory(v.context::getBean);
            javafx.scene.Parent root = loader.load(); FxTestSupport.await(loader.getController());
            Stage stage = new Stage();
            try {
                stage.setScene(new Scene(root)); root.applyCss(); root.layout();
                var controller = (com.gatrix.sistemaGatrix.controller.formularios.PagoFormController)loader.getController();
                controller.setDialogStage(stage);
                controller.configure(v.context.getBean(com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.class)::actualizar);
                ((javafx.scene.control.ComboBox)loader.getNamespace().get("orden")).setValue(orden);
                ((javafx.scene.control.ComboBox)loader.getNamespace().get("metodo")).setValue(metodo);
                ((javafx.scene.control.TextField)loader.getNamespace().get("nroOperacion")).setText(" OP-8 ");
                v.periodo(Periodo.HOY); v.<String>combo("estadoFiltro").setValue("Confirmado");
                v.<String>combo("metodoFiltro").setValue("Efectivo");
                assertEquals(1, v.tabla().getItems().size());
                existentes.add(Pago.builder().idPago(8).ordenAtencion(orden).metodoPago(metodo)
                        .monto(java.math.BigDecimal.TEN).fechaHora(HOY.atTime(12,0))
                        .estadoPago(com.gatrix.sistemaGatrix.model.entity.EstadoPago.CONFIRMADO).build());
                when(v.service.listarPagos()).thenReturn(existentes);
                clearInvocations(v.service);
                ((Button)root.lookup(".primary-btn")).fire(); FxTestSupport.awaitAll();
                verify(acceso).verificarAccesoModulo("/views/modulos/finanzas.fxml");
                verify(v.service).registrarPago(orden, metodo, "OP-8");
                verify(v.service, times(1)).listarPagos(); verify(v.service, times(1)).listarMetodosPago();
                verifyNoMoreInteractions(v.service);
                assertEquals(2, v.tabla().getItems().size()); assertEquals("S/ 20.00", v.label("mCaja").getText());
                assertEquals(Periodo.HOY, v.combo("periodo").getValue());
            } finally { stage.hide(); }
        }});
    }

    private static AtomicInteger observar(Vista v) {
        var cambios = new AtomicInteger();
        v.tabla().getItems().addListener((ListChangeListener<Pago>) c -> cambios.incrementAndGet());
        return cambios;
    }
}
