package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.*;
import com.gatrix.sistemaGatrix.controller.formularios.ProductoFormController;
import com.gatrix.sistemaGatrix.controller.dialogos.BoletaInternaController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Servicios simulados con una espera controlada; nunca abre un datasource. */
class FxThreadAuditTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    @ParameterizedTest
    @ValueSource(strings = {"almacen", "finanzas", "empleados", "dashboard", "producto", "comprobante"})
    void consultaLentaPermiteProcesarEventos(String operacion) throws Exception {
        var entrada = new CountDownLatch(1);
        var liberar = new CountDownLatch(1);
        var latido = new CountDownLatch(1);
        var cargado = new CompletableFuture<Object>();
        var hiloFx = new AtomicBoolean();
        var duracion = new AtomicLong();
        var llamadas = new AtomicInteger();
        var estadoCarga = new CompletableFuture<Boolean>();
        org.mockito.stubbing.Answer<Object> lento = inv -> {
            llamadas.incrementAndGet();
            hiloFx.set(Platform.isFxApplicationThread());
            long inicio = System.nanoTime();
            entrada.countDown();
            try { assertTrue(liberar.await(5, TimeUnit.SECONDS)); }
            finally { duracion.set(System.nanoTime() - inicio); }
            return switch (operacion) {
                case "dashboard" -> 0L;
                case "comprobante" -> datos();
                default -> List.of();
            };
        };
        var productos = mock(ProductoService.class);
        var pagos = mock(PagoService.class);
        var empleados = mock(EmpleadoGestionService.class);
        var atenciones = mock(AtencionService.class);
        var comprobantes = mock(ComprobanteService.class);
        var alertas = mock(AlertManager.class);
        Object controller;
        String recurso;
        switch (operacion) {
            case "almacen" -> {
                when(productos.listarProductos()).thenAnswer(lento);
                controller = new AlmacenController(productos, mock(JdbcTemplate.class), FxTestSupport.executor(), mock(com.gatrix.sistemaGatrix.util.alert.AlertManager.class));
                recurso = "modulos/almacen";
            }
            case "finanzas" -> {
                when(pagos.listarPagos()).thenAnswer(lento);
                controller = new FinanzasController(pagos, alertas, Clock.systemDefaultZone(), FxTestSupport.executor());
                recurso = "modulos/finanzas";
            }
            case "empleados" -> {
                when(empleados.listarEmpleados()).thenAnswer(lento);
                controller = new EmpleadosController(empleados, alertas, FxTestSupport.executor());
                recurso = "modulos/empleados";
            }
            case "dashboard" -> {
                when(atenciones.contarServiciosHoy()).thenAnswer(lento);
                controller = new DashboardController(atenciones, productos, pagos, alertas, mock(ActividadRecienteService.class), FxTestSupport.executor());
                recurso = "modulos/dashboard";
            }
            case "producto" -> {
                when(productos.listarCategoriasParaFormulario()).thenAnswer(lento);
                var validation = new com.gatrix.sistemaGatrix.util.validation.FormValidationSession();
                var factory = mock(FormValidationSessionFactory.class);
                when(factory.create()).thenReturn(validation);
                controller = new ProductoFormController(productos, factory, FxTestSupport.executor());
                recurso = "formularios/producto-form";
            }
            case "comprobante" -> {
                when(comprobantes.vistaPrevia(anyInt(), any())).thenAnswer(lento);
                controller = new BoletaInternaController(mock(AccesoService.class), comprobantes,
                        mock(ComprobanteExportacionService.class), alertas, FxTestSupport.executor());
                recurso = "dialogos/boleta-interna";
            }
            default -> throw new AssertionError();
        }
        Platform.runLater(() -> {
            try {
                var loader = new FXMLLoader(getClass().getResource("/views/" + recurso + ".fxml"));
                loader.setControllerFactory(tipo -> tipo.isInstance(controller) ? controller : nuevo(tipo));
                loader.load();
                if (controller instanceof BoletaInternaController c) c.configure(Pago.builder().idPago(5).build());
                cargado.complete(controller);
            } catch (Throwable e) { cargado.completeExceptionally(e); }
        });
        boolean responde;
        try {
            assertTrue(entrada.await(15, TimeUnit.SECONDS), "Debe entrar en el servicio lento: " + operacion);
            long hasta = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(350);
            Platform.runLater(() -> {
                try {
                    String campo = switch (operacion) {
                        case "almacen" -> "mProductos"; case "finanzas" -> "lblResultado";
                        case "empleados" -> "lblResultados"; case "dashboard" -> "estadoActividad";
                        case "producto" -> "categoria"; default -> "mensajeImpresion";
                    };
                    var field = controller.getClass().getDeclaredField(campo); field.setAccessible(true);
                    Object control = field.get(controller);
                    String estado = control instanceof javafx.scene.control.Label l ? l.getText()
                            : ((javafx.scene.control.ComboBox<?>) control).getPromptText();
                    estadoCarga.complete(estado != null && estado.contains("…"));
                } catch (Throwable e) { estadoCarga.completeExceptionally(e); }
                finally { latido.countDown(); }
            });
            responde = latido.await(350, TimeUnit.MILLISECONDS);
            while (System.nanoTime() < hasta) java.util.concurrent.locks.LockSupport.parkNanos(hasta - System.nanoTime());
        } finally { liberar.countDown(); }
        cargado.get(15, TimeUnit.SECONDS);
        FinanzasFiltrosTest.fx(() -> FxTestSupport.await(controller));
        assertTrue(latido.await(5, TimeUnit.SECONDS));
        // Esperar al retorno del doble también en la implementación asíncrona.
        long fin = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (duracion.get() == 0 && System.nanoTime() < fin) Thread.onSpinWait();
        System.out.printf("FX-AUDIT operacion=%s servicioEnFx=%s esperaMs=%.1f latidoDuranteEspera=%s llamadas=%d%n",
                operacion, hiloFx.get(), duracion.get() / 1_000_000.0, responde, llamadas.get());
        assertTrue(responde, "El hilo FX no procesó el latido durante el servicio pendiente: " + operacion);
        assertTrue(estadoCarga.get(5, TimeUnit.SECONDS), "Debe mostrar el estado de carga mientras el servicio sigue pendiente");
        assertFalse(hiloFx.get(), "La consulta comenzó en FX: " + operacion);
        assertEquals(1, llamadas.get());
    }

    private static Object nuevo(Class<?> tipo) {
        try { return tipo.getConstructor().newInstance(); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static Object datos() throws Exception {
        var m = ComprobanteFlujoUiTest.class.getDeclaredMethod("datos");
        m.setAccessible(true);
        return m.invoke(null);
    }
}
