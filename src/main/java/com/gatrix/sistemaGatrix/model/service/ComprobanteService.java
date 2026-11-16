package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.ComprobanteRepository;
import com.gatrix.sistemaGatrix.model.repository.DetalleOrdenRepository;
import com.gatrix.sistemaGatrix.model.repository.PagoRepository;
import com.gatrix.sistemaGatrix.util.validation.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Documento de control interno; NO comunica operaciones a SUNAT. */
@Service
@RequiredArgsConstructor
public class ComprobanteService {
    private static final BigDecimal FACTOR_IGV = new BigDecimal("1.18");
    private final PagoRepository pagoRepository;
    private final DetalleOrdenRepository detalleOrdenRepository;
    private final ComprobanteRepository comprobanteRepository;
    private final AccesoService accesoService;

    public record ServicioLinea(String nombre, int cantidad, BigDecimal precioUnitario,
                                BigDecimal total) {}

    public record DatosComprobante(Integer idPago, Integer idOrden, String numeroOperacion,
                                  String referenciaBancaria, String serieNumero,
                                  TipoComprobante tipo, LocalDateTime fecha,
                                  String cliente, String documentoCliente, String vehiculo, String placa, String metodo,
                                  List<ServicioLinea> servicios, BigDecimal subtotal,
                                  BigDecimal igv, BigDecimal total, boolean emitido) {}

    @Transactional(readOnly = true)
    public DatosComprobante vistaPrevia(Integer idPago, TipoComprobante tipoDeseado) {
        accesoService.verificarAcceso(Modulo.FINANZAS);
        validarTipo(tipoDeseado);
        Comprobante actual = comprobanteRepository.findByPago_IdPago(idPago).orElse(null);
        return actual == null ? armar(buscarPago(idPago), tipoDeseado) : leerHistorico(actual, idPago);
    }

    @Transactional
    public DatosComprobante emitirOConsultar(Integer idPago, TipoComprobante tipoDeseado) {
        accesoService.verificarAcceso(Modulo.FINANZAS);
        validarTipo(tipoDeseado);
        Comprobante actual = comprobanteRepository.findByPago_IdPago(idPago).orElse(null);
        if (actual != null) {
            if (actual.getTipo() != tipoDeseado) {
                throw new IllegalArgumentException("El comprobante ya fue registrado como "
                        + actual.getTipo() + ". No se puede cambiar su tipo al reimprimir.");
            }
            return leerHistorico(actual, idPago);
        }
        Pago pago = buscarPago(idPago);
        DatosComprobante datos = armar(pago, tipoDeseado);
        // Numero interno derivado de PK de pago: único, persistente y sin carrera de MAX+1.
        // Series internas, NO reservadas ni autorizadas por SUNAT.
        String serie = tipoDeseado == TipoComprobante.BOLETA ? "BI01" : "FI01";
        Comprobante nuevo = Comprobante.builder()
                .pago(pago)
                .tipo(tipoDeseado)
                .serie(serie)
                .numero(idPago)
                .fechaEmision(LocalDateTime.now().truncatedTo(ChronoUnit.MICROS))
                .montoTotal(datos.total())
                .build();
        // Reutilizar las líneas ya validadas: no consultar otra vez tras emitir.
        var emitido = new DatosComprobante(datos.idPago(), datos.idOrden(), datos.numeroOperacion(),
                datos.referenciaBancaria(), serieNumero(nuevo), tipoDeseado, nuevo.getFechaEmision(),
                datos.cliente(), datos.documentoCliente(), datos.vehiculo(), datos.placa(), datos.metodo(),
                datos.servicios(), datos.subtotal(), datos.igv(), datos.total(), true);
        nuevo.conservarInstantanea(InstantaneaComprobante.escribir(emitido));
        comprobanteRepository.saveAndFlush(nuevo);
        return emitido;
    }

    private Pago buscarPago(Integer idPago) {
        return pagoRepository.findById(idPago)
                .orElseThrow(() -> new IllegalArgumentException("El pago ya no existe."));
    }

    private DatosComprobante leerHistorico(Comprobante fila, Integer idPago) {
        var datos = InstantaneaComprobante.leer(fila.getInstantanea());
        if (!datos.idPago().equals(idPago) || datos.tipo() != fila.getTipo()
                || !datos.fecha().equals(fila.getFechaEmision())
                || !datos.serieNumero().equals(serieNumero(fila)) || fila.getMontoTotal() == null
                || datos.total().compareTo(fila.getMontoTotal()) != 0) throw InstantaneaComprobante.invalida();
        return datos;
    }

