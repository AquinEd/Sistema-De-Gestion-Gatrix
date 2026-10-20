package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface OrdenAtencionRepository extends JpaRepository<OrdenAtencion, Integer> {

    @EntityGraph(attributePaths = {
            "cliente",
            "vehiculo",
            "recepcionista",
            "operario",
            "detalles",
            "detalles.servicio"
    })
    @Query("select distinct o from OrdenAtencion o order by o.fechaHoraIngreso desc")
    List<OrdenAtencion> findAllConDetalle();

    @EntityGraph(attributePaths = {
            "cliente",
            "vehiculo",
            "recepcionista",
            "operario",
            "detalles",
            "detalles.servicio"
    })
    @Query("select distinct o from OrdenAtencion o where o.idOrden = :idOrden")
    Optional<OrdenAtencion> findByIdConDetalle(Integer idOrden);
}
