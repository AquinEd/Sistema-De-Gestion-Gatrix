package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import java.time.LocalDateTime;

public record TrabajoAsignado(Integer id, LocalDateTime ingreso, LocalDateTime estimada,
                             LocalDateTime finalizacion, String placa, String servicios, EstadoOrden estado) {
    public boolean puedeFinalizar(LocalDateTime ahora) {
        return (estado == EstadoOrden.REGISTRADA || estado == EstadoOrden.EN_PROCESO)
                && !ingreso.isAfter(ahora);
    }
}
