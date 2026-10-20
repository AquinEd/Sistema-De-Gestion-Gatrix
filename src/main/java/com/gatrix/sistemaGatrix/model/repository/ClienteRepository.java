package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Cliente;
import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Integer> {
    Optional<Cliente> findByTipoDocumentoAndNroDocumento(TipoDocumento tipoDocumento, String nroDocumento);
}
