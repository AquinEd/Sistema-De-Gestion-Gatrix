package com.gatrix.sistemaGatrix.finanzas;

import com.gatrix.sistemaGatrix.finanzas.export.ReporteIngresosPdfExporter;
import com.gatrix.sistemaGatrix.finanzas.export.ReporteIngresosXlsxExporter;
import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import com.gatrix.sistemaGatrix.model.repository.PagoRepository;
import com.gatrix.sistemaGatrix.model.service.ReporteIngresosService;
import com.gatrix.sistemaGatrix.security.AccesoService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Caracterización del contenido real; no presupone pérdida de filas por el síntoma manual. */
class ReportesIntegridad81DTest {
    static final Path SALIDAS = Path.of("target/8-1d", System.getProperty("gatrix.reportes81d.output", "actual"));
    static List<IngresoReporte> pagos(int cantidad) {
        String[] metodos = {"Efectivo", "Tarjeta", "Yape", "Plin", "Transferencia"};
        return IntStream.rangeClosed(1, cantidad).mapToObj(i -> new IngresoReporte(
                1000 + i, 900000 + i, LocalDateTime.of(2026, 1, 1, 8, 0).plusMinutes(i),
                metodos[(i - 1) % metodos.length], new BigDecimal("0.10").multiply(BigDecimal.valueOf(i)),
                "PAGO-QA-%06d".formatted(i))).toList();
    }
    static ReporteIngresos reporte(int n) {
        return new ReporteIngresos(LocalDateTime.of(2026, 1, 31, 23, 0),
                PeriodoReporte.mensual(LocalDate.of(2026, 1, 1)), pagos(n));
    }

