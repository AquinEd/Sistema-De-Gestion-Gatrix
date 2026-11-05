package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import com.gatrix.sistemaGatrix.model.entity.MetodoPago;
import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.entity.Pago;
import com.gatrix.sistemaGatrix.model.repository.MetodoPagoRepository;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository;
import com.gatrix.sistemaGatrix.model.repository.PagoRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PagoService {
    private final PagoRepository pagoRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final OrdenAtencionRepository ordenAtencionRepository;
    private final AccesoService accesoService;

    public List<Pago> listarPagos() {
        accesoService.verificarAcceso(Modulo.FINANZAS);
        return pagoRepository.findAllConDetalle();
    }

    void validarPagoCompleto(OrdenAtencion orden) {
        if (orden == null || orden.getIdOrden() == null) {
            throw new IllegalArgumentException("Selecciona una orden válida.");
        }
        Pago pago = pagoRepository.findByOrdenAtencion_IdOrden(orden.getIdOrden())
                .orElseThrow(() -> new IllegalArgumentException("La orden no tiene un pago registrado."));
        if (pago.getOrdenAtencion() == null
                || !orden.getIdOrden().equals(pago.getOrdenAtencion().getIdOrden())) {
            throw new IllegalArgumentException("El pago no corresponde a la orden.");
        }
        if (!esPagoConfirmado(pago)) {
            throw new IllegalArgumentException("El pago de la orden no está confirmado.");
        }
        if (orden.getTotal() == null || pago.getMonto() == null
                || pago.getMonto().compareTo(orden.getTotal()) != 0) {
            throw new IllegalArgumentException("El importe confirmado no coincide con el total de la orden.");
        }
    }

    public List<MetodoPago> listarMetodosPago() {
        accesoService.verificarAcceso(Modulo.FINANZAS);
        return metodoPagoRepository.findAllByOrderByNombreAsc();
    }

    public List<OrdenAtencion> listarOrdenesPendientesPago() {
        accesoService.verificarAcceso(Modulo.FINANZAS);
        return ordenAtencionRepository.findAllConDetalle().stream()
                .filter(orden -> orden.getEstado() == EstadoOrden.FINALIZADA)
                .filter(orden -> !pagoRepository.existsByOrdenAtencion_IdOrden(orden.getIdOrden()))
                .toList();
    }

    public BigDecimal totalIngresos() {
        return listarPagos().stream()
                .filter(PagoService::esPagoConfirmado)
                .map(Pago::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalIngresosHoy() {
        accesoService.verificarAcceso(Modulo.DASHBOARD);
        LocalDate hoy = LocalDate.now();

        return pagoRepository.findAllConDetalle().stream()
                .filter(PagoService::esPagoConfirmado)
                .filter(pago -> pago.getFechaHora() != null && pago.getFechaHora().toLocalDate().equals(hoy))
                .map(Pago::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional
    public Pago registrarPago(
            OrdenAtencion ordenAtencion,
            MetodoPago metodoPago,
            String nroOperacion
    ) {
        accesoService.verificarAcceso(Modulo.FINANZAS);
        if (ordenAtencion == null || ordenAtencion.getIdOrden() == null) {
            throw new IllegalArgumentException("Selecciona una orden válida.");
        }
        if (metodoPago == null || metodoPago.getIdMetodo() == null) {
            throw new IllegalArgumentException("Selecciona un método de pago.");
        }
        if (nroOperacion != null && nroOperacion.trim().length() > 30) {
            throw new IllegalArgumentException("El número de operación no debe superar 30 caracteres.");
        }

        OrdenAtencion orden = ordenAtencionRepository.findById(ordenAtencion.getIdOrden())
                .orElseThrow(() -> new IllegalArgumentException("La orden ya no existe."));

        if (orden.getEstado() != EstadoOrden.FINALIZADA) {
            throw new IllegalArgumentException("Solo se puede pagar una orden finalizada.");
        }
        if (orden.getTotal() == null
                || orden.getTotal().signum() <= 0) {
            throw new IllegalArgumentException(
                    "La orden no tiene un total válido para registrar el pago."
            );
        }
        if (pagoRepository.existsByOrdenAtencion_IdOrden(orden.getIdOrden())) {
            throw new IllegalArgumentException("La orden ya tiene un pago registrado.");
        }

        MetodoPago metodo = metodoPagoRepository.findById(metodoPago.getIdMetodo())
                .orElseThrow(() -> new IllegalArgumentException("El método de pago ya no existe."));

        Pago pago = Pago.builder()
                .ordenAtencion(orden)
                .metodoPago(metodo)
                .monto(orden.getTotal())
                .estadoPago(EstadoPago.CONFIRMADO)
                .nroOperacion(nroOperacion == null || nroOperacion.isBlank() ? null : nroOperacion.trim())
                .build();

        Pago guardado = pagoRepository.save(pago);
        orden.setEstado(EstadoOrden.PAGADA);
        ordenAtencionRepository.save(orden);

        return guardado;
    }

    private static boolean esPagoConfirmado(Pago pago) {
        return pago.getEstadoPago() == EstadoPago.CONFIRMADO;
    }
}
