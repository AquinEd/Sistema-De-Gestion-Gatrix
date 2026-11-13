package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Pageable;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ActividadRecienteServiceTest {
    final LecturasVisibilidadTest.Datos f = new LecturasVisibilidadTest.Datos(Cargo.ADMINISTRADOR);
    final MovimientoInventarioRepository movimientos = f.beans.getBean(MovimientoInventarioRepository.class);
    final Clock clock = Clock.fixed(Instant.parse("2026-11-13T15:00:00Z"), ZoneId.of("America/Lima"));
    final LocalDateTime ahora = LocalDateTime.now(clock);
    final ActividadRecienteService servicio = new ActividadRecienteService(f.acceso, movimientos, f.pagoRepo, f.ordenRepo, clock);

    @ParameterizedTest @EnumSource(Cargo.class)
    void soloConsultaFuentesAutorizadasConCargoRecargado(Cargo cargo) {
        f.vigente.getEmpleado().setCargo(cargo);
        servicio.consultar();
        if (cargo == Cargo.RECEPCIONISTA) verifyNoInteractions(movimientos);
        else verify(movimientos).findActividad(eq(ahora), limite());
        if (cargo == Cargo.OPERARIO) verifyNoInteractions(f.pagoRepo, f.ordenRepo);
        else {
            verify(f.pagoRepo).findActividad(eq(EstadoPago.CONFIRMADO), eq(ahora), limite());
            verify(f.ordenRepo).findActividadFinalizada(eq(ahora), limite());
            verify(f.ordenRepo).findActividadEntregada(eq(ahora), limite());
        }
    }

    private Pageable limite() { return argThat(p -> p.getPageSize() == 8 && p.getOffset() == 0); }

    @Test void combinaHechosRealesConLimiteYDesempateEstable() {
        when(movimientos.findActividad(any(), any())).thenReturn(List.of(dato(1, ahora, TipoMovimiento.SALIDA), dato(2, ahora, TipoMovimiento.ENTRADA)));
        when(f.pagoRepo.findActividad(any(), any(), any())).thenReturn(List.of(dato(3, ahora.minusMinutes(1), null)));
        when(f.ordenRepo.findActividadFinalizada(any(), any())).thenReturn(
                java.util.stream.IntStream.rangeClosed(4, 11).mapToObj(i -> dato(i, ahora, null)).toList());
        when(f.ordenRepo.findActividadEntregada(any(), any())).thenReturn(List.of(dato(12, ahora, null)));
        var eventos = servicio.consultar();
        assertEquals(8, eventos.size());
        assertEquals(ActividadRecienteService.Tipo.ENTRADA, eventos.getFirst().tipo());
        assertEquals(ActividadRecienteService.Tipo.ENTREGA, eventos.get(1).tipo());
        assertEquals(List.of(11,10,9,8,7,6), eventos.subList(2,8).stream().map(ActividadRecienteService.Actividad::id).toList());
        assertEquals(eventos, servicio.consultar());
    }

    @Test void noInventaEventosYExcluyeFechasFuturasONulas() {
        assertTrue(servicio.consultar().isEmpty());
        when(f.ordenRepo.findActividadFinalizada(any(), any())).thenReturn(List.of(dato(1, ahora.plusDays(1), null), dato(2, null, null)));
        assertTrue(servicio.consultar().isEmpty());
        verify(f.ordenRepo, never()).findAllConDetalle();
    }

    @Test void cuentaDesactivadaNoConsultaDetalles() {
        f.vigente.setActivo(false);
        assertThrows(SesionInvalidaException.class, servicio::consultar);
        verifyNoInteractions(movimientos, f.ordenRepo, f.pagoRepo);
    }

    @Test void noEntregaDatosSiPermisosCambianDuranteConsulta() {
        when(movimientos.findActividad(any(), any())).thenAnswer(i -> {
            f.vigente.getEmpleado().setCargo(Cargo.OPERARIO);
            return List.of();
        });
        assertThrows(AccesoDenegadoException.class, servicio::consultar);
    }

    @Test void navegacionRevalidaYApuntaSolamenteAlModulo() {
        for (var tipo : ActividadRecienteService.Tipo.values()) {
            var evento = new ActividadRecienteService.Actividad(tipo, 1, ahora, "Orden #1");
            assertEquals("/views/modulos/" + tipo.modulo.name().toLowerCase(Locale.ROOT) + ".fxml", evento.recurso());
            assertDoesNotThrow(() -> servicio.verificarNavegacion(evento));
            f.vigente.getEmpleado().setCargo(tipo.modulo == AccesoService.Modulo.ALMACEN ? Cargo.RECEPCIONISTA : Cargo.OPERARIO);
            assertThrows(AccesoDenegadoException.class, () -> servicio.verificarNavegacion(evento));
            f.vigente.getEmpleado().setCargo(Cargo.ADMINISTRADOR);
        }
    }

    static ActividadDato dato(int id, LocalDateTime fecha, TipoMovimiento tipo) {
        return new ActividadDato() {
            public Integer getId() { return id; }
            public LocalDateTime getFecha() { return fecha; }
            public Integer getReferencia() { return id + 100; }
            public String getNombre() { return "Producto de prueba"; }
            public TipoMovimiento getTipo() { return tipo; }
        };
    }
}