    private static void validarTipo(TipoComprobante tipo) {
        if (tipo == null) throw new IllegalArgumentException("Selecciona Boleta o Factura.");
    }

    private static String serieNumero(Comprobante comprobante) {
        return comprobante.getSerie() + "-" + String.format(Locale.ROOT, "%08d", comprobante.getNumero());
    }

    private DatosComprobante armar(Pago pago, TipoComprobante tipo) {
        if (pago.getIdPago() == null || pago.getOrdenAtencion() == null
                || pago.getOrdenAtencion().getCliente() == null
                || pago.getMetodoPago() == null
                || pago.getEstadoPago() != EstadoPago.CONFIRMADO
                || pago.getMonto() == null || pago.getMonto().signum() <= 0) {
            throw new IllegalArgumentException("El pago no está confirmado o tiene datos incompletos.");
        }
        Cliente cliente = pago.getOrdenAtencion().getCliente();
        Vehiculo vehiculo = pago.getOrdenAtencion().getVehiculo();
        if (vehiculo == null || vehiculo.getPlaca() == null || vehiculo.getPlaca().isBlank()) {
            throw new IllegalArgumentException("La orden no tiene un vehículo con placa registrada.");
        }
        // Recuperar la descripción desde la orden pagada, nunca del formulario actual.
        String descripcionVehiculo = java.util.stream.Stream.of(
                        vehiculo.getMarca(), vehiculo.getModelo())
                .filter(texto -> texto != null && !texto.isBlank())
                .map(String::trim)
                .collect(java.util.stream.Collectors.joining(" "));
        if (descripcionVehiculo.isBlank()) {
            descripcionVehiculo = "Sin descripción";
        }
        if (tipo == TipoComprobante.FACTURA && (cliente.getTipoDocumento() != TipoDocumento.RUC
                || !ValidationUtils.isValidRuc(cliente.getNroDocumento()))) {
            throw new IllegalArgumentException("Para emitir una factura el cliente debe tener un RUC válido.");
        }
        int idOrden = pago.getOrdenAtencion().getIdOrden();
        List<ServicioLinea> servicios = detalleOrdenRepository
                .findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(idOrden).stream()
                .map(d -> {
                    int cantidad = d.getCantidad() == null ? 0 : d.getCantidad().intValue();
                    if (cantidad <= 0 || d.getPrecioAplicado() == null || d.getPrecioAplicado().signum() < 0) {
                        throw new IllegalArgumentException("El detalle de orden tiene cantidades o precios inválidos.");
                    }
                    return new ServicioLinea(d.getServicio().getNombre(), cantidad,
                            d.getPrecioAplicado(), d.getPrecioAplicado().multiply(BigDecimal.valueOf(cantidad)));
                })
                .toList();
        if (servicios.isEmpty()) {
            throw new IllegalArgumentException("Esta orden no tiene servicios para documentar.");
        }
        BigDecimal totalLineas = servicios.stream().map(ServicioLinea::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal importe = pago.getMonto().setScale(2, RoundingMode.HALF_UP);
        if (totalLineas.setScale(2, RoundingMode.HALF_UP).compareTo(importe) != 0) {
            throw new IllegalArgumentException("Los servicios no coinciden con el pago; revisa la orden antes de emitir.");
        }
        // Supuesto actual: los precios históricos de Gatrix incluyen IGV 18%.
        BigDecimal subtotal = importe.divide(FACTOR_IGV, 2, RoundingMode.HALF_UP);
        BigDecimal igv = importe.subtract(subtotal);
        String referencia = pago.getNroOperacion() == null || pago.getNroOperacion().isBlank()
                ? "Sin referencia externa" : pago.getNroOperacion();
        return new DatosComprobante(pago.getIdPago(), idOrden,
                String.format(Locale.ROOT, "OP-%08d", pago.getIdPago()), referencia,
                "Pendiente de generar", tipo, pago.getFechaHora(),
                cliente.getNombreRazon(), cliente.getTipoDocumento() + ": " + cliente.getNroDocumento(),
                descripcionVehiculo, vehiculo.getPlaca().trim(),
                pago.getMetodoPago().getNombre(), servicios, subtotal, igv, importe,
                false);
    }
}
