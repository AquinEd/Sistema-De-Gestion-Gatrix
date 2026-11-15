package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MisAtencionesTest {
    final Clock clock = Clock.fixed(Instant.parse("2026-11-15T15:00:00Z"), ZoneId.of("America/Lima"));
    final SesionManager sesion = new SesionManager();
    final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    final AccesoService acceso = new AccesoService(sesion, usuarios);
    final TrabajosAsignadosRepository trabajos = mock(TrabajosAsignadosRepository.class);
    final OrdenAtencionRepository ordenes = mock(OrdenAtencionRepository.class);
    final AtencionService atencion = new AtencionService(ordenes, null, null, null, null, null, sesion, null, clock, acceso);
    final MisAtencionesService servicio = new MisAtencionesService(acceso, trabajos, ordenes, atencion, clock);
    final TrabajoAsignado fila = new TrabajoAsignado(47, LocalDateTime.now(clock), null, null, "ABC-123", "Lavado", EstadoOrden.EN_PROCESO);
    final Filtro filtro = new Filtro(Periodo.HOY, "lavado", EstadoOrden.EN_PROCESO, null);

    private Empleado identificar(int clave) {
        var empleado = Empleado.builder().idEmpleado(clave).activo(true).cargo(Cargo.OPERARIO).nombres("Luis").build();
        var usuario = Usuario.builder().idUsuario(clave + 90).activo(true).empleado(empleado).build();
        when(usuarios.findActualConEmpleado(usuario.getIdUsuario())).thenReturn(Optional.of(usuario));
        sesion.setUsuarioActual(Usuario.builder().idUsuario(usuario.getIdUsuario()).build());
        return empleado;
    }

    @Test void asignacionRevocadaNoConsultaDetalleNiGuarda() {
        identificar(3);
        when(ordenes.findPropiaParaFinalizar(47, 3)).thenReturn(Optional.empty());

        assertThrows(AccesoDenegadoException.class,
                () -> servicio.finalizar(fila, sesion.getUsuarioActual()));

        verify(ordenes).findPropiaParaFinalizar(47, 3);
        verifyNoMoreInteractions(ordenes);
        verifyNoInteractions(trabajos);
    }
    @Test void paginaYDetalleUsanEmpleadoPersistidoInclusoConNombresIguales() {
        identificar(3);
        when(trabajos.pagina(3, filtro, LocalDate.now(clock), 1, List.of())).thenReturn(List.of(fila));
        when(trabajos.detalle(3, 47)).thenReturn(Optional.of(fila));
        assertEquals(List.of(fila), servicio.pagina(filtro, 1, List.of()));
        assertEquals(fila, servicio.detalle(47));
        identificar(4);
        var segunda = new TrabajoAsignado(78, fila.ingreso(), null, null, "DEF-456", "Lavado", fila.estado());
        when(trabajos.pagina(4, filtro, LocalDate.now(clock), 1, List.of())).thenReturn(List.of(segunda));
        assertEquals(List.of(segunda), servicio.pagina(filtro, 1, List.of()));
        assertThrows(AccesoDenegadoException.class, () -> servicio.detalle(47));
        verify(trabajos).pagina(4, filtro, LocalDate.now(clock), 1, List.of());
        identificar(5);
        assertTrue(servicio.pagina(filtro, 1, List.of()).isEmpty());
    }

    @Test void otrosCargosYEmpleadoSinClaveNoLleganAlRepositorio() {
        var empleado = identificar(3);
        for (var cargo : List.of(Cargo.ADMINISTRADOR, Cargo.RECEPCIONISTA)) {
            empleado.setCargo(cargo);
            assertThrows(AccesoDenegadoException.class, () -> servicio.pagina(filtro, 0, List.of()));
            assertThrows(AccesoDenegadoException.class, () -> servicio.detalle(47));
            assertThrows(AccesoDenegadoException.class, () -> servicio.finalizar(fila, sesion.getUsuarioActual()));
        }
        empleado.setCargo(Cargo.OPERARIO);
        empleado.setIdEmpleado(null);
        assertThrows(SesionInvalidaException.class, () -> servicio.detalle(47));
        verifyNoInteractions(trabajos, ordenes);
    }

    @Test void confirmacionDeOtraSesionCaducaAntesDeBloquear() {
        identificar(3);
        var anterior = sesion.getUsuarioActual();
        identificar(4);
        assertThrows(AccesoDenegadoException.class, () -> servicio.finalizar(fila, anterior));
        verifyNoInteractions(ordenes, trabajos);
    }

    @Test void revocacionImpideTodaOperacionAntesDeConsultarNegocio() {
        identificar(3).setActivo(false);
        assertThrows(SesionInvalidaException.class, () -> servicio.pagina(filtro, 0, List.of()));
        assertThrows(SesionInvalidaException.class, () -> servicio.detalle(47));
        assertThrows(SesionInvalidaException.class, () -> servicio.finalizar(fila, sesion.getUsuarioActual()));
        verifyNoInteractions(trabajos, ordenes);
    }

    @Test void reasignacionYCambioDeTrabajoRechazadosBajoBloqueo() {
        var propio = identificar(3);
        var orden = OrdenAtencion.builder().idOrden(47).operario(Empleado.builder().idEmpleado(4).build()).build();
        when(ordenes.findPropiaParaFinalizar(47, 3)).thenReturn(Optional.of(orden));
        assertThrows(AccesoDenegadoException.class, () -> servicio.finalizar(fila, sesion.getUsuarioActual()));
        verifyNoInteractions(trabajos);
        orden.setOperario(propio);
        when(trabajos.detalle(3,47)).thenReturn(Optional.of(new TrabajoAsignado(47, fila.ingreso(), null, null,
                fila.placa(), "Otro trabajo", fila.estado())));
        assertThrows(IllegalArgumentException.class, () -> servicio.finalizar(fila, sesion.getUsuarioActual()));
        verify(ordenes, never()).save(any());
    }

    @Test void transicionCompartidaRechazaSegundoIntentoYConservaLaEntrega() {
        var orden = OrdenAtencion.builder().idOrden(47).operario(identificar(3)).estado(fila.estado())
                .fechaHoraIngreso(fila.ingreso()).build();
        when(ordenes.findPropiaParaFinalizar(47, 3)).thenReturn(Optional.of(orden));
        when(trabajos.detalle(3,47)).thenReturn(Optional.of(fila));
        servicio.finalizar(fila, sesion.getUsuarioActual());
        assertEquals(EstadoOrden.FINALIZADA, orden.getEstado());
        assertEquals(LocalDateTime.now(clock), orden.getFechaHoraFinalizacion());
        assertNull(orden.getFechaHoraEntregaReal());
        assertThrows(IllegalArgumentException.class, () -> servicio.finalizar(fila, sesion.getUsuarioActual()));
        verify(ordenes).save(orden);
    }
}
