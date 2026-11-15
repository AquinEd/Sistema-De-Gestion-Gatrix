package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;
import java.time.LocalDate;
import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;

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
                    "contarEstadoEnPeriodo", "findAvisosProgramados", "sumarEnPeriodo",
                    "findActividad", "findActividadFinalizada", "findActividadEntregada");
            int compiladas = 0;
            try (var factory = fuentes.buildMetadata().buildSessionFactory(); var session = factory.openSession()) {
                for (var periodo : Periodo.values()) {
                    var fecha = LocalDate.of(2027,1,1);
                    for (boolean completo : new boolean[]{false,true}) {
                        var filtro = new Filtro(periodo, completo ? "Ana%_!" : "", completo ? EstadoOrden.PAGADA : null,
                                completo ? 7 : null, fecha, fecha, java.util.List.of(), completo ? 37 : null);
                        var consulta = OrdenAtencionConsultaImpl.consulta(filtro, filtro.intervalo(fecha,false));
                        var agregados = session.createSelectionQuery(OrdenAtencionConsultaImpl.AGREGADOS + consulta.desde());
                        var ids = session.createSelectionQuery("select o.idOrden" + consulta.desde()
                                + " order by o.fechaHoraIngreso desc, o.idOrden desc");
                        consulta.parametros().forEach((nombre,valor) -> {
                            agregados.setParameter(nombre,valor);
                            ids.setParameter(nombre,valor);
                        });
                        for (var campo : CampoOrden.values()) for (boolean asc : new boolean[]{false,true}) {
                            var ordenado = new Filtro(periodo,filtro.texto(),filtro.estado(),filtro.servicioId(),fecha,fecha,
                                    java.util.List.of(new Orden(campo,asc)));
                            assertDoesNotThrow(() -> session.createSelectionQuery("select o.idOrden" + consulta.desde()
                                    + OrdenAtencionConsultaImpl.orden(ordenado,false)), campo.toString());
                        }
                    }
                }
                for (String nombre : new String[]{"findPaginaConDetalle", "findServiciosEnOrdenes"}) {
                    for (var metodo : OrdenAtencionRepository.class.getDeclaredMethods())
                        if (metodo.getName().equals(nombre))
                            assertDoesNotThrow(() -> session.createSelectionQuery(metodo.getAnnotation(Query.class).value()));
                }
                for (var repositorio : new Class<?>[]{ProductoRepository.class, OrdenAtencionRepository.class, PagoRepository.class, MovimientoInventarioRepository.class}) {
                    for (var metodo : repositorio.getDeclaredMethods()) {
                        if (nombres.contains(metodo.getName())) {
                            String hql = metodo.getAnnotation(Query.class).value();
                            assertDoesNotThrow(() -> session.createSelectionQuery(hql), metodo.getName());
                            compiladas++;
                        }
                    }
                }
                for (var repositorio : new Class<?>[]{ClienteRepository.class, VehiculoRepository.class}) {
                    for (var metodo : repositorio.getDeclaredMethods()) {
                        var query = metodo.getAnnotation(Query.class);
                        if (query == null) continue;
                        var seleccion = session.createSelectionQuery(query.value());
                        if (metodo.getName().equals("consultarPagina")) {
                            seleccion.setParameter("nombre", "%ana!%%");
                            seleccion.setParameter("documento", "%123%");
                            seleccion.setFirstResult(15).setMaxResults(15);
                            assertEquals(15, seleccion.getMaxResults());
                            assertEquals(15, seleccion.getFirstResult());
                            assertDoesNotThrow(() -> session.createSelectionQuery(query.countQuery(), Long.class));
                        } else seleccion.setParameter("id", 7);
                    }
                }
            }
            assertEquals(10, compiladas);
        } finally {
            StandardServiceRegistryBuilder.destroy(registro);
        }
    }
}
