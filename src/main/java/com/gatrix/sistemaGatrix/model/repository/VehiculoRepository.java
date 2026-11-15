package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Vehiculo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface VehiculoRepository extends JpaRepository<Vehiculo, Integer> {
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<Vehiculo> findByPlacaIgnoreCase(String placa);
    Optional<Vehiculo> readByPlacaIgnoreCase(String placa);
    List<Vehiculo> findByCliente_IdClienteOrderByPlaca(Integer idCliente);
}
