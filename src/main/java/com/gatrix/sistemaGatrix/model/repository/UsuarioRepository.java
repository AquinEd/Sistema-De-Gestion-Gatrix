package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    Optional<Usuario> findByNombreUsuario(String nombreUsuario);
    Optional<Usuario> findByEmpleado_IdEmpleado(Integer idEmpleado);

    @EntityGraph(attributePaths = "empleado")
    @Query("select u from Usuario u where u.idUsuario = :idUsuario")
    Optional<Usuario> findActualConEmpleado(@Param("idUsuario") Integer idUsuario);
}
