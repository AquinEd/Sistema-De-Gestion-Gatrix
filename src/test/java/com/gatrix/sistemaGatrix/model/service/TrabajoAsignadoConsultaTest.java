package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.TrabajosAsignadosRepository;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Compila el HQL con los mapeos reales. El inspector interrumpe la consulta sobre una conexión simulada. */
class TrabajoAsignadoConsultaTest {
    static final class ConsultaCompilada extends RuntimeException {
        final String sql;
        ConsultaCompilada(String sql) { this.sql = sql; }
    }

    @Test void dialectoPostgresCompilaListaYDetalleConAlcancePersistente() {
        var registro = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", false)
                .applySetting("hibernate.hbm2ddl.auto", "none")
                .applySetting("hibernate.session_factory.statement_inspector",
                        (StatementInspector)sql -> { throw new ConsultaCompilada(sql); })
                .build();
        try {
            var metadata = new MetadataSources(registro);
            for (var tipo : List.of(OrdenAtencion.class, Cliente.class, Vehiculo.class, DetalleOrden.class,
                    Servicio.class, Empleado.class)) metadata.addAnnotatedClass(tipo);
            try (var factory = metadata.buildMetadata().buildSessionFactory(); var em = factory.withOptions()
                    .connection(org.mockito.Mockito.mock(java.sql.Connection.class)).openSession()) {
                var repo = new TrabajosAsignadosRepository(em);
                var filtro = new Filtro(Periodo.HOY, "lavado", EstadoOrden.EN_PROCESO, null);
                var orden = new TrabajosAsignadosRepository.Orden(TrabajosAsignadosRepository.Columna.PLACA, true);
                String lista = assertThrows(ConsultaCompilada.class, () ->
                        repo.pagina(23, filtro, LocalDate.of(2026,11,15), 2, List.of(orden))).sql;
                assertTrue(lista.contains("id_operario=?"), lista);
                assertTrue(lista.contains("string_agg("), lista);
                assertTrue(lista.contains("offset ?"), lista);
                assertTrue(lista.contains("exists(") || lista.contains("exists ("), lista);
                String detalle = assertThrows(ConsultaCompilada.class, () -> repo.detalle(23, 74)).sql;
                assertTrue(detalle.contains("id_operario=?") && detalle.contains("id_orden=?"), detalle);
                for (String sql : List.of(lista, detalle))
                    for (String privado : List.of("cliente ", "telefono", "documento", "subtotal", "precio", "observaciones"))
                        assertFalse(sql.contains(privado), sql);
            }
        } finally { StandardServiceRegistryBuilder.destroy(registro); }
    }
}
