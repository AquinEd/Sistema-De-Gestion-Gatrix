package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AtencionClientePersistenciaTest {
    final ClienteRepository clientes = mock(ClienteRepository.class);
    final VehiculoRepository vehiculos = mock(VehiculoRepository.class);
    final OrdenAtencionRepository ordenes = mock(OrdenAtencionRepository.class);
    final DetalleOrdenRepository detalles = mock(DetalleOrdenRepository.class);
    final EmpleadoRepository empleados = mock(EmpleadoRepository.class);
    final ServicioRepository catalogo = mock(ServicioRepository.class);
    final SesionManager sesion = new SesionManager();
    final AccesoService acceso = mock(AccesoService.class);
    final Clock reloj = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Lima"));
    final AtencionService servicio = new AtencionService(ordenes, detalles, empleados, clientes,
            vehiculos, catalogo, sesion, mock(PagoService.class), reloj, acceso);
    final Empleado operario = Empleado.builder().idEmpleado(2).cargo(Cargo.OPERARIO).activo(true).build();
    final Servicio lavado = Servicio.builder().idServicio(3).activo(true).precioBase(BigDecimal.TEN)
            .duracionEstimadaMinutos(30).build();
    final Cliente existente = Cliente.builder().idCliente(42).tipoDocumento(TipoDocumento.DNI)
            .nroDocumento("12345678").nombreRazon("Persistido").telefono("987654321").correo("original@ejemplo.com").build();

    @BeforeEach void preparar() {
        var actor = Empleado.builder().idEmpleado(1).cargo(Cargo.RECEPCIONISTA).activo(true).build();
        sesion.setUsuarioActual(Usuario.builder().empleado(actor).build());
        when(empleados.findById(1)).thenReturn(Optional.of(actor));
        when(empleados.findById(2)).thenReturn(Optional.of(operario));
        when(catalogo.findById(3)).thenReturn(Optional.of(lavado));
        when(clientes.save(any())).thenAnswer(i -> { Cliente c = i.getArgument(0); if (c.getIdCliente() == null) c.setIdCliente(99); return c; });
        when(vehiculos.save(any())).thenAnswer(i -> i.getArgument(0));
        when(ordenes.saveAndFlush(any())).thenAnswer(i -> { OrdenAtencion o = i.getArgument(0); o.setIdOrden(7); return o; });
    }

    OrdenAtencion guardar(Integer id, boolean flujoAnterior) {
        if (flujoAnterior) return servicio.guardarOrden(null, "Manual", TipoDocumento.DNI, " 12345678 ",
                "999999999", "manual@ejemplo.com", "ABC-123", "Toyota", "", "", "", LocalDateTime.now(reloj),
                null, operario, List.of(lavado), "", ModoEstimacion.AUTOMATICA);
        return servicio.guardarOrden(null, "Manual", TipoDocumento.DNI, " 12345678 ",
                "999999999", "manual@ejemplo.com", "ABC-123", "Toyota", "", "", "", LocalDateTime.now(reloj),
                null, operario, List.of(lavado), "", ModoEstimacion.AUTOMATICA, id);
    }

    @Test void guardarPropagaElFalloDeEscrituraDelDetalle() {
        var fallo = new org.springframework.dao.DataIntegrityViolationException("Detalle rechazado");
        when(detalles.saveAllAndFlush(anyList())).thenThrow(fallo);
        assertSame(fallo, assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> guardar(null, true)));
    }

    @Test void reutilizarPlacaNoEditaFichaMaestra() {
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        var auto = Vehiculo.builder().idVehiculo(9).cliente(existente).placa("ABC-123").marca("Original").build();
        when(vehiculos.findByPlacaIgnoreCase("ABC-123")).thenReturn(Optional.of(auto));
        assertSame(auto, guardar(42, false).getVehiculo());
        assertEquals("Original", auto.getMarca());
        verify(vehiculos, never()).save(any());
    }

    @Test void consultaExactaValidaContextoYDevuelveSoloFicha() {
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        var auto = Vehiculo.builder().cliente(existente).idVehiculo(9).placa("ABC-123").marca("Marca").build();
        when(vehiculos.readByPlacaIgnoreCase("ABC-123")).thenReturn(Optional.of(auto));
        when(vehiculos.findByPlacaIgnoreCase("ABC-123")).thenReturn(Optional.of(auto));
        var resultado = servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", " abc-123 ");
        assertEquals(9, resultado.getFirst().id());
        verify(vehiculos, never()).save(any());
        auto.setCliente(Cliente.builder().idCliente(43).build());
        var aviso = assertThrows(AtencionService.VehiculoDeOtroClienteException.class,
                () -> servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", "ABC-123"));
        assertEquals("La placa pertenece a un vehículo de otro cliente. Verifique el número de placa ingresado.", aviso.getMessage());
        assertEquals(aviso.getMessage(), assertThrows(AtencionService.VehiculoDeOtroClienteException.class,
                () -> guardar(42, false)).getMessage());
        verify(ordenes, never()).saveAndFlush(any());
    }

    @Test void listadoUsaElIdValidadoYPropagaElFalloTecnico() {
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        assertTrue(servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", "").isEmpty());
        verify(vehiculos).findByCliente_IdClienteOrderByPlaca(42);
        assertTrue(servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", "ABC-123").isEmpty());
        when(vehiculos.readByPlacaIgnoreCase("ABC-123")).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("fallo"));
        assertThrows(org.springframework.dao.DataAccessResourceFailureException.class,
                () -> servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", "ABC-123"));
    }

    @Test void filtroInvalidoEIdentidadIncompatibleNoConsultanVehiculos() {
        assertThrows(IllegalArgumentException.class, () -> servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", "ABC"));
        assertThrows(IllegalArgumentException.class, () -> servicio.consultarVehiculos(null, TipoDocumento.DNI, "12345678", ""));
        verifyNoInteractions(clientes, vehiculos);
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        assertThrows(IllegalArgumentException.class, () -> servicio.consultarVehiculos(42, TipoDocumento.DNI, "87654321", ""));
        verifyNoInteractions(vehiculos);
    }

    @Test void sesionInvalidaNoPuedeListar() {
        doThrow(new SesionInvalidaException("Sesión inválida")).when(acceso).verificarAcceso(AccesoService.Modulo.ATENCION);
        assertThrows(SesionInvalidaException.class, () -> servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", ""));
        verifyNoInteractions(clientes, vehiculos);
    }

    @Test void fichaHistoricaSinGuionSeMuestraYSeReutiliza() {
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        var historico = Vehiculo.builder().idVehiculo(9).placa("ABC123").cliente(existente).marca("Marca").build();
        when(vehiculos.readByPlacaIgnoreCase("ABC123")).thenReturn(Optional.of(historico));
        assertEquals("ABC-123", servicio.consultarVehiculos(42, TipoDocumento.DNI, "12345678", "abc123").getFirst().placa());
        when(vehiculos.findByPlacaIgnoreCase("ABC123")).thenReturn(Optional.of(historico));
        assertSame(historico, guardar(42, false).getVehiculo());
        verify(vehiculos, never()).save(any());
    }

    @Test void placaQueAhoraIdentificaOtraFilaRechazaElIdAnterior() {
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        when(vehiculos.findByPlacaIgnoreCase("ABC-123")).thenReturn(Optional.of(Vehiculo.builder()
                .idVehiculo(10).cliente(existente).placa("ABC-123").build()));
        assertThrows(IllegalArgumentException.class, () -> servicio.guardarOrden(null, "Manual", TipoDocumento.DNI,
                "12345678", "999999999", "", "ABC-123", "Marca", "", "", "", LocalDateTime.now(reloj), null,
                operario, List.of(lavado), "", ModoEstimacion.AUTOMATICA, 42, 9));
        verify(vehiculos, never()).save(any());
        verify(ordenes, never()).saveAndFlush(any());
    }

    @Test void caracterizacionFlujoAnteriorCreaClienteNuevo() {
        var orden = guardar(null, true);
        assertEquals(99, orden.getCliente().getIdCliente());
        assertEquals("12345678", orden.getCliente().getNroDocumento());
        verify(clientes).save(orden.getCliente());
    }

    @Test void caracterizacionFlujoAnteriorReutilizaYActualizaExistente() {
        when(clientes.findByTipoDocumentoAndNroDocumento(TipoDocumento.DNI, "12345678"))
                .thenReturn(Optional.of(existente));
        var orden = guardar(null, true);
        assertSame(existente, orden.getCliente());
        assertEquals("Manual", existente.getNombreRazon());
        verify(clientes).save(existente);
    }

    @Test void clienteRecuperadoConservaIdentidadSinDuplicarNiActualizarFicha() {
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        var orden = guardar(42, false);
        assertSame(existente, orden.getCliente());
        assertSame(existente, orden.getVehiculo().getCliente());
        assertEquals("Persistido", existente.getNombreRazon());
        assertEquals("987654321", existente.getTelefono());
        assertEquals("original@ejemplo.com", existente.getCorreo());
        verify(clientes, never()).save(any());
        verify(clientes, never()).findByTipoDocumentoAndNroDocumento(any(), anyString());
        verify(detalles).saveAllAndFlush(anyList());
    }

    @Test void idDeOtroDocumentoNoSeReutilizaNiEscribe() {
        existente.setNroDocumento("87654321");
        when(clientes.findById(42)).thenReturn(Optional.of(existente));
        assertThrows(IllegalArgumentException.class, () -> guardar(42, false));
        verify(clientes, never()).save(any()); verifyNoInteractions(vehiculos, detalles);
        verify(ordenes, never()).saveAndFlush(any());
    }

    @Test void clienteEliminadoNoSeRecrea() {
        assertThrows(IllegalArgumentException.class, () -> guardar(42, false));
        verify(clientes, never()).save(any()); verifyNoInteractions(vehiculos, detalles);
    }

    @Test void sobrecargaNoEludePermisos() {
        doThrow(new AccesoDenegadoException("Sin permiso")).when(acceso).verificarAcceso(AccesoService.Modulo.ATENCION);
        assertThrows(AccesoDenegadoException.class, () -> guardar(42, false));
        verifyNoInteractions(clientes, vehiculos, empleados, catalogo, ordenes, detalles);
    }
}
