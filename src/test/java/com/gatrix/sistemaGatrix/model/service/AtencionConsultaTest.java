package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionConsulta.Conteos;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AtencionConsultaTest {
    final OrdenAtencionRepository repo = mock(OrdenAtencionRepository.class);
    final AccesoService acceso = mock(AccesoService.class);
    final Clock clock = Clock.fixed(Instant.parse("2027-01-01T05:00:00Z"), ZoneId.of("America/Lima"));
    final AtencionService servicio = new AtencionService(repo, mock(DetalleOrdenRepository.class),
            mock(EmpleadoRepository.class), mock(ClienteRepository.class), mock(VehiculoRepository.class),
            mock(ServicioRepository.class), mock(SesionManager.class), mock(PagoService.class), clock, acceso);

    @Test void todasPaginaSoloIdsYDetalleAcotadoConOrdenEstableYAgregados() {
        var f = new Filtro(Periodo.TODAS,"ANA",EstadoOrden.PAGADA,7);
        var intervalo = f.intervalo(LocalDate.now(clock),false);
        when(repo.contarFiltro(f,intervalo)).thenReturn(new Conteos(7,4,0,7));
        when(repo.idsPagina(f,intervalo,false,1,5)).thenReturn(List.of(2,1));
        var a = OrdenAtencion.builder().idOrden(1).build();
        var b = OrdenAtencion.builder().idOrden(2).build();
        when(repo.findPaginaConDetalle(List.of(2,1))).thenReturn(List.of(a,b));
        var vista = servicio.consultar(f,false,99,5);
        assertEquals(List.of(b,a),vista.pagina().filas());
        assertEquals(1,vista.pagina().indice());
        assertEquals(2,vista.pagina().paginas());
        assertEquals(6,vista.pagina().desde());
        assertEquals(7,vista.pagina().hasta());
        assertEquals(new Medida(4,0),vista.indicadores().clientes());
        var orden = inOrder(acceso,repo);
        orden.verify(acceso).verificarAcceso(AccesoService.Modulo.ATENCION);
        orden.verify(repo).contarFiltro(f,intervalo);
        orden.verify(repo).idsPagina(f,intervalo,false,1,5);
        orden.verify(repo).findPaginaConDetalle(List.of(2,1));
        verifyNoMoreInteractions(repo);
    }
    @Test void hoyUsaClockYConservaComparacionAnteriorConLosMismosFiltros() {
        var f = new Filtro(Periodo.HOY,"placa",EstadoOrden.EN_PROCESO,null);
        var hoy = LocalDate.of(2027,1,1);
        when(repo.contarFiltro(eq(f),any())).thenReturn(Conteos.CERO);
        var vista = servicio.consultar(f,true,8,5);
        verify(repo).contarFiltro(f,f.intervalo(hoy,false));
        verify(repo).contarFiltro(f,f.intervalo(hoy,true));
        verify(repo,never()).idsPagina(any(),any(),anyBoolean(),anyInt(),anyInt());
        verify(repo,never()).findPaginaConDetalle(any());
        assertEquals(new Pagina(List.of(),0,1,0,0,0),vista.pagina());
    }
    @Test void rangoInvalidoNoConsultaRepositoriosDeNegocio() {
        var hoy = LocalDate.now(clock);
        for (var fechas : new LocalDate[][]{{null,hoy},{hoy,null},{hoy.plusDays(1),hoy}})
            assertThrows(IllegalArgumentException.class, () -> servicio.consultar(
                    new Filtro(Periodo.PERSONALIZADO,"",null,null,fechas[0],fechas[1]),false,0,5));
        verifyNoInteractions(repo);
    }
    @Test void permisoDenegadoImpideInclusoConteosYCatalogoHistorico() {
        doThrow(new AccesoDenegadoException("Sin permiso")).when(acceso).verificarAcceso(AccesoService.Modulo.ATENCION);
        assertThrows(AccesoDenegadoException.class, () -> servicio.consultar(new Filtro(Periodo.TODAS,"",null,null),false,0,5));
        assertThrows(AccesoDenegadoException.class,servicio::serviciosEnOrdenes);
        verifyNoInteractions(repo);
    }
}
