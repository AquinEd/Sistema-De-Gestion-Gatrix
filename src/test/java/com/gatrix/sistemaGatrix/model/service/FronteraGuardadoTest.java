package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.*;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.*;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Proxy Spring real y gestor sintético: prueba el orden de commit/retorno, sin BD. */
class FronteraGuardadoTest {
    @Configuration @EnableTransactionManagement(proxyTargetClass = true)
    static class Config { }

    @Test void retornoDelBeanOcurreDespuesDelCommit() {
        try (var f = new Fixture()) {
            assertTrue(AopUtils.isAopProxy(f.servicio));
            var resultado = f.servicio.guardarProducto(f.producto);
            assertSame(f.producto, resultado);
            assertTrue(f.tx.commit.get());
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        }
    }

    @Test void excepcionDeCommitNoSeConvierteEnRetornoExitoso() {
        try (var f = new Fixture()) {
            f.tx.fallar = true;
            assertThrows(TransactionSystemException.class, () -> f.servicio.guardarProducto(f.producto));
            verify(f.productos).saveAndFlush(f.producto);
            assertTrue(f.tx.commit.get(), "Se alcanzó el commit; save no equivale a durabilidad");
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        }
    }

    @Test void todasLasEntradasDeEscrituraTienenAtributoTransaccionalRequired() {
        var source = new AnnotationTransactionAttributeSource();
        for (Class<?> tipo : new Class<?>[]{ProductoService.class, AtencionService.class,
                EmpleadoGestionService.class, PagoService.class}) {
            for (var metodo : tipo.getMethods()) {
                if (!java.util.Set.of("guardarProducto", "registrarMovimiento", "guardarOrden",
                        "guardarEmpleado", "registrarPago").contains(metodo.getName())) continue;
                var atributo = source.getTransactionAttribute(metodo, tipo);
                assertNotNull(atributo, metodo.toString());
                assertEquals(TransactionDefinition.PROPAGATION_REQUIRED, atributo.getPropagationBehavior());
            }
        }
    }

    static class Fixture implements AutoCloseable {
        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        final Gestor tx = new Gestor();
        final ProductoRepository productos = mock(ProductoRepository.class);
        final Producto producto = Producto.builder().nombre("Producto").categoria("Catálogo")
                .stock(0).minimo(0).costo(BigDecimal.ONE).build();
        final ProductoService servicio;
        Fixture() {
            when(productos.saveAndFlush(any())).thenAnswer(i -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                return i.getArgument(0);
            });
            context.register(Config.class);
            context.registerBean(PlatformTransactionManager.class, () -> tx);
            context.registerBean(ProductoRepository.class, () -> productos);
            context.registerBean(MovimientoInventarioRepository.class, () -> mock(MovimientoInventarioRepository.class));
            context.registerBean(AccesoService.class, () -> mock(AccesoService.class));
            context.register(ProductoService.class);
            context.refresh();
            servicio = context.getBean(ProductoService.class);
        }
        public void close() { context.close(); }
    }

    static class Gestor extends AbstractPlatformTransactionManager {
        final AtomicBoolean commit = new AtomicBoolean();
        boolean fallar;
        protected Object doGetTransaction() { return new Object(); }
        protected void doBegin(Object transaction, TransactionDefinition definition) { }
        protected void doCommit(DefaultTransactionStatus status) {
            commit.set(true);
            if (fallar) throw new TransactionSystemException("Resultado sintético incierto");
        }
        protected void doRollback(DefaultTransactionStatus status) { }
    }
}
