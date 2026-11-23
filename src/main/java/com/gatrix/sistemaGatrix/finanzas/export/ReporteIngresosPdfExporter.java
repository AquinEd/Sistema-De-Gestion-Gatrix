package com.gatrix.sistemaGatrix.finanzas.export;

import com.gatrix.sistemaGatrix.finanzas.reportes.ReporteIngresos;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;
import java.nio.file.Path;
import java.io.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Component
public class ReporteIngresosPdfExporter {
    private static final DateTimeFormatter FECHA=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static String moneda(BigDecimal valor) { return String.format(Locale.US,"S/ %,.2f",valor); }

    public void escribir(Path destino,ReporteIngresos d) throws IOException {
        try(var doc=new PDDocument();var recurso=PDDocument.class.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")) {
            if(recurso==null)throw new IOException("No está disponible la fuente del reporte.");
            var fuente=PDType0Font.load(doc,recurso,true);
            try(var pagina=new Paginas(doc,fuente,d)) {
                pagina.linea("Reporte de ingresos confirmados",18);
                pagina.linea("Gatrix Carwash - Control interno",11);
                pagina.linea("Período: "+d.periodo().etiqueta(),11);
                pagina.linea("Generado: "+FECHA.format(d.generado())+" (America/Lima)",10);
                pagina.linea("Moneda: PEN - Soles (S/)",10);
                pagina.linea("Pagos confirmados: "+d.cantidad(),12);
                pagina.linea("TOTAL INGRESOS: "+moneda(d.total()),15);
                pagina.linea("Desglose por método de pago",12);
                for(var m:d.metodos()) pagina.fila(new String[]{m.nombre(),Integer.toString(m.cantidad()),moneda(m.total())},new float[]{320,70,125});
                pagina.linea("Detalle de ingresos",12);
                if(d.pagos().isEmpty())pagina.linea("Sin ingresos confirmados en el período.",11);
                else {
                    pagina.detalle=true;pagina.cabeceraDetalle();
                    for(var p:d.pagos())pagina.fila(new String[]{p.idPago().toString(),p.idOrden().toString(),FECHA.format(p.fecha()),p.metodo(),moneda(p.monto()),p.operacion()},Paginas.ANCHOS);
                    pagina.detalle=false;
                    pagina.linea("TOTAL INGRESOS: "+moneda(d.total()),12);
                }
            }
            doc.getDocumentInformation().setTitle("Gatrix - Reporte de ingresos confirmados");
            doc.save(destino.toFile());
        }
    }

    private static final class Paginas implements AutoCloseable {
        static final float[] ANCHOS={36,42,105,125,86,121};
        final PDDocument doc;final PDType0Font font;final ReporteIngresos datos;
        PDPageContentStream out;float y;boolean detalle;
        Paginas(PDDocument doc,PDType0Font font,ReporteIngresos datos)throws IOException {this.doc=doc;this.font=font;this.datos=datos;nueva();}
        void nueva() throws IOException {
            if(out!=null)out.close();
            var p=new PDPage(PDRectangle.A4);doc.addPage(p);out=new PDPageContentStream(doc,p);y=770;
            texto("GATRIX",40,805,15);
            texto("Ingresos confirmados | "+datos.periodo().etiqueta(),150,805,9);
            texto("Control interno - Página "+doc.getNumberOfPages(),40,25,9);
            if(detalle)cabeceraDetalle();
        }
        void texto(String s,float x,float yy,int size)throws IOException {
            out.beginText();out.setFont(font,size);out.newLineAtOffset(x,yy);out.showText(s);out.endText();
        }
        String seguro(String valor) throws IOException {
            if(valor==null)return "";
            var limpio=new StringBuilder();
            for(int cp:valor.codePoints().toArray()) {
                if(Character.isISOControl(cp)){limpio.append(' ');continue;}
                var letra=new String(Character.toChars(cp));
                try{font.encode(letra);limpio.append(letra);}catch(IllegalArgumentException e){limpio.append('?');}
            }
            return limpio.toString();
        }
        List<String> envolver(String valor,float ancho,int size)throws IOException {
            var lineas=new ArrayList<String>();var actual=new StringBuilder();
            for(int cp:seguro(valor).codePoints().toArray()) {
                var letra=new String(Character.toChars(cp));
                if(!actual.isEmpty()&&font.getStringWidth(actual.toString()+letra)*size/1000>ancho){lineas.add(actual.toString());actual.setLength(0);}
                actual.append(letra);
            }
            lineas.add(actual.toString());return lineas;
        }
        void linea(String s,int size)throws IOException {
            for(var parte:envolver(s,515,size)) {
                if(y-size-12<48)nueva();
                texto(parte,40,y,size);y-=size+10;
            }
        }
        void cabeceraDetalle()throws IOException {
            if(y<80){nueva();return;}
            out.setNonStrokingColor(new java.awt.Color(225,233,243));out.addRect(40,y-9,515,25);out.fill();out.setNonStrokingColor(java.awt.Color.BLACK);
            String[] cab={"Pago","Orden","Fecha de pago","Método","Importe","Operación"};float x=40;
            for(int i=0;i<cab.length;i++){texto(cab[i],x+3,y,9);x+=ANCHOS[i];}y-=28;
        }
        void fila(String[] valores,float[] anchos)throws IOException {
            var columnas=new ArrayList<List<String>>();int max=1;
            for(int i=0;i<valores.length;i++){var partes=envolver(valores[i],anchos[i]-8,9);columnas.add(partes);max=Math.max(max,partes.size());}
            float alto=max*13+10;
            if(y-alto<48)nueva();
            float x=40;
            for(int i=0;i<valores.length;i++) {
                int linea=0;for(var parte:columnas.get(i))texto(parte,x+3,y-linea++*13,9);
                x+=anchos[i];
            }
            y-=alto;out.setStrokingColor(new java.awt.Color(220,225,232));out.moveTo(40,y+12);out.lineTo(555,y+12);out.stroke();
        }
        public void close()throws IOException {if(out!=null)out.close();}
    }
}
