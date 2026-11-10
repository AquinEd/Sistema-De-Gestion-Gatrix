package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.finanzas.export.ComprobanteWordExporter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.nio.file.Path;

@Service
@RequiredArgsConstructor
public class ComprobanteExportacionService {
    private final ComprobanteService comprobanteService;
    private final ComprobanteWordExporter wordExporter;

    @Transactional(rollbackFor = Exception.class)
    public DatosComprobante exportar(Integer idPago, TipoComprobante tipo, Path destino) throws IOException {
        // La escritura falla antes del commit y provoca rollback. El movimiento atómico del
        // archivo NO participa en PostgreSQL: un fallo de commit posterior requiere revisión.
        // No borrar ni restaurar aquí el destino: podría ser un documento previo del usuario
        // y el resultado de un commit con conexión perdida puede ser desconocido.
        DatosComprobante datos = comprobanteService.emitirOConsultar(idPago, tipo);
        wordExporter.guardar(destino, datos);
        return datos;
    }
}
