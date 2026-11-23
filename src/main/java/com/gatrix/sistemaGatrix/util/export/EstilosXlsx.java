package com.gatrix.sistemaGatrix.util.export;

import org.apache.poi.ss.usermodel.*;
import java.math.BigDecimal;
import java.io.IOException;

/** Estilos de los dos documentos XLSX de Gatrix. */
public final class EstilosXlsx {
    private EstilosXlsx() { }
    public static CellStyle encabezado(Workbook w) {
        var s=w.createCellStyle(); var f=w.createFont(); f.setBold(true); f.setColor(IndexedColors.WHITE.getIndex());
        s.setFont(f); s.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        s.setFillPattern(FillPatternType.SOLID_FOREGROUND); s.setWrapText(true); return s;
    }
    public static void texto(Row r,int c,String texto) { r.createCell(c,CellType.STRING).setCellValue(texto==null?"":texto); }
    public static void cabecera(Sheet s,int fila,CellStyle estilo,String... columnas) {
        var r=s.createRow(fila); r.setHeightInPoints(28);
        for(int i=0;i<columnas.length;i++) { texto(r,i,columnas[i]);r.getCell(i).setCellStyle(estilo); }
    }
    public static void importe(Row r,int c,BigDecimal valor,CellStyle estilo) throws IOException {
        // Excel almacena IEEE-754 y conserva 15 cifras significativas. Rechazar pérdida de céntimos.
        if (valor.setScale(2).unscaledValue().abs().toString().length()>15
                || BigDecimal.valueOf(valor.doubleValue()).setScale(2,java.math.RoundingMode.HALF_UP).compareTo(valor)!=0)
            throw new IOException("El importe supera la precisión monetaria de Excel.");
        var celda=r.createCell(c,CellType.NUMERIC);celda.setCellValue(valor.doubleValue());celda.setCellStyle(estilo);
    }
}
