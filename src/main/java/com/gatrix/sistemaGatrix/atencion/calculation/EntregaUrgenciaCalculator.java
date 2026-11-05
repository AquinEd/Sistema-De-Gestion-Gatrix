package com.gatrix.sistemaGatrix.atencion.calculation;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import java.time.LocalDateTime;

public final class EntregaUrgenciaCalculator {
    private static final long MINUTOS_POR_VENCER = 30;

    private EntregaUrgenciaCalculator() {}

    public static EntregaUrgencia calcular(EstadoOrden estado, LocalDateTime estimada, LocalDateTime ahora) {
        if (estado == EstadoOrden.ENTREGADA) {
            return EntregaUrgencia.ENTREGADA;
        }
        if (estimada == null) {
            return EntregaUrgencia.SIN_ESTIMACION;
        }
        if (estimada.isBefore(ahora)) {
            return EntregaUrgencia.RETRASADA;
        }
        if (!estimada.isAfter(ahora.plusMinutes(MINUTOS_POR_VENCER))) {
            return EntregaUrgencia.POR_VENCER;
        }
        return EntregaUrgencia.A_TIEMPO;
    }
}

