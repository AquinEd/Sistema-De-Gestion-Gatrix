package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.math.BigDecimal;
import java.time.*;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Caracterización: servicio real con repositorios simulados, sin persistencia real. */
class FinalizarOrdenTest {
    final Clock clock = Clock.fixed(Instant.parse("2026-11-10T17:00:00Z"), ZoneId.of("America/Lima"));
    final AccesoService acceso = mock(AccesoService.class);
    final OrdenAtencionRepository repo = mock(OrdenAtencionRepository.class);
    final PagoService pagos = mock(PagoService.class);
    final AtencionService servicio = new AtencionService(repo, mock(DetalleOrdenRepository.class),
            mock(EmpleadoRepository.class), mock(ClienteRepository.class), mock(VehiculoRepository.class),
            mock(ServicioRepository.class), mock(SesionManager.class), pagos, clock, acceso);
    final OrdenAtencion orden = OrdenAtencion.builder().idOrden(8).estado(EstadoOrden.EN_PROCESO)
            .fechaHoraIngreso(LocalDateTime.now(clock).minusHours(1))
            .fechaHoraEntregaEstimada(LocalDateTime.now(clock).plusHours(1)).total(new BigDecimal("50.00"))
            .operario(Empleado.builder().idEmpleado(4).build()).build();
    @BeforeEach void preparar() { when(repo.findByIdParaEntrega(8)).thenReturn(Optional.of(orden)); }
    @ParameterizedTest @EnumSource(value = EstadoOrden.class, names = {"REGISTRADA", "EN_PROCESO"})
    void recargaEstadoYConservaResponsableFechasYTotal(EstadoOrden inicial) {
        orden.setEstado(inicial);
        var ingreso = orden.getFechaHoraIngreso(); var estimada = orden.getFechaHoraEntregaEstimada();
        var operario = orden.getOperario();
        servicio.finalizarOrden(OrdenAtencion.builder().idOrden(8).build());
        assertEquals(EstadoOrden.FINALIZADA, orden.getEstado());
        assertEquals(LocalDateTime.now(clock), orden.getFechaHoraFinalizacion());
        assertEquals(ingreso, orden.getFechaHoraIngreso()); assertEquals(estimada, orden.getFechaHoraEntregaEstimada());
        assertSame(operario, orden.getOperario()); assertEquals(new BigDecimal("50.00"), orden.getTotal());
        assertNull(orden.getFechaHoraEntregaReal()); verify(repo).save(orden);
        assertThrows(IllegalArgumentException.class, () -> servicio.finalizarOrden(orden));
        verify(repo, times(1)).save(any());
        verifyNoInteractions(pagos);
    }
    @ParameterizedTest @EnumSource(value = EstadoOrden.class, names = {"FINALIZADA", "PAGADA", "ENTREGADA"})
    void rechazaEstadoPersistidoAunqueLaSeleccionEsteDesactualizada(EstadoOrden estado) {
        orden.setEstado(estado);
        assertThrows(IllegalArgumentException.class, () -> servicio.finalizarOrden(OrdenAtencion.builder().idOrden(8).estado(EstadoOrden.EN_PROCESO).build()));
        verify(repo, never()).save(any());
    }
    @Test void noFinalizaAntesDelIngreso() {
        orden.setFechaHoraIngreso(LocalDateTime.now(clock).plusNanos(1));
        assertThrows(IllegalArgumentException.class, () -> servicio.finalizarOrden(orden));
        verify(repo, never()).save(any()); assertNull(orden.getFechaHoraFinalizacion());
    }
    @Test void permisoYSesionSeCompruebanAntesDeLeerNegocio() {
        for (var error : new AccesoDenegadoException[]{new AccesoDenegadoException("Sin permiso"), new SesionInvalidaException("Revocada")}) {
            doThrow(error).when(acceso).verificarAcceso(AccesoService.Modulo.ATENCION);
            assertSame(error, assertThrows(AccesoDenegadoException.class, () -> servicio.finalizarOrden(orden)));
        }
        verifyNoInteractions(repo);
    }
}
