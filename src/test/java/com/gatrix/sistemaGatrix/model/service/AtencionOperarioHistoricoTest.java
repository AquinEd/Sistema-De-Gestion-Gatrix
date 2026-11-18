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

class AtencionOperarioHistoricoTest {

    private final OrdenAtencionRepository ordenes = mock(OrdenAtencionRepository.class);
    private final DetalleOrdenRepository detalles = mock(DetalleOrdenRepository.class);
    private final EmpleadoRepository empleados = mock(EmpleadoRepository.class);
    private final ClienteRepository clientes = mock(ClienteRepository.class);
    private final VehiculoRepository vehiculos = mock(VehiculoRepository.class);
    private final ServicioRepository servicios = mock(ServicioRepository.class);
    private final SesionManager sesion = mock(SesionManager.class);
    private final PagoService pagos = mock(PagoService.class);

    private final AtencionService servicio = new AtencionService(
            ordenes, detalles, empleados, clientes, vehiculos, servicios,
            sesion, pagos, Clock.systemDefaultZone(), mock(AccesoService.class)
    );

    @Test
    void conservaOperarioHistoricoAunqueHayaCambiadoDeCargoYEsteInactivo() {
        Empleado historico = empleado(2, Cargo.RECEPCIONISTA, false);
        OrdenAtencion orden = ordenExistente(historico);
        Servicio lavado = lavado();

        when(ordenes.findByIdParaEntrega(10)).thenReturn(Optional.of(orden));
        when(empleados.findById(2)).thenReturn(Optional.of(historico));
        when(servicios.findById(5)).thenReturn(Optional.of(lavado));
        when(clientes.findByTipoDocumentoAndNroDocumento(TipoDocumento.DNI, "12345678"))
                .thenReturn(Optional.of(orden.getCliente()));
        when(clientes.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));
        when(vehiculos.findByPlacaIgnoreCase("ABC123"))
                .thenReturn(Optional.of(orden.getVehiculo()));
        when(vehiculos.save(any(Vehiculo.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ordenes.saveAndFlush(any(OrdenAtencion.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        OrdenAtencion guardada = editar(orden, historico, lavado);

        assertEquals(2, guardada.getOperario().getIdEmpleado());
        assertEquals(Cargo.RECEPCIONISTA, guardada.getOperario().getCargo());
        verify(ordenes).saveAndFlush(orden);
        verify(detalles).saveAllAndFlush(any());
    }

    @Test
    void rechazaReasignarUnaOrdenHistoricaAEmpleadoDeOtroCargo() {
        Empleado historico = empleado(2, Cargo.OPERARIO, true);
        Empleado reemplazo = empleado(3, Cargo.RECEPCIONISTA, true);
        OrdenAtencion orden = ordenExistente(historico);
        when(ordenes.findByIdParaEntrega(10)).thenReturn(Optional.of(orden));
        when(empleados.findById(3)).thenReturn(Optional.of(reemplazo));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> editar(orden, reemplazo, lavado())
        );

        assertEquals("Selecciona un operario activo.", error.getMessage());
        verify(ordenes, never()).saveAndFlush(any());
        verify(clientes, never()).save(any());
        verify(vehiculos, never()).save(any());
    }

    @Test
    void rechazaReasignarUnaOrdenHistoricaAOperarioInactivo() {
        Empleado historico = empleado(2, Cargo.OPERARIO, true);
        Empleado reemplazo = empleado(3, Cargo.OPERARIO, false);
        OrdenAtencion orden = ordenExistente(historico);
        when(ordenes.findByIdParaEntrega(10)).thenReturn(Optional.of(orden));
        when(empleados.findById(3)).thenReturn(Optional.of(reemplazo));

        assertThrows(IllegalArgumentException.class,
                () -> editar(orden, reemplazo, lavado()));
        verify(ordenes, never()).saveAndFlush(any());
    }

    private OrdenAtencion editar(OrdenAtencion editando, Empleado operario, Servicio servicio) {
        return this.servicio.guardarOrden(
                editando, "Ana Mendoza", TipoDocumento.DNI, "12345678",
                "999999999", null, "ABC123", "Toyota", null, null, null,
                LocalDateTime.now(), null, operario, List.of(servicio), null, com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion.CONSERVAR
        );
    }

    private Empleado empleado(int id, Cargo cargo, boolean activo) {
        return Empleado.builder()
                .idEmpleado(id)
                .dni(String.format("%08d", id))
                .nombres("Trabajador")
                .apellidos("Prueba")
                .cargo(cargo)
                .activo(activo)
                .build();
    }

    private OrdenAtencion ordenExistente(Empleado operario) {
        Cliente cliente = Cliente.builder()
                .idCliente(4)
                .nombreRazon("Ana Mendoza")
                .tipoDocumento(TipoDocumento.DNI)
                .nroDocumento("12345678")
                .telefono("999999999")
                .build();
        Vehiculo vehiculo = Vehiculo.builder()
                .idVehiculo(7)
                .cliente(cliente)
                .placa("ABC123")
                .marca("Toyota")
                .build();
        return OrdenAtencion.builder()
                .idOrden(10)
                .cliente(cliente)
                .vehiculo(vehiculo)
                .recepcionista(empleado(1, Cargo.ADMINISTRADOR, true))
                .operario(operario)
                .estado(EstadoOrden.EN_PROCESO)
                .fechaHoraIngreso(LocalDateTime.now().minusDays(1))
                .build();
    }

    private Servicio lavado() {
        return Servicio.builder()
                .idServicio(5)
                .nombre("Lavado")
                .duracionEstimadaMinutos(30).precioBase(new BigDecimal("30.00"))
                .activo(true)
                .build();
    }
}
