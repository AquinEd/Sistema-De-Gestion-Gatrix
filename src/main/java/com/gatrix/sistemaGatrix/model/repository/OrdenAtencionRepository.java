
package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

public interface OrdenAtencionRepository extends JpaRepository<OrdenAtencion, Integer>, OrdenAtencionConsulta {
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    @Query("""
            select o.idOrden as id, o.fechaHoraFinalizacion as fecha
            from OrdenAtencion o where o.fechaHoraFinalizacion <= :ahora
            order by o.fechaHoraFinalizacion desc, o.idOrden desc
            """)
    List<ActividadDato> findActividadFinalizada(@Param("ahora") LocalDateTime ahora,
                                              Pageable limite);

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    @Query("""
            select o.idOrden as id, o.fechaHoraEntregaReal as fecha
            from OrdenAtencion o where o.fechaHoraEntregaReal <= :ahora
            order by o.fechaHoraEntregaReal desc, o.idOrden desc
            """)
    List<ActividadDato> findActividadEntregada(@Param("ahora") LocalDateTime ahora,
                                             Pageable limite);
    @EntityGraph(attributePaths = {"cliente", "vehiculo", "recepcionista", "operario", "detalles", "detalles.servicio"})
    @Query("select distinct o from OrdenAtencion o where o.idOrden in :ids")
    List<OrdenAtencion> findPaginaConDetalle(@Param("ids") List<Integer> ids);

    @Query("select distinct d.servicio from DetalleOrden d")
    List<com.gatrix.sistemaGatrix.model.entity.Servicio> findServiciosEnOrdenes();
    interface AvisoProgramado {
        Integer getIdOrden();
        LocalDateTime getFechaHoraIngreso();
        String getNombreCliente();
    }

    @Query("""
            select count(o) from OrdenAtencion o
            where o.fechaHoraIngreso >= :desde and o.fechaHoraIngreso < :hasta
            """)
    long contarIngresosEnPeriodo(@Param("desde") LocalDateTime desde,
                                @Param("hasta") LocalDateTime hasta);

    @Query("""
            select count(o) from OrdenAtencion o where o.estado = :estado
            and o.fechaHoraIngreso >= :desde and o.fechaHoraIngreso < :hasta
            """)
    long contarEstadoEnPeriodo(@Param("estado") EstadoOrden estado,
                              @Param("desde") LocalDateTime desde,
                              @Param("hasta") LocalDateTime hasta);

    @Query("""
            select o.idOrden as idOrden, o.fechaHoraIngreso as fechaHoraIngreso,
                   c.nombreRazon as nombreCliente
            from OrdenAtencion o left join o.cliente c
            where o.estado = :estado and o.fechaHoraIngreso >= :desde and o.fechaHoraIngreso < :hasta
            order by o.fechaHoraIngreso asc
            """)
    List<AvisoProgramado> findAvisosProgramados(
            @Param("estado") EstadoOrden estado,
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta);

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

    @EntityGraph(attributePaths = {"cliente", "vehiculo", "recepcionista", "operario", "detalles", "detalles.servicio"})
    @Query("""
            select distinct o from OrdenAtencion o
            where o.estado = com.gatrix.sistemaGatrix.model.entity.EstadoOrden.FINALIZADA
              and not exists (select p.idPago from Pago p where p.ordenAtencion = o)
            order by o.fechaHoraIngreso desc
            """)
    List<OrdenAtencion> findPendientesPagoConDetalle();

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
            @Param("idEmpleado") Integer idEmpleado, Pageable limite
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrdenAtencion o where o.idOrden = :id and o.operario.idEmpleado = :actor")
    Optional<OrdenAtencion> findPropiaParaFinalizar(@Param("id") int id, @Param("actor") int actor);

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
