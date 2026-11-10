package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.finanzas.export.ComprobanteWordExporter;

import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.ServicioLinea;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.List;
import java.time.LocalDateTime;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.AdditionalAnswers.delegatesTo;

class ComprobanteWordExporterTest {
    @TempDir Path carpeta;

    /** Caracterización del contenido y del formato OOXML; no requiere base de datos ni Word. */
    @ParameterizedTest @EnumSource(TipoComprobante.class)
    void documentoInternoConservaDatosYMontosDelContrato(TipoComprobante tipo) throws Exception {
        var datos = ejemplo(tipo, false);
        Path destino = ejemploDestino(tipo.name().toLowerCase() + "-interna.docx");
        new ComprobanteWordExporter().guardar(destino, datos);
        try (var doc = new XWPFDocument(Files.newInputStream(destino));
             var extractor = new XWPFWordExtractor(doc)) {
            String contenido = extractor.getText();
            for (String esperado : List.of("GATRIX", tipo + " INTERNA", datos.serieNumero(),
                    "Fecha de emisión: 10/11/2026 14:35", datos.cliente(), datos.documentoCliente(),
                    "Toyota Corolla", "ABC-123", "Orden #2", "Efectivo", "OP-00000001",
                    "DOCUMENTO DE CONTROL INTERNO — NO CONSTITUYE UN COMPROBANTE DE PAGO ELECTRÓNICO EMITIDO ANTE SUNAT.")) {
                assertTrue(contenido.contains(esperado), esperado);
            }
            assertFalse(contenido.contains("null"));
            for (String fiscal : List.of("RUC de Gatrix", "CDR:", "Estado SUNAT:", "https://", "ISC", "Descuento")) {
                assertFalse(contenido.contains(fiscal), fiscal);
            }
            assertEquals(2, doc.getTables().size());
            var detalle = doc.getTables().get(0);
            assertEquals(List.of("Cantidad", "Descripción del servicio", "Precio unitario", "Importe"),
                    detalle.getRow(0).getTableCells().stream().map(c -> c.getText()).toList());
            assertEquals(3, detalle.getRows().size());
            assertTrue(detalle.getRow(0).isRepeatHeader());
            for (int i = 0; i < datos.servicios().size(); i++) {
                var linea = datos.servicios().get(i);
                var fila = detalle.getRow(i + 1);
                assertEquals(String.valueOf(linea.cantidad()), fila.getCell(0).getText());
                assertEquals(linea.nombre(), fila.getCell(1).getText());
                assertEquals(1, contenido.split(java.util.regex.Pattern.quote(linea.nombre()), -1).length - 1);
                assertTrue(fila.isCantSplitRow());
                for (int col : List.of(2, 3)) {
                    assertEquals(ParagraphAlignment.RIGHT, fila.getCell(col).getParagraphs().getFirst().getAlignment());
                }
            }
            assertEquals("S/ 25.00", detalle.getRow(1).getCell(2).getText());
            assertEquals("S/ 50.00", detalle.getRow(1).getCell(3).getText());
            assertEquals("S/ 1,130.00", detalle.getRow(2).getCell(2).getText());
            assertEquals("S/ 1,130.00", detalle.getRow(2).getCell(3).getText());
            var resumen = doc.getTables().get(1);
            assertEquals("S/ 1,000.00", resumen.getRow(0).getCell(1).getText());
            assertEquals("S/ 180.00", resumen.getRow(1).getCell(1).getText());
            assertEquals("S/ 1,180.00", resumen.getRow(2).getCell(1).getText());
            assertTrue(resumen.getRow(2).getCell(0).getText().contains("SOLES (S/)"));
            assertEquals("11906", doc.getDocument().getBody().getSectPr().getPgSz().getW().toString());
            assertEquals("16838", doc.getDocument().getBody().getSectPr().getPgSz().getH().toString());
            assertEquals(1, doc.getAllPictures().size());
            assertEquals(1, doc.getFooterList().size());
            assertTrue(detalle.getCTTbl().getTblPr().isSetTblLayout());
            assertEquals(4, detalle.getCTTbl().getTblGrid().sizeOfGridColArray());
        }
    }

