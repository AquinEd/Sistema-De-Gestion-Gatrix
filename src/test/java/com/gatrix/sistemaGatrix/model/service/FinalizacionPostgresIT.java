package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;


import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.locks.LockSupport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named = "GATRIX_ATENCION_IT", matches = "aislado")
@SpringBootTest(properties = {
        "spring.profiles.active=atencion-it",
        "spring.datasource.url=" + FinalizacionPostgresIT.URL,
        "spring.datasource.username=atencion_it",
        "spring.datasource.password=${GATRIX_ATENCION_IT_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.mode=never"
})
class FinalizacionPostgresIT {
    static final String URL = "jdbc:postgresql://127.0.0.1:55472/atencion_7a2_it";
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired AtencionService general;
    @Autowired MisAtencionesService propias;
    @Autowired OrdenAtencionRepository ordenes;

    @MockitoBean SesionManager sesion;
    final ThreadLocal<Usuario> actor = new ThreadLocal<>();
    Integer id;

    void identificar(int usuario) {
        actor.set(Usuario.builder().idUsuario(usuario).empleado(Empleado.builder().idEmpleado(usuario).build()).build());
    }

    @BeforeEach void preparar() {
        jdbc.execute((ConnectionCallback<Void>) c -> {
            assertEquals(URL, c.getMetaData().getURL());
            return null;
        });
        assertEquals("atencion_7a2_it", jdbc.queryForObject("select current_database()", String.class));
        assertEquals("atencion_it", jdbc.queryForObject("select current_user", String.class));
        when(sesion.getUsuarioActual()).thenAnswer(inv -> actor.get());
        identificar(2);
        id = guardar(null, 3, LocalDateTime.now().minusDays(2)).getIdOrden();
    }

    private OrdenAtencion guardar(OrdenAtencion anterior, int operario, LocalDateTime ingreso) {
        return general.guardarOrden(anterior, "Cliente sintético", TipoDocumento.DNI, "12345678",
                null, null, "TST-001", "Prueba", null, null, null, ingreso, null,
                Empleado.builder().idEmpleado(operario).build(),
                List.of(Servicio.builder().idServicio(1).build()), null,
                anterior == null ? ModoEstimacion.AUTOMATICA : ModoEstimacion.CONSERVAR, 1, 1);
    }
    @AfterEach void limpiar() {
        actor.remove();
        if (id != null) tx.executeWithoutResult(s -> {
            jdbc.update("delete from pago where id_orden=?", id);
            jdbc.update("delete from detalle_orden where id_orden=?", id);
            jdbc.update("delete from orden_atencion where id_orden=?", id);
        });
    }

    // A y C: la selección del recepcionista precede al commit del administrador.
    @Test void dosFinalizacionesSobreSeleccionAnterior() throws Exception {
        var seleccion = ordenes.findById(id).orElseThrow();
        identificar(1);
        var error = competir(() -> general.finalizarOrden(seleccion), () -> {
            identificar(2);
            general.finalizarOrden(seleccion);
        });
        assertInstanceOf(IllegalArgumentException.class, error);
        assertEquals("La orden ya fue finalizada.", error.getMessage());
        verificar(EstadoOrden.FINALIZADA, 3);
    }

    @Test void reasignacionConfirmadaDuranteLaEspera() throws Exception {
        identificar(3);
        var seleccion = propias.detalle(id);
        identificar(1);
        var anterior = ordenes.findById(id).orElseThrow();
        var error = competir(() -> guardar(anterior, 4, seleccion.ingreso()), () -> {
            identificar(3);
            propias.finalizar(seleccion, actor.get());
        });
        assertInstanceOf(AccesoDenegadoException.class, error);
        assertEquals("La atención ya no está disponible entre tus asignaciones.", error.getMessage());
        verificar(EstadoOrden.EN_PROCESO, 4);
    }

    @Test void falloDespuesDeFlushRevierteLaFinalizacion() {
        identificar(2);
        var seleccion = ordenes.findById(id).orElseThrow();
        var fallo = new IllegalStateException("Fallo de prueba después de escribir");
        assertSame(fallo, assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(s -> {
            general.finalizarOrden(seleccion);
            ordenes.flush();
            verificar(EstadoOrden.FINALIZADA, 3);
            throw fallo;
        })));
        verificar(EstadoOrden.EN_PROCESO, 3);
        general.finalizarOrden(seleccion);
        verificar(EstadoOrden.FINALIZADA, 3);
    }

    private Throwable competir(Runnable primera, Runnable segunda) throws Exception {
        var pidRival = new CompletableFuture<Integer>();
        var resultado = new CompletableFuture<Throwable>();
        try (var hilos = Executors.newSingleThreadExecutor()) {
            tx.executeWithoutResult(s -> {
                int titular = configurarTransaccion();
                primera.run();
                hilos.submit(() -> {
                    try {
                        tx.executeWithoutResult(t -> {
                            pidRival.complete(configurarTransaccion());
                            segunda.run();
                        });
                        resultado.complete(null);
                    } catch (Throwable e) {
                        resultado.complete(e);
                    } finally {
                        actor.remove();
                    }
                });
                int rival = pidRival.orTimeout(5, TimeUnit.SECONDS).join();
                assertNotEquals(titular, rival);
                long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (!jdbc.queryForObject("select ? = any(pg_blocking_pids(?))", Boolean.class, titular, rival)) {
                    assertTrue(System.nanoTime() < limite, "No se observó la espera entre los dos PID");
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
                }
            });
            return resultado.get(15, TimeUnit.SECONDS);
        }
    }

    private int configurarTransaccion() {
        jdbc.execute("set local statement_timeout = '12s'");
        assertEquals("read committed", jdbc.queryForObject("show transaction_isolation", String.class));
        return jdbc.queryForObject("select pg_backend_pid()", Integer.class);
    }

    private void verificar(EstadoOrden esperado, int operario) {
        var orden = jdbc.queryForMap("""
                select estado,id_operario,fecha_hora_finalizacion,fecha_hora_entrega_real,
                       (select count(*) from detalle_orden where id_orden=o.id_orden) detalles,
                       (select count(*) from pago where id_orden=o.id_orden) pagos
                  from orden_atencion o where id_orden=?
                """, id);
        assertEquals(esperado.name(), orden.get("estado"));
        assertEquals(operario, orden.get("id_operario"));
        assertEquals(esperado == EstadoOrden.FINALIZADA, orden.get("fecha_hora_finalizacion") != null);
        assertNull(orden.get("fecha_hora_entrega_real"));
        assertEquals(1L, orden.get("detalles"));
        assertEquals(0L, orden.get("pagos"));
    }
}
