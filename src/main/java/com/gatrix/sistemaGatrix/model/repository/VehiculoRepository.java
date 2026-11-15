package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.model.entity.Vehiculo;
import com.gatrix.sistemaGatrix.model.service.VehiculoResumen;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    @Query("""
            select new com.gatrix.sistemaGatrix.model.service.VehiculoResumen(
                v.idVehiculo, v.placa, v.marca, v.modelo, v.color, v.tipoVehiculo)
            from Vehiculo v where v.cliente.idCliente = :id
            order by v.placa, v.idVehiculo
            """)
    List<VehiculoResumen> consultarPorCliente(@Param("id") Integer id);
}