    @Test void cadenasLargasYMultiplesServiciosNoSePierdenNiDuplican() throws Exception {
        var datos = ejemplo(TipoComprobante.FACTURA, true);
        Path destino = ejemploDestino("factura-interna-extensa.docx");
        new ComprobanteWordExporter().guardar(destino, datos);
        try (var doc = new XWPFDocument(Files.newInputStream(destino))) {
            var tabla = doc.getTables().getFirst();
            assertEquals(datos.servicios().size() + 1, tabla.getRows().size());
            for (int i = 0; i < datos.servicios().size(); i++) {
                assertEquals(datos.servicios().get(i).nombre(), tabla.getRow(i + 1).getCell(1).getText());
                assertTrue(tabla.getRow(i + 1).isCantSplitRow());
                assertEquals(0, tabla.getRow(i + 1).getCtRow().getTrPr().sizeOfTrHeightArray());
            }
            assertTrue(doc.getParagraphs().stream().anyMatch(p -> p.getText().endsWith(datos.cliente())));
            assertEquals("S/ 1,180.00", doc.getTables().get(1).getRow(2).getCell(1).getText());
        }
    }

    @Test void camposOpcionalesAusentesSeOmitenSinInventarFecha() throws Exception {
        var datos = new DatosComprobante(1, null, null, " ", "BI01-00000001", TipoComprobante.BOLETA,
                null, "Ana", null, null, "ABC123", null, List.of(), null, null, BigDecimal.TEN, true);
        Path destino = carpeta.resolve("opcionales.docx");
        new ComprobanteWordExporter().guardar(destino, datos);
        try (var doc = new XWPFDocument(Files.newInputStream(destino)); var extractor = new XWPFWordExtractor(doc)) {
            String contenido = extractor.getText();
            for (String ausente : List.of("null", "Fecha de emisión:", "Documento:", "Vehículo:",
                    "Método de pago:", "Referencia del medio de pago:")) assertFalse(contenido.contains(ausente), ausente);
            assertTrue(contenido.contains("Cliente: Ana"));
            assertTrue(contenido.contains("S/ 10.00"));
        }
    }

    private Path ejemploDestino(String nombre) throws IOException {
        // Opción explícita para revisar muestras sintéticas en Word sin emitir ni acceder a PostgreSQL.
        String salida = System.getProperty("gatrix.word.examples");
        Path directorio = salida == null ? carpeta : Files.createDirectories(Path.of(salida));
        return directorio.resolve(nombre);
    }

    private DatosComprobante ejemplo(TipoComprobante tipo, boolean extenso) {
        List<ServicioLinea> lineas = extenso ? IntStream.rangeClosed(1, 40)
                .mapToObj(i -> new ServicioLinea("Servicio de muestra %02d: ".formatted(i)
                        + "Limpieza y revisión del vehículo con descripción extensa para comprobar el ajuste de líneas. ".repeat(3)
                        + "\nObservaciones del servicio.", 1, new BigDecimal("29.50"), new BigDecimal("29.50")))
                .toList() : List.of(new ServicioLinea("Lavado exterior", 2, new BigDecimal("25.00"), new BigDecimal("50.00")),
                        new ServicioLinea("Limpieza integral", 1, new BigDecimal("1130.00"), new BigDecimal("1130.00")));
        return new DatosComprobante(1, 2, "OP-00000001", "Sin referencia externa",
                (tipo == TipoComprobante.BOLETA ? "BI01" : "FI01") + "-00000001", tipo,
                LocalDateTime.of(2026, 11, 10, 14, 35),
                extenso ? "Cliente de muestra con razón social extensa para revisión de ajuste de texto ".repeat(4)
                        : "Cliente de muestra", tipo == TipoComprobante.BOLETA ? "DNI: 12345678" : "RUC: 20123456789",
                "Toyota Corolla", "ABC-123", "Efectivo", lineas,
                new BigDecimal("1000.00"), new BigDecimal("180.00"), new BigDecimal("1180.00"), true);
    }

