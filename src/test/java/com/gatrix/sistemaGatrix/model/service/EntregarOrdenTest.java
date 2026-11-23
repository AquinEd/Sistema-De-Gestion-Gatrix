package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.SesionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.time.*;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Unit tests: real business services, mocked repositories; no transaction manager or database.
class EntregarOrdenTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-10-24T18:00:00Z"), ZoneId.of("America/Lima"));
    private static final LocalDateTime AHORA = LocalDateTime.now(RELOJ);
    private OrdenAtencionRepository ordenes;
    private PagoRepository pagos;
    private AtencionService servicio;
    private OrdenAtencion orden;
    private Pago pago;

    @BeforeEach
    void preparar() {
        ordenes = mock(OrdenAtencionRepository.class);
        pagos = mock(PagoRepository.class);
        PagoService finanzas = new PagoService(pagos, mock(MetodoPagoRepository.class), ordenes, mock(AccesoService.class), java.time.Clock.systemUTC());
        servicio = new AtencionService(ordenes, mock(DetalleOrdenRepository.class),
                mock(EmpleadoRepository.class), mock(ClienteRepository.class),
                mock(VehiculoRepository.class), mock(ServicioRepository.class),
                mock(SesionManager.class), finanzas, RELOJ, mock(AccesoService.class));
        orden = OrdenAtencion.builder().idOrden(7).estado(EstadoOrden.PAGADA)
                .total(new BigDecimal("100.00")).fechaHoraIngreso(AHORA.minusHours(3))
                .fechaHoraFinalizacion(AHORA.minusHours(1)).fechaHoraEntregaEstimada(AHORA.plusHours(1)).build();
        pago = Pago.builder().idPago(9).ordenAtencion(orden)
                .monto(new BigDecimal("100.0")).estadoPago(EstadoPago.CONFIRMADO).build();
        when(ordenes.findByIdParaEntrega(7)).thenReturn(Optional.of(orden));
        when(pagos.findByOrdenAtencion_IdOrden(7)).thenReturn(Optional.of(pago));
    }

    @Test
    void entregaOrdenPersistidaYPreservaFechasYPago() {
        LocalDateTime ingreso = orden.getFechaHoraIngreso();
        LocalDateTime estimada = orden.getFechaHoraEntregaEstimada();
        LocalDateTime finalizacion = orden.getFechaHoraFinalizacion();
        // The UI object is stale: the service must use the freshly loaded order.
        servicio.entregarOrden(OrdenAtencion.builder().idOrden(7).estado(EstadoOrden.EN_PROCESO).build());
        assertAll(
                () -> assertEquals(EstadoOrden.ENTREGADA, orden.getEstado()),
                () -> assertEquals(AHORA, orden.getFechaHoraEntregaReal()),
                () -> assertEquals(ingreso, orden.getFechaHoraIngreso()),
                () -> assertEquals(estimada, orden.getFechaHoraEntregaEstimada()),
                () -> assertEquals(finalizacion, orden.getFechaHoraFinalizacion()),
                () -> assertEquals(EstadoPago.CONFIRMADO, pago.getEstadoPago()),
                () -> assertEquals(new BigDecimal("100.0"), pago.getMonto()));
        verify(ordenes).saveAndFlush(orden);
        verify(pagos, never()).save(any());
    }

    @Test
    void admiteEntregaIgualAFinalizacion() {
        orden.setFechaHoraFinalizacion(AHORA);
        servicio.entregarOrden(orden);
        assertEquals(AHORA, orden.getFechaHoraEntregaReal());
    }

    @Test
    void admiteEstimacionNula() {
        orden.setFechaHoraEntregaEstimada(null);
        servicio.entregarOrden(orden);
        assertEquals(EstadoOrden.ENTREGADA, orden.getEstado());
        assertNull(orden.getFechaHoraEntregaEstimada());
    }

    @Test
    void rechazaEntregaUnNanosegundoAnteriorAFinalizacion() {
        orden.setFechaHoraFinalizacion(AHORA.plusNanos(1));
        rechazarSinModificar();
    }

    @Test
    void rechazaFinalizacionAusente() {
        orden.setFechaHoraFinalizacion(null);
        rechazarSinModificar();
    }

    @Test
    void rechazaOrdenNula() {
        assertThrows(IllegalArgumentException.class, () -> servicio.entregarOrden(null));
        verifyNoInteractions(ordenes, pagos);
    }

    @Test
    void rechazaOrdenSinId() {
        assertThrows(IllegalArgumentException.class, () -> servicio.entregarOrden(new OrdenAtencion()));
        verifyNoInteractions(ordenes, pagos);
    }

    @Test
    void rechazaOrdenInexistente() {
        when(ordenes.findByIdParaEntrega(7)).thenReturn(Optional.empty());
        rechazarSinModificar();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoOrden.class, names = "PAGADA", mode = EnumSource.Mode.EXCLUDE)
    @NullSource
    void rechazaEstadoDistintoDePagada(EstadoOrden estado) {
        orden.setEstado(estado);
        rechazarSinModificar();
    }

    @Test
    void rechazaFechaDeEntregaYaRegistradaInclusoSiFiguraPagada() {
        orden.setFechaHoraEntregaReal(AHORA.minusMinutes(5));
        rechazarSinModificar();
    }

    @Test
    void rechazaSegundaEntregaSinSobrescribirFecha() {
        servicio.entregarOrden(orden);
        clearInvocations(ordenes);
        rechazarSinModificar();
    }

    @Test
    void rechazaPagoAusente() {
        when(pagos.findByOrdenAtencion_IdOrden(7)).thenReturn(Optional.empty());
        rechazarSinModificar();
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPago.class, names = "CONFIRMADO", mode = EnumSource.Mode.EXCLUDE)
    @NullSource
    void rechazaPagoNoConfirmado(EstadoPago estado) {
        pago.setEstadoPago(estado);
        rechazarSinModificar();
    }

    @ParameterizedTest
    @ValueSource(strings = {"99.99", "100.01"})
    void rechazaImporteDistintoDelTotal(String monto) {
        pago.setMonto(new BigDecimal(monto));
        rechazarSinModificar();
    }

    @Test
    void rechazaImporteNulo() {
        pago.setMonto(null);
        rechazarSinModificar();
    }

    @Test
    void rechazaTotalNulo() {
        orden.setTotal(null);
        rechazarSinModificar();
    }

    @Test
    void rechazaPagoDeOtraOrden() {
        pago.setOrdenAtencion(OrdenAtencion.builder().idOrden(8).build());
        rechazarSinModificar();
    }

    @Test
    void rechazaPagoSinOrden() {
        pago.setOrdenAtencion(null);
        rechazarSinModificar();
    }

    @Test
    void rechazaPagoConOrdenSinId() {
        pago.setOrdenAtencion(new OrdenAtencion());
        rechazarSinModificar();
    }

    @Test
    void propagaFalloDePersistenciaSinAfirmarRollback() {
        var fallo = new DataAccessResourceFailureException("Fallo simulado");
        doThrow(fallo).when(ordenes).saveAndFlush(orden);
        assertSame(fallo, assertThrows(DataAccessResourceFailureException.class,
                () -> servicio.entregarOrden(orden)));
        // A mock cannot prove rollback of database writes or locks.
    }

    private void rechazarSinModificar() {
        EstadoOrden estado = orden.getEstado();
        LocalDateTime real = orden.getFechaHoraEntregaReal();
        LocalDateTime finalizacion = orden.getFechaHoraFinalizacion();
        LocalDateTime estimada = orden.getFechaHoraEntregaEstimada();
        assertThrows(IllegalArgumentException.class, () -> servicio.entregarOrden(orden));
        assertAll(
                () -> assertEquals(estado, orden.getEstado()),
                () -> assertEquals(real, orden.getFechaHoraEntregaReal()),
                () -> assertEquals(finalizacion, orden.getFechaHoraFinalizacion()),
                () -> assertEquals(estimada, orden.getFechaHoraEntregaEstimada()));
        verify(ordenes, never()).saveAndFlush(any());
        verify(ordenes, never()).save(any());
        verify(pagos, never()).save(any());
    }
}
