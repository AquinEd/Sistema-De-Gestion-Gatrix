package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;
import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {
    interface AvisoStock {
        Integer getIdProducto();
        String getNombre();
        Integer getStock();
        Integer getMinimo();
    }

    @Query("select count(p) from Producto p where p.stock <= p.minimo")
    long contarBajoStock();

    @Query("""
            select p.idProducto as idProducto, p.nombre as nombre, p.stock as stock, p.minimo as minimo
            from Producto p where p.stock <= p.minimo order by p.stock asc
            """)
    List<AvisoStock> findAvisosBajoStock();

    List<Producto> findAllByOrderByNombreAsc();

    @Query("select p.categoria from Producto p order by p.nombre asc")
    List<String> findCategoriasEnOrdenDeNombre();

    @Query("select p.nombre from Producto p where :idExcluir is null or p.idProducto <> :idExcluir")
    List<String> findNombresExcluyendo(@Param("idExcluir") Integer idExcluir);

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
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.idProducto = :idProducto")
    Optional<Producto> findByIdParaMovimiento(
            @Param("idProducto") Integer idProducto
    );
}
