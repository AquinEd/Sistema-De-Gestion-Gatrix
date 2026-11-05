package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.DetalleOrden;
import com.gatrix.sistemaGatrix.model.entity.DetalleOrdenId;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DetalleOrdenRepository extends JpaRepository<DetalleOrden, DetalleOrdenId> {
    void deleteByOrdenAtencion_IdOrden(Integer idOrden);

    @EntityGraph(attributePaths = "servicio")
    List<DetalleOrden> findByOrdenAtencion_IdOrdenOrderByServicio_NombreAsc(Integer idOrden);
}
