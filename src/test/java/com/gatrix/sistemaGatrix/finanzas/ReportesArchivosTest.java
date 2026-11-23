package com.gatrix.sistemaGatrix.finanzas;

import com.gatrix.sistemaGatrix.finanzas.export.*;
import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.empleados.export.EmpleadosXlsx;
import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import com.gatrix.sistemaGatrix.util.export.PublicadorArchivo;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.io.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ReportesArchivosTest {
    @TempDir Path dir;
    static ReporteIngresos ejemplo(int n) {
        return new ReporteIngresos(LocalDateTime.of(2026,12,31,22,0),PeriodoReporte.diario(LocalDate.of(2026,12,31)),
                java.util.stream.IntStream.range(0,n).mapToObj(i->ReporteIngresosTest.linea(i,"Tarjeta débito Ñ", "0.10")).toList());
    }

    @Test void xlsxYPdfReabiertosConservanTotalesExactosYUnicode() throws Exception {
        var r=ejemplo(3); var x=dir.resolve("ingresos.xlsx"); var p=dir.resolve("ingresos.pdf");
        new ReporteIngresosXlsxExporter().escribir(x,r);
        new ReporteIngresosPdfExporter().escribir(p,r);
        try(var w=new XSSFWorkbook(Files.newInputStream(x)); var pdf=Loader.loadPDF(p.toFile())) {
            var s=w.getSheet("Ingresos");
            assertEquals(r.total().doubleValue(),s.getRow(5).getCell(1).getNumericCellValue());
            assertEquals(CellType.NUMERIC,s.getRow(5).getCell(1).getCellType());
            var text=new PDFTextStripper().getText(pdf);
            for(var esperado:List.of("GATRIX","S/ 0.30","Tarjeta débito Ñ","ÓP-ñ","31/12/2026")) assertTrue(text.contains(esperado),esperado);
        }
    }

    @Test void vacioYMultipaginaConCabeceraYUltimoPago() throws Exception {
        var evidencia=Path.of("target/8-1/documentos"); Files.createDirectories(evidencia);
        for(int n:List.of(0,180)) {
            var r=ejemplo(n); var p=evidencia.resolve("ingresos-"+n+".pdf");
            new ReporteIngresosPdfExporter().escribir(p,r);
            new ReporteIngresosXlsxExporter().escribir(evidencia.resolve("ingresos-"+n+".xlsx"),r);
            try(var pdf=Loader.loadPDF(p.toFile())) {
                var text=new PDFTextStripper().getText(pdf);
                assertTrue(text.contains(n==0?"Sin ingresos confirmados":"ÓP-ñ179"));
                if(n==0) assertEquals(1,pdf.getNumberOfPages());
                if(n>0) assertTrue(pdf.getNumberOfPages()>1);
                var render=new PDFRenderer(pdf);
                for(int page:new java.util.TreeSet<>(List.of(0,pdf.getNumberOfPages()-1))) {
                    var imagen=render.renderImageWithDPI(page,100);
                    javax.imageio.ImageIO.write(imagen,"png",evidencia.resolve("pdf-"+n+"-"+page+".png").toFile());
                    int pixeles=0;
                    for(int y=25;y<60;y++)for(int x=45;x<160;x++)
                        if((imagen.getRGB(x,y)&0xffffff)<0x777777)pixeles++;
                    assertTrue(pixeles>20,"Cabecera GATRIX visible en página "+page);
                }
            }
        }
    }

    @Test void empleadosColumnasOrdenIdentificadoresYFormulasComoTexto() throws Exception {
        var empleados=new ArrayList<EmpleadoVista>();
        for(String nombre:List.of("=1+1","+1","-1","@SUM(1)","Ángela ñ"))
            empleados.add(new EmpleadoVista(empleados.size()+1,"00123456",nombre,"Muñoz",Cargo.RECEPCIONISTA,true,null,false,null));
        var p=dir.resolve("empleados.xlsx"); new EmpleadosXlsx().escribir(p,empleados);
        Files.createDirectories(Path.of("target/8-1/documentos"));
        Files.copy(p,Path.of("target/8-1/documentos/empleados.xlsx"),StandardCopyOption.REPLACE_EXISTING);
        try(var w=new XSSFWorkbook(Files.newInputStream(p))) {
            var s=w.getSheetAt(0);
            assertEquals(8,s.getRow(0).getLastCellNum()); assertEquals(5,s.getLastRowNum());
            assertEquals(List.of("Código","DNI","Nombres","Apellidos","Cargo","Estado","Usuario","Estado cuenta"),
                    java.util.stream.IntStream.range(0,8).mapToObj(i->s.getRow(0).getCell(i).getStringCellValue()).toList());
            for(int i=1;i<=5;i++) {
                assertEquals("00123456",s.getRow(i).getCell(1).getStringCellValue());
                assertEquals(empleados.get(i-1).nombres(),s.getRow(i).getCell(2).getStringCellValue());
                for(var c:s.getRow(i)) assertEquals(CellType.STRING,c.getCellType());
            }
        }
        new EmpleadosXlsx().escribir(dir.resolve("vacio.xlsx"),List.of());
    }

    @Test void publicacionConservaArchivoAnteFalloYCancelaSinTemporal() throws Exception {
        var p=dir.resolve("ajeno.xlsx"); Files.writeString(p,"original");
        assertThrows(FileAlreadyExistsException.class,()->PublicadorArchivo.publicar(p,false,t->Files.writeString(t,"nuevo"),()->{}));
        assertThrows(IOException.class,()->PublicadorArchivo.publicar(p,true,t->{Files.writeString(t,"parcial");throw new IOException("sintético");},()->{}));
        assertEquals("original",Files.readString(p));
        assertThrows(java.util.concurrent.CancellationException.class,()->PublicadorArchivo.publicar(p,true,t->Files.writeString(t,"nuevo"),()->{throw new java.util.concurrent.CancellationException();}));
        assertEquals("original",Files.readString(p));
        PublicadorArchivo.publicar(null,false,t->fail(),()->fail());
        assertThrows(IOException.class,()->PublicadorArchivo.publicar(dir.resolve("inexistente/a.xlsx"),false,t->fail(),()->{}));
        try(var files=Files.list(dir)) {assertEquals(1,files.count());}
        PublicadorArchivo.publicar(p,true,t->Files.writeString(t,"completo"),()->{});
        assertEquals("completo",Files.readString(p));
    }

    @Test void destinoAparecidoMientrasSeGeneraNoSeSobrescribe() throws Exception {
        var p=dir.resolve("competidor.xlsx");
        assertThrows(FileAlreadyExistsException.class,()->PublicadorArchivo.publicar(p,false,t->{
            Files.writeString(t,"exportado");Files.writeString(p,"ajeno");
        },()->{}));
        assertEquals("ajeno",Files.readString(p));
        try(var files=Files.list(dir)){assertEquals(1,files.count());}
    }

    @Test void permisoDenegadoSimuladoLimpiaTemporalYConservaDestino() throws Exception {
        var p=dir.resolve("denegado.xlsx");Files.writeString(p,"previo");
        assertThrows(AccessDeniedException.class,()->PublicadorArchivo.publicar(p,true,t->{throw new AccessDeniedException("sintético");},()->{}));
        assertEquals("previo",Files.readString(p));
        try(var files=Files.list(dir)){assertEquals(1,files.count());}
    }

    @Test @org.junit.jupiter.api.condition.EnabledOnOs(org.junit.jupiter.api.condition.OS.WINDOWS)
    void archivoBloqueadoRealNoSeReemplazaNiDejaParciales() throws Exception {
        var p=dir.resolve("bloqueado.xlsx");Files.writeString(p,"previo");
        try(var canal=java.nio.channels.FileChannel.open(p,StandardOpenOption.READ,com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE)) {
            assertThrows(IOException.class,()->PublicadorArchivo.publicar(p,true,t->Files.writeString(t,"nuevo"),()->{}));
            assertEquals("previo",Files.readString(p));
        }
        try(var files=Files.list(dir)){assertEquals(1,files.count());}
    }
}
