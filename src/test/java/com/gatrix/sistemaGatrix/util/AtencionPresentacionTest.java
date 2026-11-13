package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.model.entity.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;

class AtencionPresentacionTest {
    @Test void ordenGlobalPorCabecerasAntesDePaginarSinDuplicadosEnEmpates() {
        var datos = new ArrayList<OrdenAtencion>();
        for (int i=12;i>=1;i--) {
            var o = orden(i,HOY.atTime(10,0),EstadoOrden.PAGADA,1);
            o.getCliente().setNombreRazon(i <= 3 ? "Zeta" : "Ana");
            datos.add(o);
        }
        for (var campo : CampoOrden.values()) for (boolean asc : new boolean[]{false,true}) {
            var f = new Filtro(Periodo.TODAS,"",EstadoOrden.PAGADA,7,null,null,List.of(new Orden(campo,asc)));
            var conjunto = evaluar(datos,f,HOY,false).ordenes();
            var ids = new ArrayList<Integer>();
            for (int pagina=0;pagina<3;pagina++)
                paginar(conjunto,pagina,5).filas().forEach(o -> ids.add(o.getIdOrden()));
            assertEquals(12,new HashSet<>(ids).size());
            assertEquals(conjunto.stream().map(OrdenAtencion::getIdOrden).toList(),ids);
            assertEquals(asc ? (campo==CampoOrden.CLIENTE ? 4 : 1) : (campo==CampoOrden.CLIENTE ? 3 : 12),ids.getFirst());
        }
    }
    @Test void todasIncluyeHistoriaYCombinaEstadoBusquedaYServicio() {
        var antigua = orden(1, LocalDateTime.of(2001,1,1,0,0), EstadoOrden.PAGADA, 1);
        for (var periodo : List.of(Periodo.HOY, Periodo.SEMANA, Periodo.MES))
            assertTrue(evaluar(List.of(antigua), filtro(periodo), HOY, false).ordenes().isEmpty());
        var todas = new Filtro(Periodo.TODAS, " ANA ", EstadoOrden.PAGADA, 7);
        var resultado = evaluar(List.of(antigua), todas, HOY, false);
        assertEquals(List.of(antigua), resultado.ordenes());
        assertEquals(new Medida(1,0), resultado.indicadores().atenciones());
        assertTrue(evaluar(List.of(antigua), new Filtro(Periodo.TODAS,"otro",null,null), HOY,false).ordenes().isEmpty());
        assertTrue(evaluar(List.of(antigua), new Filtro(Periodo.TODAS,"",EstadoOrden.REGISTRADA,null), HOY,false).ordenes().isEmpty());
    }

    @Test void rangoIncluyeDiasCompletosYCruzaMesYAnio() {
        var desde = LocalDate.of(2025,12,31);
        var hasta = LocalDate.of(2026,1,1);
        var f = new Filtro(Periodo.PERSONALIZADO,"ana",EstadoOrden.PAGADA,7,desde,hasta);
        var inicio = orden(1,desde.atStartOfDay(),EstadoOrden.PAGADA,1);
        var fin = orden(2,hasta.atTime(LocalTime.MAX),EstadoOrden.PAGADA,2);
        var antes = orden(3,desde.atStartOfDay().minusNanos(1),EstadoOrden.PAGADA,3);
        var despues = orden(4,hasta.plusDays(1).atStartOfDay(),EstadoOrden.PAGADA,4);
        var resultado = evaluar(List.of(antes,despues,fin,inicio),f,HOY,true);
        assertEquals(List.of(inicio,fin),resultado.ordenes());
        assertEquals(new Medida(2,0),resultado.indicadores().clientes());
        assertFalse(f.tieneComparacion());
        assertEquals(new Intervalo(desde.atStartOfDay(),hasta.plusDays(1).atStartOfDay()),f.intervalo(HOY,false));
    }

    @Test void fechasIgualesRepresentanUnDiaSinDependerDelRelojReal() {
        var f = new Filtro(Periodo.PERSONALIZADO,"",null,null,HOY,HOY);
        assertEquals(intervalo(Periodo.HOY,HOY,false),f.intervalo(HOY,false));
    }

    @Test void rangoRechazaFechasAusentesOInvertidas() {
        for (var fechas : new LocalDate[][]{{null,HOY},{HOY,null},{null,null},{HOY.plusDays(1),HOY}})
            assertThrows(IllegalArgumentException.class, () ->
                    new Filtro(Periodo.PERSONALIZADO,"",null,null,fechas[0],fechas[1]).intervalo(HOY,false));
    }
    private static final LocalDate HOY = LocalDate.of(2026, 10, 25);

