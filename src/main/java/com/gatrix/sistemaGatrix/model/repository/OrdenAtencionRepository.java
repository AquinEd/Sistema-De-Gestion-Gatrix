
package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;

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
    Optional<OrdenAtencion> findByIdConDetalle(
            @Param("idOrden") Integer idOrden
    );

    // Obtener las atenciones relacionadas con un empleado
    @Query("""
            select o
            from OrdenAtencion o
            join fetch o.cliente
            where o.recepcionista.idEmpleado = :idEmpleado
               or o.operario.idEmpleado = :idEmpleado
            order by o.fechaHoraIngreso desc
            """)
    List<OrdenAtencion> findPorEmpleadoConCliente(
            @Param("idEmpleado") Integer idEmpleado
    );

    // Buscar una orden para registrar su entrega
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o
            from OrdenAtencion o
            where o.idOrden = :idOrden
            """)
    Optional<OrdenAtencion> findByIdParaEntrega(
            @Param("idOrden") Integer idOrden
    );
}
