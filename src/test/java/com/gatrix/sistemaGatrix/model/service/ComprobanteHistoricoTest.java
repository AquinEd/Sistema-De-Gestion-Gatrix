package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.finanzas.export.ComprobanteWordExporter;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ComprobanteHistoricoTest extends DatosDePruebaComprobante {
    @Test void falloAlCodificarNoInsertaNiPublica(@TempDir Path carpeta) throws Exception {
        var destino = carpeta.resolve("original.docx");
        Files.writeString(destino, "anterior");
        cliente.setNombreRazon("x".repeat(65536));
        var coordinador = new ComprobanteExportacionService(service, new ComprobanteWordExporter());
        assertThrows(IllegalArgumentException.class, () -> coordinador.exportar(1, TipoComprobante.BOLETA, destino));
        verify(comprobantes, never()).saveAndFlush(any());
        assertEquals("anterior", Files.readString(destino));
    }

    @Test void lecturaYExportacionExigenFinanzasAntesDeConsultar() {
        var acceso = mock(AccesoService.class);
        doThrow(new AccesoDenegadoException("Acceso denegado")).when(acceso)
                .verificarAcceso(AccesoService.Modulo.FINANZAS);
        var restringido = new ComprobanteService(pagos, detalles, comprobantes, acceso);
        assertThrows(AccesoDenegadoException.class, () -> restringido.vistaPrevia(1, TipoComprobante.BOLETA));
        assertThrows(AccesoDenegadoException.class, () -> restringido.emitirOConsultar(1, TipoComprobante.BOLETA));
        verifyNoInteractions(pagos, detalles, comprobantes);
    }

    @Test void conservaNulosEscalasYOrdenAunqueCambienLosDetalles(@TempDir Path carpeta) throws Exception {
        var servicio = Servicio.builder().nombre("Pulido ágil").build();
        var primera = DetalleOrden.builder().servicio(servicio).cantidad((short) 2)
                .precioAplicado(new BigDecimal("1.250")).build();
        var segunda = DetalleOrden.builder().servicio(Servicio.builder().nombre("Última").build())
                .cantidad((short) 1).precioAplicado(new BigDecimal("7.50")).build();
        when(detalles.findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(2)).thenReturn(List.of(primera, segunda));
        var original = service.emitirOConsultar(1, TipoComprobante.FACTURA);
        var captor = ArgumentCaptor.forClass(Comprobante.class);
        verify(comprobantes).saveAndFlush(captor.capture());
        var fila = captor.getValue();
        var bytes = fila.getInstantanea();
        var word = new ComprobanteWordExporter();
        Path primero = carpeta.resolve("primera.docx");
        word.guardar(primero, original);
        when(comprobantes.findByPago_IdPago(1)).thenReturn(Optional.of(fila));
        cliente.setTipoDocumento(TipoDocumento.DNI);
        pago.getMetodoPago().setNombre("Otro");
        cliente.setNroDocumento("87654321");
        servicio.setPrecioBase(new BigDecimal("99.99"));
        primera.setPrecioAplicado(BigDecimal.ONE);
        primera.setCantidad((short) 4);
        clearInvocations(detalles, pagos);
        assertEquals(original, service.vistaPrevia(1, TipoComprobante.BOLETA));
        assertEquals(original, service.emitirOConsultar(1, TipoComprobante.FACTURA));
        var copia = carpeta.resolve("copia.docx");
        new ComprobanteExportacionService(service, word).exportar(1, original.tipo(), copia);
        assertEquals(textoWord(primero), textoWord(copia));
        assertArrayEquals(bytes, fila.getInstantanea());
        verifyNoInteractions(detalles, pagos);
        verify(comprobantes).saveAndFlush(any());
    }

    private String textoWord(Path path) throws Exception {
        try (var in = Files.newInputStream(path);
             var documento = new XWPFDocument(in);
             var lector = new XWPFWordExtractor(documento)) {
            return lector.getText();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"legado", "truncado", "incompleto", "corrupto", "version", "cabecera"})
    void historicoInvalidoBloqueaVistaYEmision(String fallo) throws Exception {
        var original = service.emitirOConsultar(1, TipoComprobante.BOLETA);
        var bytes = InstantaneaComprobante.escribir(original);
        switch (fallo) {
            case "legado" -> bytes = null;
            case "truncado" -> bytes = Arrays.copyOf(bytes, 12);
            case "corrupto" -> bytes[8] ^= 1;
            case "version", "incompleto" -> {
                if (fallo.equals("version")) ByteBuffer.wrap(bytes).putInt(2);
                else bytes = Arrays.copyOf(bytes, bytes.length - 1);
                var huella = MessageDigest.getInstance("SHA-256").digest(Arrays.copyOf(bytes, bytes.length - 32));
                System.arraycopy(huella, 0, bytes, bytes.length - 32, 32);
            }
        }
        var fila = Comprobante.builder().idComprobante(9).pago(pago).numero(1).serie("BI01")
                .fechaEmision(original.fecha()).tipo(original.tipo()).instantanea(bytes)
                .montoTotal(fallo.equals("cabecera") ? BigDecimal.ONE : original.total()).build();
        when(comprobantes.findByPago_IdPago(1)).thenReturn(Optional.of(fila));
        clearInvocations(comprobantes, detalles, pagos);
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> service.vistaPrevia(1, original.tipo())).getMessage().contains("Conserva el documento original"));
        assertThrows(IllegalArgumentException.class, () -> service.emitirOConsultar(1, original.tipo()));
        verify(comprobantes, never()).saveAndFlush(any());
        verifyNoInteractions(detalles, pagos);
    }

    @ParameterizedTest
    @ValueSource(strings = {"cliente", "vehiculo", "servicio", "referencia"})
    void conservaEmisionConIgualImporte(String cambio) {
        cliente.setNombreRazon("Cliente A");
        var original = service.emitirOConsultar(1, TipoComprobante.FACTURA);
        var captor = ArgumentCaptor.forClass(Comprobante.class);
        verify(comprobantes).saveAndFlush(captor.capture());
        when(comprobantes.findByPago_IdPago(1)).thenReturn(Optional.of(captor.getValue()));
        switch (cambio) {
            case "cliente" -> cliente.setNombreRazon("Cliente B");
            case "vehiculo" -> {
                var vehiculo = pago.getOrdenAtencion().getVehiculo();
                vehiculo.setMarca("Otra");
                vehiculo.setModelo("Otro");
                vehiculo.setPlaca("DEF456");
            }
            case "servicio" -> detalles.findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(2)
                    .getFirst().getServicio().setNombre("Renombrado");
            case "referencia" -> pago.setNroOperacion("Referencia nueva");
        }
        assertEquals(original, service.emitirOConsultar(1, TipoComprobante.FACTURA));
        assertEquals(original, service.vistaPrevia(1, TipoComprobante.BOLETA));
    }
}
