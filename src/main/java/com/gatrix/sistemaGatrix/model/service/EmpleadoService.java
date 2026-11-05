package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.repository.EmpleadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class EmpleadoService {
    private final EmpleadoRepository empleadoRepository;
    private final AccesoService accesoService;

    public List<Empleado> listarOperariosActivos() {
        accesoService.verificarAcceso(Modulo.ATENCION);
        return empleadoRepository.findByCargoAndActivoTrueOrderByApellidosAscNombresAsc(Cargo.OPERARIO);
    }
}
