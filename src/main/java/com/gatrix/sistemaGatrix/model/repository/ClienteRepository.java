package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Cliente;
import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;
import com.gatrix.sistemaGatrix.model.service.ClienteResumen;
import com.gatrix.sistemaGatrix.model.service.ClienteDetalle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Integer> {
    Optional<Cliente> findByTipoDocumentoAndNroDocumento(TipoDocumento tipoDocumento, String nroDocumento);

    @Query(value = """
            select new com.gatrix.sistemaGatrix.model.service.ClienteResumen(
                c.idCliente, c.nombreRazon, c.tipoDocumento, c.nroDocumento)
            from Cliente c
            where lower(c.nombreRazon) like :nombre escape '!'
               or lower(c.nroDocumento) like :documento escape '!'
            order by lower(c.nombreRazon), c.idCliente
            """, countQuery = """
            select count(c) from Cliente c
            where lower(c.nombreRazon) like :nombre escape '!'
               or lower(c.nroDocumento) like :documento escape '!'
            """)
    Page<ClienteResumen> consultarPagina(@Param("nombre") String nombre,
                                         @Param("documento") String documento, Pageable pagina);

    @Query("""
            select new com.gatrix.sistemaGatrix.model.service.ClienteDetalle(
                c.idCliente, c.nombreRazon, c.tipoDocumento, c.nroDocumento, c.telefono, c.correo)
            from Cliente c where c.idCliente = :id
            """)
    Optional<ClienteDetalle> consultarDetalle(@Param("id") Integer id);
}
