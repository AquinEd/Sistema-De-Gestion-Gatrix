package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Caracterización del servicio SIN modificar: repositorios simulados, sin transacciones ni BD reales. */
class PagoServiceCaracterizacionTest {
    final PagoRepository pagos = mock(PagoRepository.class);
    final MetodoPagoRepository metodos = mock(MetodoPagoRepository.class);
    final OrdenAtencionRepository ordenes = mock(OrdenAtencionRepository.class);
    final AccesoService acceso = mock(AccesoService.class);
    final PagoService service = new PagoService(pagos, metodos, ordenes, acceso,
            java.time.Clock.fixed(java.time.Instant.parse("2027-01-01T03:00:00Z"),java.time.ZoneOffset.UTC));
    final OrdenAtencion orden = OrdenAtencion.builder().idOrden(2).estado(EstadoOrden.FINALIZADA)
            .total(new BigDecimal("27.50")).build();
    final MetodoPago metodo = MetodoPago.builder().idMetodo(1).nombre("Efectivo").build();

    PagoServiceCaracterizacionTest() {
        when(ordenes.findById(2)).thenReturn(Optional.of(orden));
        when(metodos.findById(1)).thenReturn(Optional.of(metodo));
        when(pagos.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test void recargaElTotalPersistidoYRegistraUnaVezLaOrdenSeleccionada() {
        var desactualizada = OrdenAtencion.builder().idOrden(2).total(BigDecimal.ONE).build();
        Pago pago = service.registrarPago(desactualizada, metodo, " OP-002 ");
        assertSame(orden, pago.getOrdenAtencion());
        assertEquals(new BigDecimal("27.50"), pago.getMonto());
        assertEquals("OP-002", pago.getNroOperacion());
        assertEquals(EstadoPago.CONFIRMADO, pago.getEstadoPago());
        assertEquals(EstadoOrden.PAGADA, orden.getEstado());
        var secuencia = inOrder(acceso, ordenes, pagos, metodos);
        secuencia.verify(acceso).verificarAcceso(AccesoService.Modulo.FINANZAS);
        secuencia.verify(ordenes).findById(2);
        secuencia.verify(pagos).existsByOrdenAtencion_IdOrden(2);
        secuencia.verify(metodos).findById(1);
        secuencia.verify(pagos).save(pago);
        secuencia.verify(ordenes).save(orden);
        verifyNoMoreInteractions(acceso, ordenes, pagos, metodos);
    }

    @Test void nuevoPagoYResumenHoyUsanLimaAunqueElRelojEsteEnUtc() {
        var pago = service.registrarPago(orden, metodo, null);
        assertEquals(java.time.LocalDateTime.of(2026,12,31,22,0),pago.getFechaHora());
        service.totalIngresosHoy();
        verify(pagos).sumarEnPeriodo(EstadoPago.CONFIRMADO,
                java.time.LocalDate.of(2026,12,31).atStartOfDay(),java.time.LocalDate.of(2027,1,1).atStartOfDay());
    }

    @Test void rechazaPagoDuplicadoSinEscrituras() {
        when(pagos.existsByOrdenAtencion_IdOrden(2)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, metodo, ""));
        sinEscrituras();
    }

    @ParameterizedTest @EnumSource(value = EstadoOrden.class, names = "FINALIZADA", mode = EnumSource.Mode.EXCLUDE)
    void rechazaTodoEstadoDistintoDeFinalizada(EstadoOrden estado) {
        orden.setEstado(estado);
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, metodo, ""));
        sinEscrituras();
    }

    @ParameterizedTest @ValueSource(strings = {"0", "-1"})
    void rechazaMontoNoPositivo(String total) {
        orden.setTotal(new BigDecimal(total));
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, metodo, ""));
        sinEscrituras();
    }

    @Test void rechazaMontoNulo() {
        orden.setTotal(null);
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, metodo, ""));
        sinEscrituras();
    }

    @Test void exigeOrdenYMetodoConIdentidadYLimitaOperacion() {
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(null, metodo, ""));
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(new OrdenAtencion(), metodo, ""));
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, null, ""));
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, new MetodoPago(), ""));
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, metodo, "1".repeat(31)));
        verifyNoInteractions(pagos, metodos, ordenes);
    }

    @Test void exigeOrdenYMetodoExistentes() {
        when(ordenes.findById(2)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, metodo, ""));
        when(ordenes.findById(2)).thenReturn(Optional.of(orden));
        when(metodos.findById(1)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.registrarPago(orden, metodo, ""));
        sinEscrituras();
    }

    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {"   "})
    void operacionOpcionalSePersisteNula(String operacion) {
        assertNull(service.registrarPago(orden, metodo, operacion).getNroOperacion());
    }

    private void sinEscrituras() {
        verify(pagos, never()).save(any());
        verify(ordenes, never()).save(any());
    }
}
