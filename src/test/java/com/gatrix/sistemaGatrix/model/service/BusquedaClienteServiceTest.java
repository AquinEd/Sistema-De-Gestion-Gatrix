package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusquedaClienteServiceTest {
    final ClienteRepository clientes = mock(ClienteRepository.class);
    final AccesoService acceso = mock(AccesoService.class);
    final AtencionService servicio = new AtencionService(mock(OrdenAtencionRepository.class),
            mock(DetalleOrdenRepository.class), mock(EmpleadoRepository.class), clientes,
            mock(VehiculoRepository.class), mock(ServicioRepository.class), mock(SesionManager.class),
            mock(PagoService.class), Clock.systemUTC(), acceso);

    Optional<Cliente> buscar(TipoDocumento tipo, String numero) {
        return servicio.buscarCliente(tipo, numero);
    }

    @Test void encuentraIdentidadExactaYNormalizaSoloExtremos() throws Throwable {
        Cliente cliente = Cliente.builder().idCliente(42).tipoDocumento(TipoDocumento.CE)
                .nroDocumento("Ab-123").build();
        when(clientes.findByTipoDocumentoAndNroDocumento(TipoDocumento.CE, "Ab-123"))
                .thenReturn(Optional.of(cliente));
        assertSame(cliente, buscar(TipoDocumento.CE, "  Ab-123  ").orElseThrow());
        var orden = inOrder(acceso, clientes);
        orden.verify(acceso).verificarAcceso(AccesoService.Modulo.ATENCION);
        orden.verify(clientes).findByTipoDocumentoAndNroDocumento(TipoDocumento.CE, "Ab-123");
        verifyNoMoreInteractions(clientes);
    }

    @Test void invalidosNoConsultan() {
        for (String numero : new String[]{null, "", "  ", "123", "abcdefgh"})
            assertThrows(IllegalArgumentException.class, () -> buscar(TipoDocumento.DNI, numero));
        assertThrows(IllegalArgumentException.class, () -> buscar(null, "12345678"));
        verifyNoInteractions(clientes);
    }

    @Test void inexistenteNoEsErrorTecnico() throws Throwable {
        when(clientes.findByTipoDocumentoAndNroDocumento(TipoDocumento.DNI, "12345678"))
                .thenReturn(Optional.empty());
        assertTrue(buscar(TipoDocumento.DNI, "12345678").isEmpty());
        when(clientes.findByTipoDocumentoAndNroDocumento(TipoDocumento.DNI, "12345678"))
                .thenThrow(new org.springframework.dao.DataAccessResourceFailureException("fallo"));
        assertThrows(org.springframework.dao.DataAccessResourceFailureException.class,
                () -> buscar(TipoDocumento.DNI, "12345678"));
    }

    @Test void denegacionOSesionInvalidaNoConsultan() {
        doThrow(new SesionInvalidaException("Sesión inválida"))
                .when(acceso).verificarAcceso(AccesoService.Modulo.ATENCION);
        assertThrows(SesionInvalidaException.class, () -> buscar(TipoDocumento.DNI, "12345678"));
        verifyNoInteractions(clientes);
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(Cargo.class)
    void permisosRealesPorCargo(Cargo cargo) {
        var sesion = new SesionManager();
        var usuarios = mock(UsuarioRepository.class);
        Usuario actor = Usuario.builder().idUsuario(8).activo(true)
                .empleado(Empleado.builder().cargo(cargo).activo(true).build()).build();
        sesion.setUsuarioActual(actor);
        when(usuarios.findActualConEmpleado(8)).thenReturn(Optional.of(actor));
        var real = new AtencionService(mock(OrdenAtencionRepository.class), mock(DetalleOrdenRepository.class),
                mock(EmpleadoRepository.class), clientes, mock(VehiculoRepository.class), mock(ServicioRepository.class),
                sesion, mock(PagoService.class), Clock.systemUTC(), new AccesoService(sesion, usuarios));
        if (cargo == Cargo.OPERARIO) {
            assertThrows(AccesoDenegadoException.class, () -> real.buscarCliente(TipoDocumento.DNI, "12345678"));
            verifyNoInteractions(clientes);
        } else {
            assertTrue(real.buscarCliente(TipoDocumento.DNI, "12345678").isEmpty());
            verify(clientes).findByTipoDocumentoAndNroDocumento(TipoDocumento.DNI, "12345678");
        }
        actor.setActivo(false);
        clearInvocations(clientes);
        assertThrows(SesionInvalidaException.class, () -> real.buscarCliente(TipoDocumento.DNI, "12345678"));
        verifyNoInteractions(clientes);
    }
}
