
package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;

import java.util.List;
import java.util.Optional;

public interface EmpleadoRepository extends JpaRepository<Empleado, Integer> {

    @Query("""
            select new com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService$EmpleadoVista(
                e.idEmpleado, e.dni, e.nombres, e.apellidos, e.cargo, e.activo,
                u.nombreUsuario, coalesce(u.activo, false), u.ultimoAcceso)
            from Empleado e left join Usuario u on u.empleado = e
            order by e.apellidos, e.nombres
            """)
    List<EmpleadoVista> findVistasOrdenadas();

    List<Empleado> findByCargoAndActivoTrueOrderByApellidosAscNombresAsc(
            Cargo cargo
    );

    Optional<Empleado> findByDni(String dni);
}
