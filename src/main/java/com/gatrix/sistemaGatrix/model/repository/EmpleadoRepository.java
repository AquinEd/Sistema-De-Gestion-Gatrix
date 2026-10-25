
package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmpleadoRepository extends JpaRepository<Empleado, Integer> {

    List<Empleado> findByCargoAndActivoTrueOrderByApellidosAscNombresAsc(
            Cargo cargo
    );

    Optional<Empleado> findByDni(String dni);
}
