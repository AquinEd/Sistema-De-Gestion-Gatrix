package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.repository.ProductoRepository;
import com.gatrix.sistemaGatrix.security.AccesoService;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "GATRIX_STOCK_IT", matches = "aislado")
@SpringBootTest(properties = {
        "spring.profiles.active=stock-it",
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:55471/stock_1b_it",
        "spring.datasource.username=inventario_it",
        "spring.datasource.password=${GATRIX_STOCK_IT_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.sql.init.mode=never",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=" +
                "com.gatrix.sistemaGatrix.model.service.ProductoStockPostgresIT$FalloHistorial"
})
public class ProductoStockPostgresIT {
    /** Falla el INSERT real, conservando los parámetros JDBC y la validación de entrada. */
    public static class FalloHistorial implements StatementInspector {
        static final ThreadLocal<Boolean> activo = ThreadLocal.withInitial(() -> false);
        @Override public String inspect(String sql) {
            if (activo.get() && sql.startsWith("insert into movimiento_inventario ")) {
                return sql.replaceFirst("\\?", "(cast(? as integer) / 0)");
            }
            return sql;
        }
    }
    @Autowired ProductoService servicio;
    @Autowired ProductoRepository productos;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transaccion;
    @MockitoBean AccesoService acceso;
    private Integer idFixture;
    private Producto formulario;

    @BeforeEach
    void abrirFormularioConDiezUnidades() {
        jdbc.execute((ConnectionCallback<Void>) conexion -> {
            assertTrue("jdbc:postgresql://127.0.0.1:55471/stock_1b_it".equals(conexion.getMetaData().getURL()),
                    "URL ajena al entorno stock-it");
            return null;
        });
        assertEquals("stock_1b_it", jdbc.queryForObject("select current_database()", String.class));
        assertEquals("inventario_it", jdbc.queryForObject("select current_user", String.class));
        var nombre = "Sintético " + UUID.randomUUID();
        idFixture = jdbc.queryForObject("""
                insert into producto(nombre,categoria,stock,minimo,costo) values (?, 'Prueba',10,1,1)
                returning id_producto
                """, Integer.class, nombre);
        formulario = productos.findById(idFixture).orElseThrow();
    }

    @AfterEach
    void eliminarFixture() {
        if (idFixture != null) {
            transaccion.executeWithoutResult(tx -> {
                jdbc.update("delete from movimiento_inventario where id_producto=?", idFixture);
                jdbc.update("delete from producto where id_producto=?", idFixture);
            });
        }
    }

    @Test
    void dosSalidasDeSieteCompitenPorDiezUnidades() throws Exception {
        var pidA = new CompletableFuture<Integer>();
        var pidB = new CompletableFuture<Integer>();
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var a = ejecutor.submit(() -> retirarSiete("A", pidA, pidB));
            var b = ejecutor.submit(() -> retirarSiete("B", pidB, pidA));
            var resultados = List.of(a.get(25, TimeUnit.SECONDS), b.get(25, TimeUnit.SECONDS));
            assertEquals(1, resultados.stream().filter(Boolean::booleanValue).count());
            assertEquals(3, jdbc.queryForObject("select stock from producto where id_producto=?", Integer.class, idFixture));
            assertEquals(1, historial());
            assertEquals(resultados.getFirst() ? "A" : "B", jdbc.queryForObject("""
                    select motivo from movimiento_inventario where id_producto=? and tipo='SALIDA' and cantidad=7
                    """, String.class, idFixture));
        }
    }

    private boolean retirarSiete(String motivo, CompletableFuture<Integer> propio, CompletableFuture<Integer> otro) {
        try {
            transaccion.executeWithoutResult(tx -> {
                jdbc.execute("set local statement_timeout = '15s'");
                assertEquals("read committed", jdbc.queryForObject("show transaction_isolation", String.class),
                        "Revisar el aislamiento del entorno stock-it");
                int titular = pid();
                propio.complete(titular);
                int rival = otro.orTimeout(5, TimeUnit.SECONDS).join();
                assertNotEquals(titular, rival);
                servicio.registrarMovimiento(formulario, TipoMovimiento.SALIDA, 7, motivo);
                esperarBloqueo(titular, rival);
            });
            return true;
        } catch (IllegalArgumentException e) {
            assertEquals("La salida supera el stock disponible.", e.getMessage());
            return false;
        }
    }

    @Test
    void editarDuranteSalidaEsperaElBloqueoYConservaStockEHistorial() throws Exception {
        var pidEdicion = new CompletableFuture<Integer>();
        var resultado = new CompletableFuture<Void>();
        formulario.setNombre("Editado " + UUID.randomUUID());
        try (var ejecutor = Executors.newSingleThreadExecutor()) {
            transaccion.executeWithoutResult(tx -> {
                servicio.registrarMovimiento(formulario, TipoMovimiento.SALIDA, 4, "Uso");
                int pidSalida = pid();
                ejecutor.submit(() -> {
                    try {
                        transaccion.executeWithoutResult(edicion -> {
                            jdbc.execute("set local lock_timeout = '10s'");
                            pidEdicion.complete(pid());
                            servicio.guardarProducto(formulario);
                        });
                        resultado.complete(null);
                    } catch (Throwable e) {
                        resultado.completeExceptionally(e);
                    }
                });
                int editor = pidEdicion.orTimeout(5, TimeUnit.SECONDS).join();
                esperarBloqueo(pidSalida, editor);
            });
            resultado.get(10, TimeUnit.SECONDS);
        }
        var vigente = productos.findById(formulario.getIdProducto()).orElseThrow();
        assertEquals(6, vigente.getStock());
        assertEquals(formulario.getNombre(), vigente.getNombre());
        assertEquals(1, historial());
        assertEquals(4, jdbc.queryForObject("""
                select cantidad from movimiento_inventario where id_producto=? and tipo='SALIDA'
                """, Integer.class, formulario.getIdProducto()));
    }

    @Test
    void falloAlInsertarHistorialRevierteElStock() {
        FalloHistorial.activo.set(true);
        try {
            var error = assertThrows(DataIntegrityViolationException.class, () -> servicio.registrarMovimiento(
                    formulario, TipoMovimiento.AJUSTE, 7, "Fallo SQL sintético"));
            Throwable cause = error;
            while (cause != null && !(cause instanceof java.sql.SQLException)) cause = cause.getCause();
            assertEquals("22012", assertInstanceOf(java.sql.SQLException.class, cause).getSQLState());
        } finally { FalloHistorial.activo.remove(); }
        assertEquals(10, productos.findById(formulario.getIdProducto()).orElseThrow().getStock());
        assertEquals(0, historial());

        servicio.registrarMovimiento(formulario, TipoMovimiento.SALIDA, 2, "Después del rollback");
        assertEquals(8, productos.findById(idFixture).orElseThrow().getStock());
        assertEquals(1, historial());
        assertEquals(2, jdbc.queryForObject("""
                select cantidad from movimiento_inventario where id_producto=? and tipo='SALIDA'
                """, Integer.class, idFixture));
    }

    private void esperarBloqueo(int titular, int rival) {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!jdbc.queryForObject("select ? = any(pg_blocking_pids(?))", Boolean.class, titular, rival)) {
            assertTrue(System.nanoTime() < limite, "PostgreSQL no confirmó la espera por la fila");
            java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
        }
    }

    private int pid() {
        return jdbc.queryForObject("select pg_backend_pid()", Integer.class);
    }

    private int historial() {
        return jdbc.queryForObject("select count(*) from movimiento_inventario where id_producto=?",
                Integer.class, formulario.getIdProducto());
    }
}
