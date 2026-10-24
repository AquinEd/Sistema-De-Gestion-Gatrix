package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {
    List<Producto> findAllByOrderByNombreAsc();
    @Query("""
        SELECT COUNT(p) > 0
        FROM Producto p
        WHERE LOWER(TRIM(p.nombre)) = LOWER(TRIM(:nombre))
        """)
    boolean existeNombreNormalizado(
            @Param("nombre") String nombre
    );

    @Query("""
        SELECT COUNT(p) > 0
        FROM Producto p
        WHERE LOWER(TRIM(p.nombre)) = LOWER(TRIM(:nombre))
          AND p.idProducto <> :idExcluir
        """)
    boolean existeNombreNormalizadoExcluyendo(
            @Param("nombre") String nombre,
            @Param("idExcluir") Integer idExcluir
    );
}
