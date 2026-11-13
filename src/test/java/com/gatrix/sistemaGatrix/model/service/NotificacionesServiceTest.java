package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Contratos de consulta con mocks: no demuestra ejecución SQL ni aislamiento PostgreSQL. */
class NotificacionesServiceTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-05T17:00:00Z"), ZoneId.of("America/Lima"));

    @ParameterizedTest @EnumSource(Cargo.class)
    void consultaSoloProyeccionesDelModuloAutorizado(Cargo cargo) {
        var f = new LecturasVisibilidadTest.Datos(cargo);
        var stock = mock(ProductoRepository.AvisoStock.class);
        var orden = mock(OrdenAtencionRepository.AvisoProgramado.class);
        when(f.productoRepo.findAvisosBajoStock()).thenReturn(List.of(stock));
        when(f.ordenRepo.findAvisosProgramados(any(), any(), any())).thenReturn(List.of(orden));
        var resumen = servicio(f).consultar();
        assertEquals(cargo == Cargo.RECEPCIONISTA ? List.of() : List.of(stock), resumen.inventario());
        assertEquals(cargo == Cargo.OPERARIO ? List.of() : List.of(orden), resumen.atencion());
        assertEquals(LocalDate.of(2026, 11, 5), resumen.hoy());
        if (cargo == Cargo.RECEPCIONISTA) verifyNoInteractions(f.productoRepo);
        else verify(f.productoRepo).findAvisosBajoStock();
        if (cargo == Cargo.OPERARIO) verifyNoInteractions(f.ordenRepo);
        else verify(f.ordenRepo).findAvisosProgramados(EstadoOrden.REGISTRADA,
                LocalDateTime.of(2026, 11, 5, 0, 0), LocalDateTime.of(2026, 11, 13, 0, 0));
        verify(f.productoRepo, never()).findAllByOrderByNombreAsc();
        verify(f.ordenRepo, never()).findAllConDetalle();
        assertThrows(UnsupportedOperationException.class, () -> resumen.inventario().add(stock));
    }

    @ParameterizedTest @EnumSource(Cargo.class)
    void indicadorRevalidaYUsaSoloAgregadosPermitidos(Cargo cargo) {
        var f = new LecturasVisibilidadTest.Datos(cargo);
        var servicio = servicio(f);
        when(f.productoRepo.contarBajoStock()).thenReturn(1L, 0L);
        when(f.ordenRepo.contarEstadoEnPeriodo(any(), any(), any()))
                .thenReturn(cargo == Cargo.RECEPCIONISTA ? 1L : 0L, 0L);
        assertTrue(servicio.hayPendientes());
        assertFalse(servicio.hayPendientes());
        if (cargo == Cargo.RECEPCIONISTA) verifyNoInteractions(f.productoRepo);
        if (cargo == Cargo.OPERARIO) verifyNoInteractions(f.ordenRepo);
        verify(f.productoRepo, never()).findAvisosBajoStock();
        verify(f.ordenRepo, never()).findAvisosProgramados(any(), any(), any());
    }

    enum Revocacion { SIN_SESION, CUENTA_INACTIVA, EMPLEADO_INACTIVO, ELIMINADA, SIN_CARGO }

    @ParameterizedTest @EnumSource(Revocacion.class)
    void rechazaSinConsultarDatosAnteRevocacion(Revocacion motivo) {
        var f = new LecturasVisibilidadTest.Datos(Cargo.ADMINISTRADOR);
        switch (motivo) {
            case SIN_SESION -> f.sesion.cerrarSesion();
            case CUENTA_INACTIVA -> f.vigente.setActivo(false);
            case EMPLEADO_INACTIVO -> f.vigente.getEmpleado().setActivo(false);
            case ELIMINADA -> when(f.usuarios.findActualConEmpleado(1)).thenReturn(Optional.empty());
            case SIN_CARGO -> f.vigente.getEmpleado().setCargo(null);
        }
        assertThrows(AccesoDenegadoException.class, () -> servicio(f).consultar());
        verifyNoInteractions(f.ordenRepo, f.productoRepo, f.pagoRepo);
    }

    @Test void cambioDeCargoSeAplicaALaSiguienteConsultaSinCache() {
        var f = new LecturasVisibilidadTest.Datos(Cargo.ADMINISTRADOR);
        var servicio = servicio(f);
        assertTrue(servicio.consultar().modulos().contains(Modulo.ATENCION));
        clearInvocations(f.ordenRepo, f.productoRepo);
        f.vigente.getEmpleado().setCargo(Cargo.OPERARIO);
        var resultado = servicio.consultar();
        assertFalse(resultado.modulos().contains(Modulo.ATENCION));
        assertTrue(resultado.modulos().contains(Modulo.ALMACEN));
        verifyNoInteractions(f.ordenRepo);
        verify(f.productoRepo).findAvisosBajoStock();
    }

    @Test void ingresosAgregadosNoAutorizanListadoDePagosAlOperario() {
        var f = new LecturasVisibilidadTest.Datos(Cargo.OPERARIO);
        when(f.pagoRepo.sumarEnPeriodo(any(), any(), any())).thenReturn(new BigDecimal("12.50"));
        assertEquals(new BigDecimal("12.50"), f.pagos.totalIngresosHoy());
        assertThrows(AccesoDenegadoException.class, f.pagos::listarPagos);
        LocalDate hoy = LocalDate.now();
        verify(f.pagoRepo).sumarEnPeriodo(EstadoPago.CONFIRMADO, hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
        verify(f.pagoRepo, never()).findAllConDetalle();
    }

    @Test void dashboardConservaValoresAgregadosYPermisoPropioTrasCerrarLosDetalles() {
        var f = new LecturasVisibilidadTest.Datos(Cargo.OPERARIO);
        when(f.ordenRepo.contarIngresosEnPeriodo(any(), any())).thenReturn(8L);
        when(f.ordenRepo.contarEstadoEnPeriodo(any(), any(), any())).thenReturn(3L);
        when(f.productoRepo.contarBajoStock()).thenReturn(2L);
        assertEquals(8, f.atencion.contarServiciosHoy());
        assertEquals(3, f.atencion.contarOrdenesProgramadasHoy());
        assertEquals(2, f.productos.contarProductosBajoStock());
        LocalDate hoy = LocalDate.now();
        verify(f.ordenRepo).contarIngresosEnPeriodo(hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
        verify(f.ordenRepo).contarEstadoEnPeriodo(EstadoOrden.REGISTRADA,
                hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay());
    }

    private NotificacionesService servicio(LecturasVisibilidadTest.Datos f) {
        return new NotificacionesService(f.acceso, f.productoRepo, f.ordenRepo, RELOJ);
    }
}
