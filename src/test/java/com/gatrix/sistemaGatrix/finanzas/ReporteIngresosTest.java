package com.gatrix.sistemaGatrix.finanzas;

import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.model.repository.PagoRepository;
import com.gatrix.sistemaGatrix.model.service.ReporteIngresosService;
import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReporteIngresosTest {
    final PagoRepository pagos = mock(PagoRepository.class);
    final AccesoService acceso = mock(AccesoService.class);
    final Clock clock = Clock.fixed(Instant.parse("2027-01-01T03:00:00Z"), ZoneOffset.UTC);
    final ReporteIngresosService service = new ReporteIngresosService(pagos, acceso, clock);

    @Test void periodosCalendarioYAmbosDiasDelRango() {
        var dia = LocalDate.of(2026,12,31);
        assertEquals(dia.plusDays(1).atStartOfDay(), PeriodoReporte.diario(dia).finExclusivo());
        var semana = PeriodoReporte.semanal(LocalDate.of(2027,1,3));
        assertEquals(LocalDate.of(2026,12,28), semana.desde());
        assertEquals(LocalDate.of(2027,1,4).atStartOfDay(), semana.finExclusivo());
        assertEquals(LocalDate.of(2027,1,1).atStartOfDay(), PeriodoReporte.mensual(dia).finExclusivo());
        assertEquals(LocalDate.of(2024,3,1).atStartOfDay(), PeriodoReporte.mensual(LocalDate.of(2024,2,29)).finExclusivo());
        var rango = PeriodoReporte.rango(dia, dia);
        assertEquals(dia.atStartOfDay(), rango.inicio());
        assertEquals(dia.plusDays(1).atStartOfDay(), rango.finExclusivo());
        assertThrows(IllegalArgumentException.class, () -> PeriodoReporte.rango(dia, dia.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> PeriodoReporte.rango(null, dia));
    }

    @Test void consultaConfirmadosPorFechaDePagoConSumaExactaEInstantaneaInmutable() {
        var periodo = PeriodoReporte.diario(LocalDate.of(2026,12,31));
        var lista = new ArrayList<>(List.of(linea(1,"Efectivo","0.10"),linea(2,"Efectivo","0.20"),linea(3,"Tarjeta","5.00")));
        when(pagos.consultarIngresos(EstadoPago.CONFIRMADO,periodo.inicio(),periodo.finExclusivo())).thenReturn(lista);
        var r = service.consultar(periodo);
        assertEquals(new BigDecimal("5.30"),r.total());
        assertEquals(3,r.cantidad());
        assertEquals(new BigDecimal("0.30"),r.metodos().getFirst().total());
        assertEquals(2,r.metodos().getFirst().cantidad());
        assertEquals(LocalDateTime.of(2026,12,31,22,0), r.generado());
        assertEquals("PEN",r.moneda());
        lista.clear(); assertEquals(3,r.pagos().size());
        assertThrows(UnsupportedOperationException.class,()->r.pagos().clear());
        var orden = inOrder(acceso,pagos);
        orden.verify(acceso).verificarAcceso(AccesoService.Modulo.FINANZAS);
        orden.verify(pagos).consultarIngresos(EstadoPago.CONFIRMADO,periodo.inicio(),periodo.finExclusivo());
        verifyNoMoreInteractions(pagos);
    }

    @Test void vacioYDenegacionAntesDeAccederAlNegocio() {
        var p = PeriodoReporte.diario(LocalDate.of(2026,1,1));
        when(pagos.consultarIngresos(any(),any(),any())).thenReturn(List.of());
        assertEquals(BigDecimal.ZERO,service.consultar(p).total());
        clearInvocations(pagos);
        doThrow(new AccesoDenegadoException("denegado")).when(acceso).verificarAcceso(any());
        assertThrows(AccesoDenegadoException.class,()->service.consultar(p));
        verifyNoInteractions(pagos);
    }

    public static IngresoReporte linea(int id,String metodo,String monto) {
        return new IngresoReporte(id,id+100,LocalDateTime.of(2026,12,31,12,0),metodo,new BigDecimal(monto),"ÓP-ñ"+id);
    }
}
