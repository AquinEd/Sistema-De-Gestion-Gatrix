package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Validación semántica HQL con metadatos reales, sin proveedor de conexiones ni ejecución SQL. */
class ConsultasCompartidasHqlTest {
    @Test void consultasMinimasCompilanConLosMapeosRealesSinBaseDeDatos() {
        var registro = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .applySetting("jakarta.persistence.validation.mode", "none")
                .applySetting("hibernate.connection.provider_class",
                        "org.hibernate.engine.jdbc.connections.internal.UserSuppliedConnectionProviderImpl")
                .build();
        try {
            var fuentes = new MetadataSources(registro);
            for (var entidad : new Class<?>[]{Cliente.class, Vehiculo.class, OrdenAtencion.class,
                    DetalleOrden.class, Servicio.class, Empleado.class, Usuario.class, Producto.class,
                    MovimientoInventario.class, Pago.class, MetodoPago.class, Comprobante.class}) {
                fuentes.addAnnotatedClass(entidad);
            }
            var nombres = Set.of("contarBajoStock", "findAvisosBajoStock", "contarIngresosEnPeriodo",
                    "contarEstadoEnPeriodo", "findAvisosProgramados", "sumarEnPeriodo");
            int compiladas = 0;
            try (var factory = fuentes.buildMetadata().buildSessionFactory(); var session = factory.openSession()) {
                for (var repositorio : new Class<?>[]{ProductoRepository.class, OrdenAtencionRepository.class, PagoRepository.class}) {
                    for (var metodo : repositorio.getDeclaredMethods()) {
                        if (nombres.contains(metodo.getName())) {
                            String hql = metodo.getAnnotation(Query.class).value();
                            assertDoesNotThrow(() -> session.createSelectionQuery(hql), metodo.getName());
                            compiladas++;
                        }
                    }
                }
            }
            assertEquals(6, compiladas);
        } finally {
            StandardServiceRegistryBuilder.destroy(registro);
        }
    }
}
