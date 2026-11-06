package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Pago;
import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface PagoRepository extends JpaRepository<Pago, Integer> {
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
