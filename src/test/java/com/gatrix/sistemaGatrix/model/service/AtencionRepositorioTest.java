package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionConsultaImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AtencionRepositorioTest {
    @Test void cadaCampoPermitidoGeneraOrdenGlobalConDesempateUnicoEnAmbosSentidos() {
        for (var campo : CampoOrden.values()) for (boolean asc : new boolean[]{false,true}) {
            var f = new Filtro(Periodo.TODAS,"ana",EstadoOrden.PAGADA,7,null,null,List.of(new Orden(campo,asc)));
            String orden = OrdenAtencionConsultaImpl.orden(f,false);
            assertTrue(orden.startsWith(" order by "));
            assertTrue(orden.endsWith("o.idOrden"+(asc ? " asc" : " desc")));
            assertFalse(orden.contains(asc ? " desc" : " asc"));
            String esperado = switch(campo) {
                case CLIENTE -> "c.nombreRazon";
                case VEHICULO -> "v.marca";
                case INGRESO -> "o.fechaHoraIngreso";
                case ESTADO -> "case o.estado";
            };
            assertTrue(orden.contains(esperado));
        }
        assertThrows(NullPointerException.class, () -> new Orden(null,true));
    }
    @Test void todasOmiteSoloFechaYEscapaBusquedaLiteralSinMultiplicarDetalles() {
        var f = new Filtro(Periodo.TODAS," A%_! ",EstadoOrden.PAGADA,7);
        var consulta = OrdenAtencionConsultaImpl.consulta(f,f.intervalo(LocalDate.of(2027,1,1),false));
        assertFalse(consulta.desde().contains("fechaHoraIngreso"));
        assertTrue(consulta.desde().contains("o.estado = :estado"));
        assertTrue(consulta.desde().contains("exists (select d"));
        assertEquals(EstadoOrden.PAGADA,consulta.parametros().get("estado"));
        assertEquals(7,consulta.parametros().get("servicio"));
        assertEquals("%a!%!_!!%",consulta.parametros().get("texto"));
    }
    @Test void rangoUsaInicioInclusivoYFinExclusivoParametrizados() {
        var fecha = LocalDate.of(2026,12,31);
        var f = new Filtro(Periodo.PERSONALIZADO,"",null,null,fecha,fecha);
        var consulta = OrdenAtencionConsultaImpl.consulta(f,f.intervalo(fecha,false));
        assertTrue(consulta.desde().contains("o.fechaHoraIngreso >= :inicio"));
        assertTrue(consulta.desde().contains("o.fechaHoraIngreso < :fin"));
        assertEquals(fecha.atStartOfDay(),consulta.parametros().get("inicio"));
        assertEquals(LocalDate.of(2027,1,1).atStartOfDay(),consulta.parametros().get("fin"));
    }
    @Test @SuppressWarnings("unchecked") void paginaLimitaIdsEnBaseDeDatosAntesDeCargarColecciones() throws Exception {
        var em = mock(EntityManager.class);
        var query = (TypedQuery<Integer>)mock(TypedQuery.class,RETURNS_SELF);
        var repo = new OrdenAtencionConsultaImpl();
        var campo = OrdenAtencionConsultaImpl.class.getDeclaredField("entityManager");
        campo.setAccessible(true); campo.set(repo,em);
        when(em.createQuery(anyString(),eq(Integer.class))).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(11,12));
        var f = new Filtro(Periodo.TODAS,"",null,null);
        assertEquals(List.of(11,12),repo.idsPagina(f,f.intervalo(LocalDate.of(2027,1,1),false),true,2,5));
        verify(query).setFirstResult(10);
        verify(query).setMaxResults(5);
        verify(em).createQuery(endsWith("order by o.fechaHoraIngreso asc, o.idOrden asc"),eq(Integer.class));
        verify(em,never()).createQuery(contains("fetch"),eq(Integer.class));
    }
}