    @ParameterizedTest @ValueSource(ints = {0, 1, 15, 16, 30, 31, 180})
    void conservaCadaPagoDesdeRepositorioHastaAmbosArchivos(int n) throws Exception {
        var repositorio = mock(PagoRepository.class);
        var acceso = mock(AccesoService.class);
        var periodo = reporte(n).periodo();
        var originales = pagos(n);
        when(repositorio.consultarIngresos(EstadoPago.CONFIRMADO, periodo.inicio(), periodo.finExclusivo()))
                .thenReturn(originales);
        var servicio = new ReporteIngresosService(repositorio, acceso, Clock.systemUTC());
        var dto = servicio.consultar(periodo);
        assertEquals(n, dto.cantidad());
        assertEquals(originales, dto.pagos());
        var esperado = new BigDecimal("0.10").multiply(BigDecimal.valueOf((long) n * (n + 1) / 2));
        assertEquals(0, esperado.compareTo(dto.total()));
        assertEquals(0, dto.total().compareTo(dto.metodos().stream().map(ReporteIngresos.Metodo::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add)));
        assertEquals(n, dto.metodos().stream().mapToInt(ReporteIngresos.Metodo::cantidad).sum());
        Files.createDirectories(SALIDAS);
        Path pdf = SALIDAS.resolve("ingresos-%03d.pdf".formatted(n));
        Path xlsx = SALIDAS.resolve("ingresos-%03d.xlsx".formatted(n));
        new ReporteIngresosPdfExporter().escribir(pdf, dto);
        new ReporteIngresosXlsxExporter().escribir(xlsx, dto);
        List<String> tokens = originales.stream().map(IngresoReporte::operacion).toList();
        try (var documento = Loader.loadPDF(pdf.toFile())) {
            var todos = new ArrayList<String>();
            var extractor = new PDFTextStripper();
            var renderer = new PDFRenderer(documento);
            for (int i = 1; i <= documento.getNumberOfPages(); i++) {
                extractor.setStartPage(i); extractor.setEndPage(i);
                String texto = extractor.getText(documento);
                assertTrue(texto.contains("Página " + i), "Numeración de página " + i);
                assertTrue(texto.contains("GATRIX"));
                var matcher = Pattern.compile("PAGO-QA-\\d{6}").matcher(texto);
                var pagina = new ArrayList<String>();
                while (matcher.find()) pagina.add(matcher.group());
                todos.addAll(pagina);
                if (n == 30 || n == 0 || n == 180) {
                    var imagen = renderer.renderImageWithDPI(i - 1, 100);
                    javax.imageio.ImageIO.write(imagen, "png",
                            SALIDAS.resolve("pdf-%03d-pagina-%02d.png".formatted(n, i)).toFile());
                }
            }
            assertEquals(tokens, todos, "Identificadores completos, sin duplicados y ordenados en todas las páginas");
            assertEquals(n, new HashSet<>(todos).size());
            extractor.setStartPage(1); extractor.setEndPage(documento.getNumberOfPages());
            String textoCompleto = extractor.getText(documento);
            var idsPdf = new ArrayList<Integer>();
            var filasPdf = Pattern.compile("(?m)^([0-9]{4})\\s+900[0-9]{3}\\s").matcher(textoCompleto);
            while (filasPdf.find()) idsPdf.add(Integer.valueOf(filasPdf.group(1)));
            assertEquals(originales.stream().map(IngresoReporte::idPago).toList(), idsPdf,
                    "Todos los IDs de pago también están presentes una sola vez y en orden");
            assertTrue(textoCompleto.contains(String.format(Locale.US, "S/ %,.2f", dto.total())));
        }
        try (var libro = new XSSFWorkbook(Files.newInputStream(xlsx))) {
            assertEquals(1, libro.getNumberOfSheets());
            assertNull(libro.getPrintArea(0), "El área de impresión no recorta el detalle");
            var hoja = libro.getSheetAt(0);
            assertFalse(libro.isSheetHidden(0));
            assertEquals("Total ingresos PEN", hoja.getRow(5).getCell(0).getStringCellValue());
            assertEquals(dto.total().doubleValue(), hoja.getRow(5).getCell(1).getNumericCellValue());
            int encabezado = -1;
            for (var fila : hoja) {
                assertFalse(fila.getZeroHeight(), "Fila oculta " + fila.getRowNum());
                var celda = fila.getCell(0);
                if (celda != null && celda.getCellType() == CellType.STRING
                        && celda.getStringCellValue().equals("Pago")) encabezado = fila.getRowNum();
            }
            assertTrue(encabezado >= 0);
            var encontrados = new ArrayList<String>();
            BigDecimal total = BigDecimal.ZERO;
            for (int i = 0; i < n; i++) {
                var fila = hoja.getRow(encabezado + 1 + i);
                assertEquals(originales.get(i).idPago().doubleValue(), fila.getCell(0).getNumericCellValue());
                assertEquals(CellType.NUMERIC, fila.getCell(4).getCellType());
                assertEquals(originales.get(i).monto().doubleValue(), fila.getCell(4).getNumericCellValue());
                total = total.add(BigDecimal.valueOf(fila.getCell(4).getNumericCellValue()));
                encontrados.add(fila.getCell(5).getStringCellValue());
            }
            assertEquals(tokens, encontrados);
            assertEquals(n, new HashSet<>(encontrados).size());
            assertEquals(0, dto.total().compareTo(total));
            assertEquals(encabezado + n + 1, hoja.getLastRowNum(), "Solo queda el total después de los pagos");
        }
        verify(repositorio).consultarIngresos(EstadoPago.CONFIRMADO, periodo.inicio(), periodo.finExclusivo());
        verifyNoMoreInteractions(repositorio);
    }

    /** Ajuste de UX aprobado: no atribuye al freeze una pérdida de datos sin demostrarla. */
    @Test void financieroNoInmovilizaElResumenYEmpleadosConservaSuEncabezado() throws Exception {
        Files.createDirectories(SALIDAS);
        var destino = SALIDAS.resolve("sin-congelar.xlsx");
        new ReporteIngresosXlsxExporter().escribir(destino, reporte(30));
        try (var libro = new XSSFWorkbook(Files.newInputStream(destino))) {
            assertNull(libro.getSheetAt(0).getPaneInformation(), "El resumen financiero debe desplazarse normalmente");
        }
        var empleados = SALIDAS.resolve("empleados-configuracion.xlsx");
        new com.gatrix.sistemaGatrix.empleados.export.EmpleadosXlsx().escribir(empleados, List.of());
        try (var libro = new XSSFWorkbook(Files.newInputStream(empleados))) {
            var pane = libro.getSheetAt(0).getPaneInformation();
            assertNotNull(pane); assertTrue(pane.isFreezePane());
            assertEquals(1, pane.getHorizontalSplitPosition());
        }
    }
}
