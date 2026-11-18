package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.SesionManager;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AtencionEdicionTest {

    @Test
    void cambiarDocumentoYPlacaNoSobrescribeDatosDeClientesOVehiculosAnteriores() {
        OrdenAtencionRepository ordenes = mock(OrdenAtencionRepository.class);
        DetalleOrdenRepository detalles = mock(DetalleOrdenRepository.class);
        EmpleadoRepository empleados = mock(EmpleadoRepository.class);
        ClienteRepository clientes = mock(ClienteRepository.class);
        VehiculoRepository vehiculos = mock(VehiculoRepository.class);
        ServicioRepository servicios = mock(ServicioRepository.class);
        PagoService pagos = mock(PagoService.class);
        AtencionService servicio = new AtencionService(ordenes, detalles, empleados, clientes,
                vehiculos, servicios, mock(SesionManager.class), pagos, Clock.systemDefaultZone(), mock(AccesoService.class));

        Cliente anterior = Cliente.builder().idCliente(1).nombreRazon("Cliente anterior")
                .tipoDocumento(TipoDocumento.DNI).nroDocumento("11111111").build();
        Vehiculo autoAnterior = Vehiculo.builder().idVehiculo(3).cliente(anterior)
                .placa("OLD123").marca("Marca anterior").build();
        Empleado recepcionista = Empleado.builder().idEmpleado(1).cargo(Cargo.RECEPCIONISTA).activo(true).build();
        Empleado operario = Empleado.builder().idEmpleado(2).cargo(Cargo.OPERARIO).activo(true).build();
        Servicio lavado = Servicio.builder().idServicio(10).nombre("Lavado")
                .activo(true).duracionEstimadaMinutos(30).precioBase(new BigDecimal("30.00")).build();
        OrdenAtencion orden = OrdenAtencion.builder().idOrden(5).cliente(anterior)
                .vehiculo(autoAnterior).recepcionista(recepcionista).operario(operario)
                .estado(EstadoOrden.EN_PROCESO).build();

        when(ordenes.findByIdParaEntrega(5)).thenReturn(Optional.of(orden));
        when(clientes.findByTipoDocumentoAndNroDocumento(TipoDocumento.DNI, "22222222"))
                .thenReturn(Optional.empty());
        when(clientes.save(any())).thenAnswer(inv -> {
            Cliente nuevo = inv.getArgument(0);
            nuevo.setIdCliente(9);
            return nuevo;
        });
        when(vehiculos.findByPlacaIgnoreCase("NEW123")).thenReturn(Optional.empty());
        when(vehiculos.save(any())).thenAnswer(inv -> {
            Vehiculo nuevo = inv.getArgument(0);
            nuevo.setIdVehiculo(10);
            return nuevo;
        });
        when(empleados.findById(2)).thenReturn(Optional.of(operario));
        when(servicios.findById(10)).thenReturn(Optional.of(lavado));
        when(ordenes.saveAndFlush(orden)).thenReturn(orden);

        servicio.guardarOrden(orden, "Cliente nuevo", TipoDocumento.DNI, "22222222",
                "999999999", null, "NEW123", "Marca nueva", null, null, null,
                LocalDateTime.now(), null, operario, List.of(lavado), null, com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion.CONSERVAR);

        assertAll(
                () -> assertEquals("11111111", anterior.getNroDocumento()),
                () -> assertEquals("Cliente anterior", anterior.getNombreRazon()),
                () -> assertEquals("OLD123", autoAnterior.getPlaca()),
                () -> assertEquals("Marca anterior", autoAnterior.getMarca()),
                () -> assertEquals("22222222", orden.getCliente().getNroDocumento()),
                () -> assertEquals("NEW123", orden.getVehiculo().getPlaca())
        );
        verify(detalles).deleteByOrdenAtencion_IdOrden(5);
        verify(detalles).saveAllAndFlush(any());
    }
}
