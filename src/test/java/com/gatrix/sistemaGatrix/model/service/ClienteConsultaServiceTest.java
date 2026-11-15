package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClienteConsultaServiceTest {
    final SesionManager sesion = new SesionManager();
    final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    final ClienteRepository clientes = mock(ClienteRepository.class);
    final VehiculoRepository vehiculos = mock(VehiculoRepository.class);
    final ClienteConsultaService servicio = new ClienteConsultaService(new AccesoService(sesion, usuarios), clientes, vehiculos);
    final ClienteResumen fila = new ClienteResumen(7, "Ana", TipoDocumento.CE, "Ab-123");

    void actor(Cargo cargo) {
        var usuario = Usuario.builder().idUsuario(1).activo(true)
                .empleado(Empleado.builder().activo(true).cargo(cargo).build()).build();
        sesion.setUsuarioActual(usuario);
        when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(usuario));
    }

    @ParameterizedTest @EnumSource(Cargo.class)
    void permisosAntesDeRepositoriosEnCadaOperacion(Cargo cargo) {
        actor(cargo);
        if (cargo == Cargo.OPERARIO) {
            assertThrows(AccesoDenegadoException.class, () -> servicio.buscar("", 0));
            assertThrows(AccesoDenegadoException.class, () -> servicio.detalle(7));
            verifyNoInteractions(clientes, vehiculos);
        } else {
            when(clientes.consultarPagina("%", "%", PageRequest.of(0, 15))).thenReturn(Page.empty());
            assertTrue(servicio.buscar("", 0).isEmpty());
            when(clientes.consultarDetalle(7)).thenReturn(Optional.of(new ClienteDetalle(7,"Ana",TipoDocumento.CE,"Ab-123","900000001",null)));
            when(vehiculos.consultarPorCliente(7)).thenReturn(List.of());
            assertTrue(servicio.detalle(7).vehiculos().isEmpty());
        }
    }

    @Test void sesionAusenteEliminadaODesactivadaNoConsulta() {
        assertThrows(SesionInvalidaException.class, () -> servicio.buscar("",0));
        assertThrows(SesionInvalidaException.class, () -> servicio.detalle(7));
        actor(Cargo.ADMINISTRADOR);
        when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.empty());
        assertThrows(SesionInvalidaException.class, () -> servicio.detalle(7));
        actor(Cargo.ADMINISTRADOR);
        sesion.getUsuarioActual().getEmpleado().setActivo(false);
        assertThrows(SesionInvalidaException.class, () -> servicio.buscar("",0));
        verifyNoInteractions(clientes, vehiculos);
    }

    @Test void normalizaBusquedaEscapaComodinesYDelegaPaginacionConConteo() {
        actor(Cargo.RECEPCIONISTA);
        when(clientes.consultarPagina("%ana !%!_!! prueba%", "%ana  !%!_!! prueba%", PageRequest.of(1,15)))
                .thenReturn(new PageImpl<>(List.of(fila), PageRequest.of(1,15),16));
        var pagina = servicio.buscar("  ANA  %_! Prueba  ",1);
        assertEquals(List.of(fila), pagina.getContent());
        assertEquals(16, pagina.getTotalElements());
        assertEquals(2, pagina.getTotalPages());
        verifyNoInteractions(vehiculos);
        verify(clientes).consultarPagina("%ana !%!_!! prueba%", "%ana  !%!_!! prueba%", PageRequest.of(1,15));
        verifyNoMoreInteractions(clientes);
    }

    @Test void refrescoAcotaPaginaEliminadaYVacioNoCargaTodo() {
        actor(Cargo.ADMINISTRADOR);
        when(clientes.consultarPagina("%123%","%123%",PageRequest.of(4,15)))
                .thenReturn(new PageImpl<>(List.of(),PageRequest.of(4,15),16));
        when(clientes.consultarPagina("%123%","%123%",PageRequest.of(1,15)))
                .thenReturn(new PageImpl<>(List.of(fila),PageRequest.of(1,15),16));
        assertEquals(1,servicio.buscar("123",4).getNumber());
        when(clientes.consultarPagina("%", "%", PageRequest.of(0,15))).thenReturn(Page.empty(PageRequest.of(0,15)));
        assertEquals(0, servicio.buscar(null,-1).getTotalElements());
        verify(clientes,never()).findAll();
    }

    @Test void detalleInexistenteNoConsultaVehiculosYNoReutilizaFichaAnterior() {
        actor(Cargo.ADMINISTRADOR);
        var cliente = new ClienteDetalle(7,"Ana",TipoDocumento.CE,"Ab-123","900000001",null);
        var vehiculo = new VehiculoResumen(3,"ABC-123","Marca",null,null,null);
        when(clientes.consultarDetalle(7)).thenReturn(Optional.of(cliente));
        when(vehiculos.consultarPorCliente(7)).thenReturn(List.of(vehiculo));
        var ficha = servicio.detalle(7);
        assertEquals(cliente,ficha.cliente());
        assertEquals(List.of(vehiculo),ficha.vehiculos());
        assertThrows(UnsupportedOperationException.class, () -> ficha.vehiculos().clear());
        when(clientes.consultarDetalle(8)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> servicio.detalle(8));
        verify(vehiculos,never()).consultarPorCliente(8);
        assertThrows(IllegalArgumentException.class, () -> servicio.detalle(null));
        verify(clientes,never()).save(any());
        verify(vehiculos,never()).save(any());
    }

    @Test void dtoSoloContienenCamposDeLecturaYTransaccionEsSoloLectura() {
        assertEquals(List.of("id","nombreRazon","tipoDocumento","nroDocumento"), nombres(ClienteResumen.class));
        assertEquals(List.of("id","nombreRazon","tipoDocumento","nroDocumento","telefono","correo"), nombres(ClienteDetalle.class));
        assertEquals(List.of("id","placa","marca","modelo","color","tipoVehiculo"), nombres(VehiculoResumen.class));
        assertTrue(ClienteConsultaService.class.getAnnotation(org.springframework.transaction.annotation.Transactional.class).readOnly());
    }
    List<String> nombres(Class<?> tipo) { return Arrays.stream(tipo.getRecordComponents()).map(java.lang.reflect.RecordComponent::getName).toList(); }
}
