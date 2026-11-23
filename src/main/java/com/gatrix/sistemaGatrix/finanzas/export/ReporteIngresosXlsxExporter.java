package com.gatrix.sistemaGatrix.finanzas.export;

import com.gatrix.sistemaGatrix.finanzas.reportes.ReporteIngresos;
import com.gatrix.sistemaGatrix.util.export.EstilosXlsx;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.springframework.stereotype.Component;
import java.nio.file.*;
import java.io.IOException;

@Component
public class ReporteIngresosXlsxExporter {
    public void escribir(Path destino, ReporteIngresos d) throws IOException {
        try(var w=new XSSFWorkbook()) {
            var s=w.createSheet("Ingresos"); var encabezado=EstilosXlsx.encabezado(w);
            var moneda=w.createCellStyle(); moneda.setDataFormat(w.createDataFormat().getFormat("\"S/ \"#,##0.00"));
            var fecha=w.createCellStyle();fecha.setDataFormat(w.createDataFormat().getFormat("dd/mm/yyyy hh:mm"));
            EstilosXlsx.cabecera(s,0,encabezado,"GATRIX - Reporte de ingresos confirmados");
            s.addMergedRegion(new CellRangeAddress(0,0,0,5));
            EstilosXlsx.texto(s.createRow(1),0,"Período: "+d.periodo().etiqueta());
            var generado=s.createRow(2);EstilosXlsx.texto(generado,0,"Generado (America/Lima)");
            generado.createCell(1).setCellValue(d.generado());generado.getCell(1).setCellStyle(fecha);
            var cant=s.createRow(4);EstilosXlsx.texto(cant,0,"Pagos confirmados");cant.createCell(1).setCellValue(d.cantidad());
            var total=s.createRow(5);EstilosXlsx.texto(total,0,"Total ingresos PEN");EstilosXlsx.importe(total,1,d.total(),moneda);
            EstilosXlsx.cabecera(s,7,encabezado,"Método de pago","Cantidad","Total PEN");
            int fila=8;
            for(var m:d.metodos()) {
                var r=s.createRow(fila++);EstilosXlsx.texto(r,0,m.nombre());r.createCell(1).setCellValue(m.cantidad());
                EstilosXlsx.importe(r,2,m.total(),moneda);
            }
            if(d.pagos().isEmpty()) EstilosXlsx.texto(s.createRow(fila++),0,"Sin ingresos confirmados en el período.");
            fila++;
            int inicio=fila;
            EstilosXlsx.cabecera(s,fila++,encabezado,"Pago","Orden","Fecha de pago","Método de pago","Importe PEN","Operación");
            for(var p:d.pagos()) {
                var r=s.createRow(fila++);r.createCell(0).setCellValue(p.idPago());r.createCell(1).setCellValue(p.idOrden());
                r.createCell(2).setCellValue(p.fecha());r.getCell(2).setCellStyle(fecha);
                EstilosXlsx.texto(r,3,p.metodo());EstilosXlsx.importe(r,4,p.monto(),moneda);EstilosXlsx.texto(r,5,p.operacion());
            }
            var pie=s.createRow(fila);EstilosXlsx.texto(pie,3,"TOTAL PEN");EstilosXlsx.importe(pie,4,d.total(),moneda);
            // El resumen y el detalle se desplazan juntos; no congelar las filas anteriores.
            if(!d.pagos().isEmpty())s.setAutoFilter(new CellRangeAddress(inicio,fila-1,0,5));
            int[] anchos={44,25,25,28,22,35};for(int i=0;i<anchos.length;i++)s.setColumnWidth(i,anchos[i]*256);
            s.setFitToPage(true);s.getPrintSetup().setLandscape(true);s.getPrintSetup().setFitWidth((short)1);s.getPrintSetup().setFitHeight((short)0);
            try(var out=Files.newOutputStream(destino)){w.write(out);}
        }
    }
}
