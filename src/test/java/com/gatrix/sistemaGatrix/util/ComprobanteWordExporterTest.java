package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.finanzas.export.ComprobanteWordExporter;

import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ComprobanteWordExporterTest {
    @TempDir Path carpeta;

    @Test void escrituraFallidaNoDejaArchivoFantasmaNiSobrescribeUnoExistente() throws Exception {
        Path destino = carpeta.resolve("comprobante.docx");
        Files.writeString(destino, "original");
        try (var documents = mockConstruction(XWPFDocument.class,
                withSettings().defaultAnswer(RETURNS_DEEP_STUBS), (doc, context) -> {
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
        try (var documents = mockConstruction(XWPFDocument.class,
                withSettings().defaultAnswer(RETURNS_DEEP_STUBS), (doc, context) -> {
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
