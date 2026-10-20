package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.MetodoPago;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MetodoPagoRepository extends JpaRepository<MetodoPago, Integer> {
    List<MetodoPago> findAllByOrderByNombreAsc();
}
