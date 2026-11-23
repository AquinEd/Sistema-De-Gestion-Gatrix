package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.finanzas.export.*;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.export.PublicadorArchivo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.nio.file.Path;
import java.io.IOException;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

@Service
@RequiredArgsConstructor
public class ReporteExportacionService {
    public enum Formato { PDF, XLSX }
    private final ReporteIngresosService reportes;
    private final ReporteIngresosPdfExporter pdf;
    private final ReporteIngresosXlsxExporter xlsx;
    private final AccesoService acceso;
    private final SesionManager sesion;

    @Transactional(propagation=Propagation.NEVER)
    public void exportar(PeriodoReporte periodo,Formato formato,Path destino,boolean reemplazar,
                         Usuario actor,BooleanSupplier vistaVigente) throws IOException {
        if(destino==null)return;
        Runnable validar=()->{
            if(actor==null||sesion.getUsuarioActual()!=actor)
                throw new AccesoDenegadoException("La sesión de la exportación cambió.");
            acceso.verificarAcceso(AccesoService.Modulo.FINANZAS);
            if(!vistaVigente.getAsBoolean())throw new CancellationException("La vista se cerró.");
        };
        validar.run();
        if(formato==null)throw new IllegalArgumentException("Selecciona el formato.");
        var datos=reportes.consultar(periodo); // La consulta termina antes de escribir documentos.
        PublicadorArchivo.publicar(destino,reemplazar,
                temporal->{if(formato==Formato.PDF)pdf.escribir(temporal,datos);else xlsx.escribir(temporal,datos);},validar);
    }
}
