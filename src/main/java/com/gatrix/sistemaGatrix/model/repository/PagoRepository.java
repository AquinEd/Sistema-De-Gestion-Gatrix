package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Pago;
import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface PagoRepository extends JpaRepository<Pago, Integer> {
    @Query("""
            select new com.gatrix.sistemaGatrix.finanzas.reportes.IngresoReporte(
                p.idPago, p.ordenAtencion.idOrden, p.fechaHora, m.nombre, p.monto, p.nroOperacion)
            from Pago p join p.metodoPago m
            where p.estadoPago = :estado and p.fechaHora >= :desde and p.fechaHora < :hasta
            order by p.fechaHora, p.idPago
            """)
    List<com.gatrix.sistemaGatrix.finanzas.reportes.IngresoReporte> consultarIngresos(
            @Param("estado") EstadoPago estado, @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta);

    @Query("select coalesce(sum(p.monto), 0) from Pago p where p.estadoPago = :estado")
    BigDecimal sumarPorEstado(@Param("estado") EstadoPago estado);

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    @Query("""
            select p.idPago as id, p.fechaHora as fecha, p.ordenAtencion.idOrden as referencia
            from Pago p where p.estadoPago = :estado and p.fechaHora <= :ahora
            order by p.fechaHora desc, p.idPago desc
            """)
    List<ActividadDato> findActividad(@Param("estado") EstadoPago estado,
                                     @Param("ahora") LocalDateTime ahora,
                                     Pageable limite);
    @Query("""
            select coalesce(sum(p.monto), 0) from Pago p where p.estadoPago = :estado
            and p.fechaHora >= :desde and p.fechaHora < :hasta
            """)
    BigDecimal sumarEnPeriodo(@Param("estado") EstadoPago estado,
                             @Param("desde") LocalDateTime desde,
                             @Param("hasta") LocalDateTime hasta);

    boolean existsByOrdenAtencion_IdOrden(Integer idOrden);

    Optional<Pago> findByOrdenAtencion_IdOrden(Integer idOrden);

    @EntityGraph(attributePaths = {
            "ordenAtencion",
            "ordenAtencion.cliente",
            "metodoPago"
    })
    @Query("select p from Pago p order by p.fechaHora desc")
    List<Pago> findAllConDetalle();
}
