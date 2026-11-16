package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.TipoComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.DatosComprobante;
import com.gatrix.sistemaGatrix.model.service.ComprobanteService.ServicioLinea;

import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/** Formato v1 de valores escalares. Nunca deserializa objetos Java. */
final class InstantaneaComprobante {
    private static final int VERSION = 1;
    private static final int LONGITUD_HUELLA = 32;

    private InstantaneaComprobante() {}

    static byte[] escribir(DatosComprobante d) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(VERSION);
            out.writeInt(d.idPago());
            out.writeInt(d.idOrden());
            out.writeUTF(d.tipo().name());
            out.writeUTF(d.serieNumero());
            out.writeUTF(d.fecha().toString());
            texto(out, d.numeroOperacion());
            texto(out, d.referenciaBancaria());
            texto(out, d.cliente());
            texto(out, d.documentoCliente());
            texto(out, d.vehiculo());
            texto(out, d.placa());
            texto(out, d.metodo());
            out.writeUTF(d.subtotal().toString());
            out.writeUTF(d.igv().toString());
            out.writeUTF(d.total().toString());
            out.writeInt(d.servicios().size());
            for (var linea : d.servicios()) {
                texto(out, linea.nombre());
                out.writeInt(linea.cantidad());
                out.writeUTF(linea.precioUnitario().toString());
                out.writeUTF(linea.total().toString());
            }
            out.write(sha256(bytes.toByteArray()));
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new IllegalArgumentException("No se pudo conservar la instantánea del comprobante.");
        }
    }

    static DatosComprobante leer(byte[] bytes) {
        if (bytes == null) {
            throw new ComprobanteLegadoException();
        }
        int longitud = bytes.length - LONGITUD_HUELLA;
        if (longitud <= 0 || !MessageDigest.isEqual(sha256(Arrays.copyOf(bytes, longitud)),
                Arrays.copyOfRange(bytes, longitud, bytes.length))) throw invalida();
        try (var in = new DataInputStream(new ByteArrayInputStream(bytes, 0, longitud))) {
            if (in.readInt() != VERSION) throw invalida();
            int pago = in.readInt();
            int orden = in.readInt();
            var tipo = TipoComprobante.valueOf(in.readUTF());
            String serieNumero = in.readUTF();
            var fecha = LocalDateTime.parse(in.readUTF());
            String operacion = texto(in);
            String referencia = texto(in);
            String cliente = texto(in);
            String documento = texto(in);
            String vehiculo = texto(in);
            String placa = texto(in);
            String metodo = texto(in);
            var subtotal = new BigDecimal(in.readUTF());
            var igv = new BigDecimal(in.readUTF());
            var total = new BigDecimal(in.readUTF());
            int cantidadLineas = in.readInt();
            if (cantidadLineas < 1) throw invalida();
            var lineas = new ArrayList<ServicioLinea>();
            BigDecimal suma = BigDecimal.ZERO;
            for (int i = 0; i < cantidadLineas; i++) {
                var linea = new ServicioLinea(texto(in), in.readInt(), new BigDecimal(in.readUTF()),
                        new BigDecimal(in.readUTF()));
                if (linea.cantidad() <= 0 || linea.precioUnitario().signum() < 0 ||
                        linea.precioUnitario().multiply(BigDecimal.valueOf(linea.cantidad())).compareTo(linea.total()) != 0)
                    throw invalida();
                suma = suma.add(linea.total());
                lineas.add(linea);
            }
            if (in.available() != 0 || subtotal.add(igv).compareTo(total) != 0 ||
                    suma.setScale(2, java.math.RoundingMode.HALF_UP).compareTo(total) != 0) throw invalida();
            return new DatosComprobante(pago, orden, operacion, referencia, serieNumero, tipo, fecha,
                    cliente, documento, vehiculo, placa, metodo, List.copyOf(lineas), subtotal, igv, total, true);
        } catch (IOException | RuntimeException e) {
            throw invalida();
        }
    }

    static IllegalArgumentException invalida() {
        return new IllegalArgumentException("La instantánea del comprobante no es verificable con esta versión. Conserva el documento original.");
    }

    private static void texto(DataOutputStream out, String valor) throws IOException {
        out.writeBoolean(valor != null);
        if (valor != null) out.writeUTF(valor);
    }

    private static String texto(DataInputStream in) throws IOException {
        return in.readBoolean() ? in.readUTF() : null;
    }

    private static byte[] sha256(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
