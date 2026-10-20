package com.gatrix.sistemaGatrix.model.service;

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

    public List<Empleado> listarOperariosActivos() {
        return empleadoRepository.findByCargoAndActivoTrueOrderByApellidosAscNombresAsc(Cargo.OPERARIO);
    }
}
