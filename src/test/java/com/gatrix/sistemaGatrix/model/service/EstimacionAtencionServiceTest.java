package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.Arguments;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EstimacionAtencionServiceTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-10-24T15:00:00Z"), ZoneId.of("America/Lima"));
    private static final LocalDateTime INGRESO = LocalDateTime.now(RELOJ).plusMinutes(10);
    private AtencionService servicio;
    private OrdenAtencionRepository ordenes;
    private ClienteRepository clientes;
    private VehiculoRepository vehiculos;
    private ServicioRepository catalogo;
    private DetalleOrdenRepository detalles;
    private Servicio lavado;
    private Servicio completo;
    private Empleado operario;
    private OrdenAtencion existente;

    @BeforeEach
    void preparar() {
        ordenes = mock(OrdenAtencionRepository.class);
        clientes = mock(ClienteRepository.class);
        vehiculos = mock(VehiculoRepository.class);
        catalogo = mock(ServicioRepository.class);
        detalles = mock(DetalleOrdenRepository.class);
        EmpleadoRepository empleados = mock(EmpleadoRepository.class);
        SesionManager sesion = mock(SesionManager.class);
        operario = Empleado.builder().idEmpleado(3).cargo(Cargo.OPERARIO).activo(true).build();
        when(empleados.findById(3)).thenReturn(Optional.of(operario));
        var recepcionista = Empleado.builder().idEmpleado(4).cargo(Cargo.RECEPCIONISTA).activo(true).build();
        when(empleados.findById(4)).thenReturn(Optional.of(recepcionista));
        when(sesion.getUsuarioActual()).thenReturn(Usuario.builder().empleado(recepcionista).build());
        servicio = new AtencionService(ordenes, detalles, empleados, clientes, vehiculos,
                catalogo, sesion, mock(PagoService.class), RELOJ, mock(AccesoService.class));
        lavado = Servicio.builder().idServicio(1).nombre("Lavado básico").precioBase(new BigDecimal("20.00"))
                .activo(true).duracionEstimadaMinutos(30).build();
        completo = Servicio.builder().idServicio(2).nombre("Lavado completo").precioBase(new BigDecimal("35.00"))
                .activo(true).duracionEstimadaMinutos(60).build();
        when(catalogo.findById(1)).thenReturn(Optional.of(lavado));
        when(catalogo.findById(2)).thenReturn(Optional.of(completo));
        when(clientes.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(vehiculos.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(ordenes.saveAndFlush(any())).thenAnswer(inv -> {
            OrdenAtencion orden = inv.getArgument(0);
            if (orden.getIdOrden() == null) orden.setIdOrden(10);
            return orden;
        });
        existente = OrdenAtencion.builder().idOrden(10).estado(EstadoOrden.EN_PROCESO)
                .recepcionista(operario).fechaHoraIngreso(INGRESO.minusDays(5))
                .fechaHoraEntregaEstimada(INGRESO.minusDays(5).plusMinutes(77).plusSeconds(43).plusNanos(123))
                .build();
        when(ordenes.findByIdParaEntrega(10)).thenReturn(Optional.of(existente));
    }

    @Test
    void nuevaAutomaticaUsaDuracionesRecargadasEIgnoraPrevisualizacion() {
        Servicio obsoleto = Servicio.builder().idServicio(1).duracionEstimadaMinutos(1).build();
        OrdenAtencion orden = guardar(null, INGRESO, INGRESO.plusMinutes(1), ModoEstimacion.AUTOMATICA,
                List.of(obsoleto, completo));
        assertEquals(INGRESO.plusMinutes(90), orden.getFechaHoraEntregaEstimada());
        assertEquals(new BigDecimal("55.00"), orden.getTotal());
        assertEquals(2, orden.getDetalles().size());
        assertTrue(orden.getDetalles().stream().allMatch(d -> d.getCantidad() == 1));
        verify(ordenes).saveAndFlush(orden);
    }

    @Test
    void ingresoAusenteSeResuelveConClockUnaSolaVez() {
        OrdenAtencion orden = guardar(null, null, null, ModoEstimacion.AUTOMATICA);
        assertEquals(LocalDateTime.now(RELOJ), orden.getFechaHoraIngreso());
        assertEquals(LocalDateTime.now(RELOJ).plusMinutes(90), orden.getFechaHoraEntregaEstimada());
    }

    @Test
    void nuevaManualRespetaAjusteEnLugarDeSumarDuraciones() {
        var manual = INGRESO.plusMinutes(120).plusSeconds(29);
        assertEquals(manual, guardar(null, INGRESO, manual, ModoEstimacion.MANUAL).getFechaHoraEntregaEstimada());
    }

    @Test
    void manualAdmiteEstimacionIgualAlIngreso() {
        assertEquals(INGRESO, guardar(null, INGRESO, INGRESO, ModoEstimacion.MANUAL).getFechaHoraEntregaEstimada());
    }

    @Test
    void manualNoAdmiteEstimacionAusente() {
        assertThrows(IllegalArgumentException.class, () -> guardar(null, INGRESO, null, ModoEstimacion.MANUAL));
        sinEscrituras();
    }

    @Test
    void manualRechazaEstimacionAnteriorPorUnNanosegundo() {
        assertThrows(IllegalArgumentException.class,
                () -> guardar(null, INGRESO, INGRESO.minusNanos(1), ModoEstimacion.MANUAL));
        sinEscrituras();
    }

    @Test
    void edicionConservarUsaValorPersistidoExactoIgnorandoPreviewYCambiosDeCatalogo() {
        var original = existente.getFechaHoraEntregaEstimada();
        lavado.setDuracionEstimadaMinutos(100);
        assertEquals(original, guardar(existente, existente.getFechaHoraIngreso(), INGRESO,
                ModoEstimacion.CONSERVAR).getFechaHoraEntregaEstimada());
    }

    @Test
    void edicionConservarPermiteEstimacionHistoricaNula() {
        existente.setFechaHoraEntregaEstimada(null);
        assertNull(guardar(existente, existente.getFechaHoraIngreso(), INGRESO,
                ModoEstimacion.CONSERVAR).getFechaHoraEntregaEstimada());
    }

    @Test
    void edicionRecalculaSoloConAutomaticoExplicito() {
        assertEquals(existente.getFechaHoraIngreso().plusMinutes(90),
                guardar(existente, existente.getFechaHoraIngreso(), null,
                        ModoEstimacion.AUTOMATICA).getFechaHoraEntregaEstimada());
    }

    @Test
    void edicionConAjusteManualExplicitoReemplazaEstimacion() {
        assertEquals(INGRESO, guardar(existente, existente.getFechaHoraIngreso(), INGRESO,
                ModoEstimacion.MANUAL).getFechaHoraEntregaEstimada());
    }

    @Test
    void nuevaNoPuedePedirConservar() {
        assertThrows(IllegalArgumentException.class, () -> guardar(null, INGRESO, null, ModoEstimacion.CONSERVAR));
        sinEscrituras();
    }

    @Test
    void rechazaModoNulo() {
        assertThrows(IllegalArgumentException.class, () -> guardar(null, INGRESO, null, null));
        sinEscrituras();
    }

    @Test
    void conservarRechazaIngresoPosteriorALaEstimacionSinSobrescribirFechas() {
        var ingresoOriginal = existente.getFechaHoraIngreso();
        var estimadaOriginal = existente.getFechaHoraEntregaEstimada();
        assertThrows(IllegalArgumentException.class,
                () -> guardar(existente, INGRESO.plusDays(1), null, ModoEstimacion.CONSERVAR));
        assertEquals(ingresoOriginal, existente.getFechaHoraIngreso());
        assertEquals(estimadaOriginal, existente.getFechaHoraEntregaEstimada());
        sinEscrituras();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void rechazaDuracionesInvalidasAntesDeEscribir(Integer minutos) {
        lavado.setDuracionEstimadaMinutos(minutos);
        assertThrows(IllegalArgumentException.class, () -> guardar(null, INGRESO, null, ModoEstimacion.AUTOMATICA));
        sinEscrituras();
    }

    @Test
    void rechazaServicioQueYaNoExisteSinEscribir() {
        when(catalogo.findById(1)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> guardar(null, INGRESO, null, ModoEstimacion.AUTOMATICA));
        sinEscrituras();
    }

    static Stream<Arguments> cerradas() {
        return Stream.of(EstadoOrden.FINALIZADA, EstadoOrden.PAGADA, EstadoOrden.ENTREGADA)
                .flatMap(estado -> Stream.of(ModoEstimacion.values()).map(modo -> Arguments.of(estado, modo)));
    }

    @ParameterizedTest
    @MethodSource("cerradas")
    void noModificaOrdenCerradaEnNingunModo(EstadoOrden estado, ModoEstimacion modo) {
        existente.setEstado(estado);
        existente.setFechaHoraFinalizacion(INGRESO.minusDays(5).plusMinutes(50));
        existente.setFechaHoraEntregaReal(INGRESO.minusDays(5).plusMinutes(80));
        var ingreso = existente.getFechaHoraIngreso();
        var estimada = existente.getFechaHoraEntregaEstimada();
        var finalizacion = existente.getFechaHoraFinalizacion();
        var real = existente.getFechaHoraEntregaReal();
        assertThrows(IllegalStateException.class, () -> guardar(existente, INGRESO, INGRESO.plusHours(2), modo));
        assertEquals(estado, existente.getEstado());
        assertEquals(ingreso, existente.getFechaHoraIngreso());
        assertEquals(estimada, existente.getFechaHoraEntregaEstimada());
        assertEquals(finalizacion, existente.getFechaHoraFinalizacion());
        assertEquals(real, existente.getFechaHoraEntregaReal());
        sinEscrituras();
    }

    private OrdenAtencion guardar(OrdenAtencion editar, LocalDateTime ingreso, LocalDateTime estimada, ModoEstimacion modo) {
        return guardar(editar, ingreso, estimada, modo, List.of(lavado, completo));
    }

    private OrdenAtencion guardar(OrdenAtencion editar, LocalDateTime ingreso, LocalDateTime estimada,
                                 ModoEstimacion modo, List<Servicio> seleccionados) {
        return servicio.guardarOrden(editar, "Cliente prueba", TipoDocumento.DNI, "12345678", "999999999", "",
                "ABC-123", "Toyota", "", "", "", ingreso, estimada, operario, seleccionados, "", modo);
    }

    private void sinEscrituras() {
        verify(clientes, never()).save(any());
        verify(vehiculos, never()).save(any());
        verify(ordenes, never()).saveAndFlush(any());
        verifyNoInteractions(detalles);
    }
}
