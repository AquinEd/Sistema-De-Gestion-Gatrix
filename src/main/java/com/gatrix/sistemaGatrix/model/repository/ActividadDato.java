package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import java.time.LocalDateTime;

/** Proyección escalar: nunca recupera clientes, importes ni entidades completas. */
public interface ActividadDato {
    Integer getId();
    LocalDateTime getFecha();
    Integer getReferencia();
    String getNombre();
    TipoMovimiento getTipo();
}