    @Test
    void hoyIncluyeInicioYExcluyeSiguienteDia() {
        var rango = intervalo(Periodo.HOY, HOY, false);
        assertEquals(HOY.atStartOfDay(), rango.inicio());
        assertEquals(HOY.plusDays(1).atStartOfDay(), rango.fin());
        assertTrue(rango.contiene(rango.inicio()));
        assertFalse(rango.contiene(rango.fin()));
        assertFalse(rango.contiene(null));
    }

    @Test
    void semanaEmpiezaLunesInclusoEnDomingo() {
        assertEquals(new Intervalo(LocalDate.of(2026, 10, 19).atStartOfDay(),
                LocalDate.of(2026, 10, 26).atStartOfDay()), intervalo(Periodo.SEMANA, HOY, false));
    }

    @Test
    void mesYAnteriorRespetanDistintaCantidadDeDias() {
        assertEquals(new Intervalo(LocalDate.of(2028, 2, 1).atStartOfDay(),
                LocalDate.of(2028, 3, 1).atStartOfDay()), intervalo(Periodo.MES, LocalDate.of(2028, 3, 10), true));
    }

    @Test
    void semanaAnteriorPuedeCruzarElAnio() {
        var hoy = LocalDate.of(2027, 1, 1);
        assertEquals(LocalDate.of(2026, 12, 21).atStartOfDay(), intervalo(Periodo.SEMANA, hoy, true).inicio());
        assertEquals(LocalDate.of(2026, 12, 28).atStartOfDay(), intervalo(Periodo.SEMANA, hoy, true).fin());
    }