    @Test void escrituraFallidaNoDejaArchivoFantasmaNiSobrescribeUnoExistente() throws Exception {
        Path destino = carpeta.resolve("comprobante.docx");
        Files.writeString(destino, "original");
        try (var real = new XWPFDocument(); var documents = mockConstruction(XWPFDocument.class,
                withSettings().defaultAnswer(delegatesTo(real)), (doc, context) -> {
                    doNothing().when(doc).close();
                    doAnswer(inv -> {
                        OutputStream stream = inv.getArgument(0);
                        stream.write("incompleto".getBytes());
                        throw new IOException("Fallo de escritura");
                    }).when(doc).write(any(OutputStream.class));
                })) {
            assertThrows(IOException.class, () -> new ComprobanteWordExporter().guardar(destino, datos()));
            assertEquals("original", Files.readString(destino));
            Path nuevo = carpeta.resolve("nuevo.docx");
            assertThrows(IOException.class, () -> new ComprobanteWordExporter().guardar(nuevo, datos()));
            assertFalse(Files.exists(nuevo));
            try (var archivos = Files.list(carpeta)) { assertEquals(1, archivos.count()); }
        }
    }

    @Test void exportacionExitosaProduceDocumentoLegible() throws Exception {
        Path destino = carpeta.resolve("correcto.docx");
        new ComprobanteWordExporter().guardar(destino, datos());
        try (var input = Files.newInputStream(destino); var doc = new XWPFDocument(input)) {
            assertTrue(doc.getParagraphs().stream().anyMatch(p -> p.getText().contains("BI01-00000001")));
        }
    }

    @Test void falloAlCerrarDocumentoConservaDestinoYLimpiaTemporal() throws Exception {
        Path destino = carpeta.resolve("existente.docx");
        Files.writeString(destino, "original");
        try (var real = new XWPFDocument(); var documents = mockConstruction(XWPFDocument.class,
                withSettings().defaultAnswer(delegatesTo(real)), (doc, context) -> {
                    doAnswer(inv -> {
                        ((OutputStream) inv.getArgument(0)).write("docx".getBytes());
                        return null;
                    }).when(doc).write(any(OutputStream.class));
                    doThrow(new IOException("Fallo al cerrar POI")).when(doc).close();
                })) {
            assertThrows(IOException.class, () -> new ComprobanteWordExporter().guardar(destino, datos()));
            assertEquals("original", Files.readString(destino));
            try (var archivos = Files.list(carpeta)) { assertEquals(1, archivos.count()); }
        }
    }

    @Test void directorioNoDisponibleNoCreaDestino() {
        Path destino = carpeta.resolve("ausente/comprobante.docx");
        assertThrows(IOException.class, () -> new ComprobanteWordExporter().guardar(destino, datos()));
        assertFalse(Files.exists(destino));
    }

    @Test void falloAlPublicarConservaDirectorioDelUsuarioYLimpiaTemporal() throws Exception {
        Path destino = Files.createDirectory(carpeta.resolve("ocupado.docx"));
        Files.writeString(destino.resolve("del-usuario.txt"), "original");
        assertThrows(IOException.class, () -> new ComprobanteWordExporter().guardar(destino, datos()));
        assertEquals("original", Files.readString(destino.resolve("del-usuario.txt")));
        try (var archivos = Files.list(carpeta)) { assertEquals(1, archivos.count()); }
    }

    private DatosComprobante datos() {
        return new DatosComprobante(1, 2, "OP-00000001", "Sin referencia", "BI01-00000001",
                TipoComprobante.BOLETA, null, "Ana", "DNI: 12345678", "Toyota", "ABC123", "Efectivo",
                List.of(), BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.TEN, true);
    }
}
