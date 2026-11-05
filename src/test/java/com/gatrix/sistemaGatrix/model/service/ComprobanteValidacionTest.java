package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ComprobanteValidacionTest {
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"12345678", "abcdefghijk", "           "})
    void facturaConTipoRucPeroNumeroInvalidoNoSeEmite(String documento) {
        var pagos = mock(PagoRepository.class);
        var detalles = mock(DetalleOrdenRepository.class);
        var comprobantes = mock(ComprobanteRepository.class);
        var service = new ComprobanteService(pagos, detalles, comprobantes, mock(AccesoService.class));
        var cliente = Cliente.builder().tipoDocumento(TipoDocumento.RUC).nroDocumento(documento).build();
        var orden = OrdenAtencion.builder().idOrden(2).cliente(cliente)
                .vehiculo(Vehiculo.builder().placa("ABC123").build()).build();
        var pago = Pago.builder().idPago(1).ordenAtencion(orden).estadoPago(EstadoPago.CONFIRMADO)
                .metodoPago(MetodoPago.builder().nombre("Efectivo").build()).monto(BigDecimal.TEN).build();
        when(pagos.findById(1)).thenReturn(Optional.of(pago));
        when(detalles.findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(2)).thenReturn(List.of(
                DetalleOrden.builder().servicio(Servicio.builder().nombre("Lavado").build())
                        .cantidad((short) 1).precioAplicado(BigDecimal.TEN).build()));
        assertThrows(IllegalArgumentException.class, () -> service.emitirOConsultar(1, TipoComprobante.FACTURA));
        verify(comprobantes, never()).saveAndFlush(any());
        verify(pagos, never()).save(any());
    }
}
