package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Pago;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PagoRepository extends JpaRepository<Pago, Integer> {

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
