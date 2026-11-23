package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.finanzas.reportes.*;
import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import com.gatrix.sistemaGatrix.model.repository.PagoRepository;
import com.gatrix.sistemaGatrix.security.AccesoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;

@Service
@RequiredArgsConstructor
public class ReporteIngresosService {
    private final PagoRepository pagos;
    private final AccesoService acceso;
    private final Clock clock;

    @Transactional(readOnly = true)
    public ReporteIngresos consultar(PeriodoReporte periodo) {
        acceso.verificarAcceso(AccesoService.Modulo.FINANZAS);
        if (periodo == null) throw new IllegalArgumentException("Selecciona el período.");
        return new ReporteIngresos(LocalDateTime.now(clock.withZone(PeriodoReporte.ZONA)),periodo,
                pagos.consultarIngresos(EstadoPago.CONFIRMADO,periodo.inicio(),periodo.finExclusivo()));
    }
}
