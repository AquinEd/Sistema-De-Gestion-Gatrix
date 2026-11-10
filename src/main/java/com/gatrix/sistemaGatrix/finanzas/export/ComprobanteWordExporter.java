package com.gatrix.sistemaGatrix.finanzas.export;

import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.ServicioLinea;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
public class ComprobanteWordExporter {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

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
            escribir(documento, "GATRIX - " + d.tipo().name(), true);
            escribir(documento, "COMPROBANTE INTERNO - NO VÁLIDO COMO COMPROBANTE ELECTRÓNICO SUNAT", true);
            escribir(documento, "Serie y número: " + d.serieNumero(), false);
            escribir(documento, "N.° de operación interna: " + d.numeroOperacion(), false);
            escribir(documento, "Referencia del medio de pago: " + d.referenciaBancaria(), false);
            escribir(documento, "Fecha: " + (d.fecha() == null ? "-" : d.fecha().format(FECHA)), false);
            escribir(documento, "Orden: #" + d.idOrden(), false);
            escribir(documento, "Cliente: " + d.cliente(), false);
            escribir(documento, "Documento: " + d.documentoCliente(), false);
            escribir(documento, "Vehículo: " + d.vehiculo(), false);
            escribir(documento, "Placa: " + d.placa(), false);
            escribir(documento, "Método de pago: " + d.metodo(), false);
            escribir(documento, "Servicios (precios con IGV incluido)", true);
            XWPFTable tabla = documento.createTable();
            tabla.getRow(0).getCell(0).setText("Servicio");
            tabla.getRow(0).addNewTableCell().setText("Cantidad");
            tabla.getRow(0).addNewTableCell().setText("Precio unitario");
            tabla.getRow(0).addNewTableCell().setText("Importe");
            for (ServicioLinea servicio : d.servicios()) {
                var fila = tabla.createRow();
                while (fila.getTableCells().size() < 4) {
                    fila.addNewTableCell();
                }
                fila.getCell(0).setText(servicio.nombre());
                fila.getCell(1).setText(String.valueOf(servicio.cantidad()));
                fila.getCell(2).setText(moneda(servicio.precioUnitario()));
                fila.getCell(3).setText(moneda(servicio.total()));
            }
            escribir(documento, "Valor de venta (sin IGV): " + moneda(d.subtotal()), false);
            escribir(documento, "IGV (18% incluido): " + moneda(d.igv()), false);
            escribir(documento, "TOTAL PAGADO: " + moneda(d.total()), true);
            escribir(documento, "Documento de control interno. No incluye firma digital, CDR ni envío a SUNAT.", false);
            try (OutputStream salida = Files.newOutputStream(temporal)) {
                documento.write(salida);
            }
        }
    }

    private static void escribir(XWPFDocument documento, String contenido, boolean negrita) {
        XWPFParagraph parrafo = documento.createParagraph();
        XWPFRun texto = parrafo.createRun();
        texto.setBold(negrita);
        texto.setFontSize(10);
        texto.setText(contenido);
    }

    private static String moneda(BigDecimal monto) {
        return String.format(Locale.US, "S/ %,.2f", monto);
    }
}
