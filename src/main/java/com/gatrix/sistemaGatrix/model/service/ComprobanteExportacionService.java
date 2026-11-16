package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.finanzas.export.ComprobanteWordExporter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.nio.file.Path;

@Service
@RequiredArgsConstructor
public class ComprobanteExportacionService {
    private final ComprobanteService comprobanteService;
    private final ComprobanteWordExporter wordExporter;

    @Transactional(propagation = Propagation.NEVER)
    public DatosComprobante exportar(Integer idPago, TipoComprobante tipo, Path destino) throws IOException {
        // Sin transacción exterior, el proxy REQUIRED de emisión confirma antes de retornar.
        DatosComprobante datos = comprobanteService.emitirOConsultar(idPago, tipo);
        try {
            wordExporter.guardar(destino, datos);
        } catch (RuntimeException e) {
            throw new IOException("Falló la publicación del Word.", e);
        }
        return datos;
    }
}
