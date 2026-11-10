package com.gatrix.sistemaGatrix.finanzas.export;

import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.ServicioLinea;
import org.apache.poi.xwpf.usermodel.*;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.util.Units;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
public class ComprobanteWordExporter {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int ANCHO = 9638; // A4 menos dos márgenes de 20 mm, en twips.
    private static final String LEYENDA = "DOCUMENTO DE CONTROL INTERNO — NO CONSTITUYE UN COMPROBANTE DE PAGO ELECTRÓNICO EMITIDO ANTE SUNAT.";

    public void guardar(Path destino, DatosComprobante d) throws IOException {
        Path absoluto = destino.toAbsolutePath();
        Path temporal = Files.createTempFile(absoluto.getParent(), ".gatrix-", ".docx.tmp");
        try {
            escribirTemporal(temporal, d);
            // Publicar después de escribir Y cerrar POI y el stream correctamente.
            // Sin fallback no atómico: un fallo conserva el destino previo.
            Files.move(temporal, absoluto,
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException | Error fallo) {
            try {
                Files.deleteIfExists(temporal);
            } catch (IOException | RuntimeException limpieza) {
                fallo.addSuppressed(limpieza);
            }
            throw fallo;
        }
    }

    private void escribirTemporal(Path temporal, DatosComprobante d) throws IOException {
        try (XWPFDocument documento = new XWPFDocument()) {
            configurarPagina(documento);
            encabezado(documento, d);
            titulo(documento, "CLIENTE Y ATENCIÓN");
            dato(documento, "Cliente", d.cliente());
            dato(documento, "Documento", d.documentoCliente());
            dato(documento, "Vehículo", d.vehiculo());
            dato(documento, "Placa", d.placa());
            if (d.idOrden() != null) dato(documento, "Atención", "Orden #" + d.idOrden());

            titulo(documento, "DETALLE DE SERVICIOS");
            XWPFTable tabla = tabla(documento, 1, 850, 4788, 2000, 2000);
            XWPFTableRow cabecera = tabla.getRow(0);
            cabecera.setRepeatHeader(true);
            cabecera.setCantSplitRow(true);
            String[] columnas = {"Cantidad", "Descripción del servicio", "Precio unitario", "Importe"};
            for (int i = 0; i < columnas.length; i++) {
                celda(cabecera.getCell(i), columnas[i], true,
                        i == 0 ? ParagraphAlignment.CENTER : i > 1 ? ParagraphAlignment.RIGHT : ParagraphAlignment.LEFT);
                cabecera.getCell(i).setColor("E8EDF2");
            }
            for (ServicioLinea servicio : d.servicios()) {
                var fila = tabla.createRow();
                fila.setCantSplitRow(true);
                celda(fila.getCell(0), String.valueOf(servicio.cantidad()), false, ParagraphAlignment.CENTER);
                celda(fila.getCell(1), servicio.nombre(), false, ParagraphAlignment.LEFT);
                celda(fila.getCell(2), moneda(servicio.precioUnitario()), false, ParagraphAlignment.RIGHT);
                celda(fila.getCell(3), moneda(servicio.total()), false, ParagraphAlignment.RIGHT);
            }
            titulo(documento, "RESUMEN DE LA OPERACIÓN");
            // Importes recibidos del servicio: el exportador no realiza cálculos fiscales.
            XWPFTable resumen = tabla(documento, 3, 7638, 2000);
            resumen(resumen.getRow(0), "Valor de venta (sin IGV)", d.subtotal(), false);
            resumen(resumen.getRow(1), "IGV (18% incluido)", d.igv(), false);
            resumen(resumen.getRow(2), "TOTAL PAGADO · SOLES (S/)", d.total(), true);
            dato(documento, "Método de pago", d.metodo());
            dato(documento, "Operación interna", d.numeroOperacion());
            dato(documento, "Referencia del medio de pago", d.referenciaBancaria());

            XWPFParagraph pie = documento.createFooter(HeaderFooterType.DEFAULT).createParagraph();
            pie.setAlignment(ParagraphAlignment.CENTER);
            pie.setSpacingBefore(100);
            texto(pie, LEYENDA, true, 8);
            try (OutputStream salida = Files.newOutputStream(temporal)) {
                documento.write(salida);
            }
        }
    }

    private static void configurarPagina(XWPFDocument documento) {
        var cuerpo = documento.getDocument().getBody();
        var seccion = cuerpo.isSetSectPr() ? cuerpo.getSectPr() : cuerpo.addNewSectPr();
        var pagina = seccion.addNewPgSz();
        pagina.setW(java.math.BigInteger.valueOf(11906));
        pagina.setH(java.math.BigInteger.valueOf(16838));
        var margen = seccion.addNewPgMar();
        margen.setTop(java.math.BigInteger.valueOf(1134));
        margen.setBottom(java.math.BigInteger.valueOf(1418));
        margen.setLeft(java.math.BigInteger.valueOf(1134));
        margen.setRight(java.math.BigInteger.valueOf(1134));
        margen.setFooter(java.math.BigInteger.valueOf(567));
    }

    private static void encabezado(XWPFDocument documento, DatosComprobante d) throws IOException {
        XWPFParagraph marca = documento.createParagraph();
        marca.setSpacingAfter(80);
        marca.setKeepNext(true);
        try (InputStream logo = ComprobanteWordExporter.class.getResourceAsStream("/images/negocio/logo.jpeg")) {
            if (logo != null) {
                marca.createRun().addPicture(logo, XWPFDocument.PICTURE_TYPE_JPEG, "Gatrix",
                        Units.toEMU(40), Units.toEMU(40));
            }
        } catch (InvalidFormatException e) {
            throw new IOException("No se pudo incorporar el logo de Gatrix.", e);
        }
        texto(marca, "  GATRIX", true, 22);
        XWPFParagraph tipo = documento.createParagraph();
        tipo.setAlignment(ParagraphAlignment.RIGHT);
        tipo.setKeepNext(true);
        texto(tipo, d.tipo().name() + " INTERNA", true, 18);
        dato(documento, "Identificador interno", d.serieNumero());
        dato(documento, d.emitido() ? "Fecha de emisión" : "Fecha del pago (vista previa)",
                d.fecha() == null ? null : d.fecha().format(FECHA));
    }

    private static void titulo(XWPFDocument documento, String titulo) {
        var p = documento.createParagraph();
        p.setSpacingBefore(220);
        p.setSpacingAfter(100);
        p.setKeepNext(true);
        texto(p, titulo, true, 10);
    }

    private static void dato(XWPFDocument documento, String etiqueta, String valor) {
        if (valor == null || valor.isBlank()) return;
        var p = documento.createParagraph();
        p.setSpacingAfter(60);
        texto(p, etiqueta + ": ", true, 10);
        texto(p, valor, false, 10);
    }

    private static XWPFTable tabla(XWPFDocument documento, int filas, int... anchos) {
        XWPFTable tabla = documento.createTable(filas, anchos.length);
        tabla.setWidth(ANCHO);
        tabla.setCellMargins(90, 100, 90, 100);
        tabla.setTopBorder(XWPFTable.XWPFBorderType.SINGLE, 4, 0, "CED6DF");
        tabla.setBottomBorder(XWPFTable.XWPFBorderType.SINGLE, 4, 0, "CED6DF");
        tabla.setLeftBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "FFFFFF");
        tabla.setRightBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "FFFFFF");
        tabla.setInsideHBorder(XWPFTable.XWPFBorderType.SINGLE, 4, 0, "E2E7EC");
        tabla.setInsideVBorder(XWPFTable.XWPFBorderType.NONE, 0, 0, "FFFFFF");
        tabla.getCTTbl().getTblPr().addNewTblLayout().setType(STTblLayoutType.FIXED);
        CTTblGrid grid = CTTblGrid.Factory.newInstance();
        for (int ancho : anchos) grid.addNewGridCol().setW(java.math.BigInteger.valueOf(ancho));
        tabla.getCTTbl().setTblGrid(grid);
        for (int f = 0; f < filas; f++) {
            for (int c = 0; c < anchos.length; c++) tabla.getRow(f).getCell(c).setWidth(String.valueOf(anchos[c]));
        }
        return tabla;
    }

    private static void resumen(XWPFTableRow fila, String etiqueta, BigDecimal importe, boolean total) {
        fila.setCantSplitRow(true);
        // Mantener los tres importes juntos al cambiar de página.
        for (int c = 0; c < 2; c++) {
            if (total) fila.getCell(c).setColor("E8EDF2");
            fila.getCell(c).getParagraphs().getFirst().setSpacingAfter(0);
            fila.getCell(c).getParagraphs().getFirst().setKeepNext(!total);
        }
        celda(fila.getCell(0), etiqueta, total, ParagraphAlignment.RIGHT);
        celda(fila.getCell(1), moneda(importe), total, ParagraphAlignment.RIGHT);
    }

    private static void celda(XWPFTableCell celda, String valor, boolean negrita, ParagraphAlignment alineacion) {
        celda.setVerticalAlignment(XWPFTableCell.XWPFVertAlign.CENTER);
        var p = celda.getParagraphs().getFirst();
        p.setAlignment(alineacion);
        p.setSpacingAfter(0);
        p.setSpacingBefore(0);
        texto(p, valor, negrita, 10);
    }

    private static void texto(XWPFParagraph p, String valor, boolean negrita, int tamano) {
        var run = p.createRun();
        run.setFontFamily("Calibri");
        run.setFontSize(tamano);
        run.setBold(negrita);
        run.setColor("000000");
        // Conservar saltos explícitos sin escribir el literal null en campos opcionales.
        String[] lineas = (valor == null ? "" : valor).split("\\R", -1);
        for (int i = 0; i < lineas.length; i++) {
            if (i > 0) run.addBreak();
            run.setText(lineas[i]);
        }
    }

    private static String moneda(BigDecimal monto) {
        return monto == null ? "" : String.format(Locale.US, "S/ %,.2f", monto);
    }
}