    @Test
    void comparaPeriodosCalendarioCompletosIncluyendoCitasFuturas() {
        var cita = orden(1, HOY.plusDays(3).atTime(15, 0), EstadoOrden.REGISTRADA, 1);
        assertEquals(1, evaluar(List.of(cita), filtro(Periodo.MES), HOY, false).ordenes().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ana", "12345678", "abc-123", "999999999"})
    void conservaBusquedaPorNombreDocumentoPlacaYTelefono(String texto) {
        var orden = orden(1, HOY.atTime(10, 0), EstadoOrden.EN_PROCESO, 1);
        var f = new Filtro(Periodo.HOY, texto, null, null);
        assertEquals(List.of(orden), evaluar(List.of(orden), f, HOY, true).ordenes());
    }

    @Test
    void combinaTextoEstadoServicioYPeriodoSinSobrescribirFiltros() {
        var coincide = orden(1, HOY.atTime(10, 0), EstadoOrden.PAGADA, 1);
        coincide.setDetalles(List.of(detalle(7), detalle(8)));
        var otra = orden(2, HOY.atTime(11, 0), EstadoOrden.EN_PROCESO, 2);
        otra.setDetalles(List.of(detalle(8)));
        var f = new Filtro(Periodo.HOY, " ANA ", EstadoOrden.PAGADA, 8);
        assertEquals(List.of(coincide), evaluar(List.of(otra, coincide), f, HOY, true).ordenes());
        assertTrue(evaluar(List.of(coincide), new Filtro(Periodo.HOY, "ana", EstadoOrden.PAGADA, 99), HOY, true).ordenes().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(EstadoOrden.class)
    void admiteCadaEstadoComoFiltro(EstadoOrden estado) {
        var orden = orden(1, HOY.atTime(10, 0), estado, 1);
        assertEquals(1, evaluar(List.of(orden), new Filtro(Periodo.HOY, "", estado, null), HOY, true).ordenes().size());
    }

    @Test
    void ordenEstablePorFechaEIdEnAmbosSentidos() {
        var a = orden(1, HOY.atTime(10, 0), EstadoOrden.REGISTRADA, 1);
        var b = orden(2, HOY.atTime(10, 0), EstadoOrden.REGISTRADA, 1);
        var c = orden(3, HOY.atTime(11, 0), EstadoOrden.REGISTRADA, 1);
        var origen = new ArrayList<>(List.of(c, b, a));
        assertEquals(List.of(a, b, c), evaluar(origen, filtro(Periodo.HOY), HOY, true).ordenes());
        assertEquals(List.of(c, b, a), evaluar(origen, filtro(Periodo.HOY), HOY, false).ordenes());
        assertEquals(List.of(c, b, a), origen);
    }

    @Test
    void indicadoresCuentanOrdenesYClientesUnicosNoLineasDeServicio() {
        var a = orden(1, HOY.atTime(10, 0), EstadoOrden.EN_PROCESO, 1);
        a.setDetalles(List.of(detalle(7), detalle(8)));
        var b = orden(2, HOY.atTime(11, 0), EstadoOrden.FINALIZADA, 1);
        var c = orden(3, HOY.atTime(12, 0), EstadoOrden.PAGADA, 2);
        var d = orden(4, HOY.atTime(13, 0), EstadoOrden.ENTREGADA, 3);
        var anterior = orden(5, HOY.minusDays(1).atTime(10, 0), EstadoOrden.EN_PROCESO, 1);
        var m = evaluar(List.of(a,b,c,d,anterior), filtro(Periodo.HOY), HOY, true).indicadores();
        assertEquals(new Medida(4,1), m.atenciones());
        assertEquals(new Medida(3,1), m.clientes());
        assertEquals(new Medida(1,1), m.enProceso());
        assertEquals(new Medida(3,0), m.finalizadas());
    }

    @Test
    void indicadoresAnterioresAplicanLosMismosFiltrosYEstadoActual() {
        var hoy = orden(1, HOY.atTime(10,0), EstadoOrden.PAGADA, 1);
        hoy.setDetalles(List.of(detalle(8)));
        var ayer = orden(2, HOY.minusDays(1).atTime(10,0), EstadoOrden.PAGADA, 2);
        ayer.setDetalles(List.of(detalle(8)));
        var excluida = orden(3, HOY.minusDays(1).atTime(10,0), EstadoOrden.FINALIZADA, 3);
        var m = evaluar(List.of(hoy, ayer, excluida), new Filtro(Periodo.HOY, "ana", EstadoOrden.PAGADA, 8), HOY, true).indicadores();
        assertEquals(new Medida(1,1), m.finalizadas());
        assertEquals(new Medida(0,0), m.enProceso());
    }

    @ParameterizedTest
    @CsvSource({"12,10,20.0", "5,10,-50.0", "10,10,0.0", "0,10,-100.0", "1,3,-66.7"})
    void porcentajeRealConUnDecimal(long actual, long anterior, String esperado) {
        assertEquals(Optional.of(new BigDecimal(esperado)), new Medida(actual, anterior).variacion());
    }

    @Test
    void sinDenominadorNoInventaPorcentajes() {
        assertTrue(new Medida(8,0).variacion().isEmpty());
        assertTrue(new Medida(0,0).variacion().isEmpty());
    }

    @Test
    void paginaVaciaTieneIndiceSeguroYRangoCero() {
        var p = paginar(List.of(), 50, 5);
        assertEquals(0, p.indice());
        assertEquals(1, p.paginas());
        assertEquals(0, p.desde());
        assertEquals(0, p.hasta());
        assertTrue(p.filas().isEmpty());
    }

    @Test
    void paginaFinalIncompletaSeAjustaTrasReducirDatos() {
        var lista = new ArrayList<OrdenAtencion>();
        for (int i=1; i<=12; i++) lista.add(orden(i, HOY.atTime(10,0), EstadoOrden.REGISTRADA, i));
        var p = paginar(lista, 99, 5);
        assertEquals(2, p.indice());
        assertEquals(3, p.paginas());
        assertEquals(11, p.desde());
        assertEquals(12, p.hasta());
        assertEquals(12, p.total());
        assertEquals(lista.subList(10,12), p.filas());
        assertEquals(0, paginar(lista, -1, 5).indice());
        assertEquals(0, paginar(lista.subList(0,2), 2,5).indice());
    }

    @Test
    void seleccionSoloSeConservaSiEstaEnLaPaginaVisible() {
        var a = orden(1, HOY.atTime(10,0), EstadoOrden.REGISTRADA, 1);
        assertSame(a, seleccionVisible(List.of(a), 1));
        assertNull(seleccionVisible(List.of(a), 2));
        assertNull(seleccionVisible(List.of(a), null));
    }

    @Test
    void fechaNulaNoSeIntroduceEnUnPeriodo() {
        assertTrue(evaluar(List.of(orden(1,null,EstadoOrden.REGISTRADA,1)), filtro(Periodo.HOY), HOY,true).ordenes().isEmpty());
    }

    private Filtro filtro(Periodo periodo) { return new Filtro(periodo, "", null, null); }

    private static DetalleOrden detalle(int id) {
        return DetalleOrden.builder().servicio(Servicio.builder().idServicio(id).nombre("Servicio " + id).build())
                .cantidad((short)1).precioAplicado(BigDecimal.TEN).build();
    }

    private static OrdenAtencion orden(int id, LocalDateTime fecha, EstadoOrden estado, int cliente) {
        return OrdenAtencion.builder().idOrden(id).fechaHoraIngreso(fecha).estado(estado)
                .cliente(Cliente.builder().idCliente(cliente).nombreRazon("Ana Pérez").nroDocumento("12345678").telefono("999999999").build())
                .vehiculo(Vehiculo.builder().placa("ABC-123").marca("Toyota").build())
                .detalles(List.of(detalle(7))).build();
    }
}

