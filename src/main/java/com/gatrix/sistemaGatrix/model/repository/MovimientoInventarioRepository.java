package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.MovimientoInventario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import java.time.LocalDateTime;

import java.util.List;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, Integer> {
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    @Query("""
            select m.idMovimiento as id, m.fechaHora as fecha, p.idProducto as referencia,
                   p.nombre as nombre, m.tipo as tipo
            from MovimientoInventario m join m.producto p
            where m.fechaHora <= :ahora
            order by m.fechaHora desc, m.tipo asc, m.idMovimiento desc
            """)
    List<ActividadDato> findActividad(@Param("ahora") LocalDateTime ahora, Pageable limite);

    @EntityGraph(attributePaths = "producto")
    List<MovimientoInventario> findByProducto_IdProductoOrderByFechaHoraDesc(Integer idProducto);
}
