package com.gatrix.sistemaGatrix.finanzas.reportes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Proyección escalar por pago: ninguna colección ni entidad lazy sale del servicio. */
public record IngresoReporte(Integer idPago, Integer idOrden, LocalDateTime fecha,
                             String metodo, BigDecimal monto, String operacion) { }
