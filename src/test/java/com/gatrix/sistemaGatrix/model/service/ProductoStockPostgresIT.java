package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.repository.ProductoRepository;
import com.gatrix.sistemaGatrix.security.AccesoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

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
        "spring.sql.init.mode=never"
})
class ProductoStockPostgresIT {
    @Autowired ProductoService servicio;
    @Autowired ProductoRepository productos;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate transaccion;
    @MockitoBean AccesoService acceso;
    private Producto formulario;

    @BeforeEach
    void abrirFormularioConDiezUnidades() {
        var nombre = "Sintético " + UUID.randomUUID();
        var id = jdbc.queryForObject("""
                insert into producto(nombre,categoria,stock,minimo,costo) values (?, 'Prueba',10,1,1)
                returning id_producto
                """, Integer.class, nombre);
        formulario = productos.findById(id).orElseThrow();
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
                long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (!jdbc.queryForObject("select ? = any(pg_blocking_pids(?))",
                        Boolean.class, pidSalida, editor)) {
                    assertFalse(resultado.isDone(), "La edición terminó antes de liberar la fila");
                    assertTrue(System.nanoTime() < limite, "PostgreSQL no confirmó la espera por la fila");
                    java.util.concurrent.locks.LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
                }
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
        assertThrows(DataIntegrityViolationException.class, () -> servicio.registrarMovimiento(
                formulario, TipoMovimiento.AJUSTE, 7, "x".repeat(251)));
        assertEquals(10, productos.findById(formulario.getIdProducto()).orElseThrow().getStock());
        assertEquals(0, historial());
    }

    private int pid() {
        return jdbc.queryForObject("select pg_backend_pid()", Integer.class);
    }

    private int historial() {
        return jdbc.queryForObject("select count(*) from movimiento_inventario where id_producto=?",
                Integer.class, formulario.getIdProducto());
    }
}
