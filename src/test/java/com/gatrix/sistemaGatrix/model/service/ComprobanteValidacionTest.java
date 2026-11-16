package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DatosDePruebaComprobante {
    final PagoRepository pagos = mock(PagoRepository.class);
    final DetalleOrdenRepository detalles = mock(DetalleOrdenRepository.class);
    final ComprobanteRepository comprobantes = mock(ComprobanteRepository.class);
    final ComprobanteService service = new ComprobanteService(pagos, detalles, comprobantes, mock(AccesoService.class));
    final Cliente cliente = Cliente.builder().tipoDocumento(TipoDocumento.RUC).nroDocumento("20123456789").build();
    final Pago pago;
    DatosDePruebaComprobante() {
        var orden = OrdenAtencion.builder().idOrden(2).cliente(cliente)
                .vehiculo(Vehiculo.builder().placa("ABC123").build()).build();
        pago = Pago.builder().idPago(1).ordenAtencion(orden).estadoPago(EstadoPago.CONFIRMADO)
                .metodoPago(MetodoPago.builder().nombre("Efectivo").build()).monto(BigDecimal.TEN).build();
        when(pagos.findById(1)).thenReturn(Optional.of(pago));
        when(detalles.findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(2)).thenReturn(List.of(
                DetalleOrden.builder().servicio(Servicio.builder().nombre("Lavado").build())
                        .cantidad((short) 1).precioAplicado(BigDecimal.TEN).build()));
        doAnswer(inv -> {
            ((Comprobante) inv.getArgument(0)).prePersist();
            return inv.getArgument(0);
        }).when(comprobantes).saveAndFlush(any());
    }
}

class ComprobanteValidacionTest extends DatosDePruebaComprobante {
    @ParameterizedTest @NullAndEmptySource
    @ValueSource(strings = {"12345678", "abcdefghijk", "           ", "2012345678x", "２０１２３４５６７８９"})
    void facturaConTipoRucPeroNumeroInvalidoNoSeEmite(String documento) {
        cliente.setNroDocumento(documento);
        assertThrows(IllegalArgumentException.class, () -> service.emitirOConsultar(1, TipoComprobante.FACTURA));
        verify(comprobantes, never()).saveAndFlush(any());
        verify(pagos, never()).save(any());
    }

    @Test void facturaConDniAunqueTengaOnceDigitosSeRechazaEnServicioYVista() {
        cliente.setTipoDocumento(TipoDocumento.DNI);
        assertThrows(IllegalArgumentException.class, () -> service.vistaPrevia(1, TipoComprobante.FACTURA));
        assertThrows(IllegalArgumentException.class, () -> service.emitirOConsultar(1, TipoComprobante.FACTURA));
        verify(comprobantes, never()).saveAndFlush(any());
    }

    @ParameterizedTest @EnumSource(TipoDocumento.class)
    void boletaAdmiteDocumentosDelContrato(TipoDocumento tipo) {
        cliente.setTipoDocumento(tipo);
        cliente.setNroDocumento(switch (tipo) { case DNI -> "12345678"; case RUC -> "20123456789"; case CE -> "CE12345"; });
        assertTrue(service.emitirOConsultar(1, TipoComprobante.BOLETA).emitido());
    }

    @Test void facturaAdmiteRucNumericoSegunContratoActualSinConsultaSunat() {
        assertTrue(service.emitirOConsultar(1, TipoComprobante.FACTURA).emitido());
    }

    @Test void vistaPreviaSinTipoSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> service.vistaPrevia(1, null));
        verify(comprobantes, never()).saveAndFlush(any());
    }

    @Test void emisionConsultaDetallesUnaSolaVez() {
        service.emitirOConsultar(1, TipoComprobante.BOLETA);
        verify(detalles, times(1)).findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(2);
    }

    @Test void reexportacionConservaIdentidadFechaYNoInsertaNiModificaPago() {
        var fecha = LocalDateTime.of(2026, 1, 1, 12, 0);
        when(comprobantes.findByPago_IdPago(1)).thenReturn(Optional.of(Comprobante.builder()
                .tipo(TipoComprobante.BOLETA).serie("BI01").numero(1).fechaEmision(fecha)
                .montoTotal(new BigDecimal("10.00")).build()));
        for (int i = 0; i < 2; i++) {
            var datos = service.emitirOConsultar(1, TipoComprobante.BOLETA);
            assertEquals("BI01-00000001", datos.serieNumero());
            assertEquals(fecha, datos.fecha());
            assertEquals(0, BigDecimal.TEN.compareTo(datos.total()));
        }
        assertThrows(IllegalArgumentException.class, () -> service.emitirOConsultar(1, TipoComprobante.FACTURA));
        verify(comprobantes, never()).saveAndFlush(any());
        verify(pagos, never()).save(any());
    }

    @Test void reexportacionNoDebePresentarOtroImporteComoOriginal() {
        when(comprobantes.findByPago_IdPago(1)).thenReturn(Optional.of(Comprobante.builder()
                .tipo(TipoComprobante.BOLETA).serie("BI01").numero(1).montoTotal(new BigDecimal("20")).build()));
        assertThrows(IllegalArgumentException.class, () -> service.emitirOConsultar(1, TipoComprobante.BOLETA));
        verify(comprobantes, never()).saveAndFlush(any());
    }
}
