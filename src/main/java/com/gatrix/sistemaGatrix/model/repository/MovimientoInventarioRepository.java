package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.MovimientoInventario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Integer> {

    @EntityGraph(attributePaths = "producto")
    List<MovimientoInventario> findByProducto_IdProductoOrderByFechaHoraDesc(Integer idProducto);
}
