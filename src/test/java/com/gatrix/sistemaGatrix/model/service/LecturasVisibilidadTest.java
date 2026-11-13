package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import java.time.Clock;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LecturasVisibilidadTest {
    @Test
    void recepcionistaNoPuedeObtenerCatalogoCompletoDeAlmacen() {
        var f = new Datos(Cargo.RECEPCIONISTA);
        assertThrows(AccesoDenegadoException.class, f.productos::listarProductos);
        verifyNoInteractions(f.productoRepo);
    }

    @Test
    void operarioNoPuedeObtenerOrdenesCompletas() {
        var f = new Datos(Cargo.OPERARIO);
        assertThrows(AccesoDenegadoException.class, f.atencion::listarOrdenes);
        assertThrows(AccesoDenegadoException.class, () -> f.atencion.consultar(
                new com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Filtro(
                        com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Periodo.TODAS,"",null,null),false,0,5));
        assertThrows(AccesoDenegadoException.class,f.atencion::serviciosEnOrdenes);
        verifyNoInteractions(f.ordenRepo);
    }

    @ParameterizedTest @EnumSource(Cargo.class)
    void dashboardConservaAgregadosSinRecuperarEntidadesDetalladas(Cargo cargo) {
        var f = new Datos(cargo);
        assertDoesNotThrow(f.atencion::contarServiciosHoy);
        assertDoesNotThrow(f.atencion::contarOrdenesProgramadasHoy);
        assertDoesNotThrow(f.productos::contarProductosBajoStock);
        assertDoesNotThrow(f.pagos::totalIngresosHoy);
        verify(f.ordenRepo, never()).findAllConDetalle();
        verify(f.productoRepo, never()).findAll();
        verify(f.pagoRepo, never()).findAllConDetalle();
    }

    static class Datos {
        final DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        final SesionManager sesion = new SesionManager();
        final UsuarioRepository usuarios = repo(UsuarioRepository.class);
        final OrdenAtencionRepository ordenRepo = repo(OrdenAtencionRepository.class);
        final ProductoRepository productoRepo = repo(ProductoRepository.class);
        final PagoRepository pagoRepo = repo(PagoRepository.class);
        final Usuario vigente;
        final AccesoService acceso;
        final AtencionService atencion;
        final ProductoService productos;
        final PagoService pagos;

        Datos(Cargo cargo) {
            vigente = Usuario.builder().idUsuario(1).activo(true)
                    .empleado(Empleado.builder().activo(true).cargo(cargo).build()).build();
            // La sesión simula privilegios antiguos de administrador.
            sesion.setUsuarioActual(Usuario.builder().idUsuario(1).activo(true)
                    .empleado(Empleado.builder().activo(true).cargo(Cargo.ADMINISTRADOR).build()).build());
            when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(vigente));
            acceso = new AccesoService(sesion, usuarios);
            beans.registerSingleton("sesion", sesion);
            beans.registerSingleton("acceso", acceso);
            beans.registerSingleton("clock", Clock.systemDefaultZone());
            repo(DetalleOrdenRepository.class);
            repo(EmpleadoRepository.class);
            repo(ClienteRepository.class);
            repo(VehiculoRepository.class);
            repo(ServicioRepository.class);
            repo(MetodoPagoRepository.class);
            repo(MovimientoInventarioRepository.class);
            pagos = crear(PagoService.class);
            beans.registerSingleton("pagos", pagos);
            productos = crear(ProductoService.class);
            beans.registerSingleton("productos", productos);
            atencion = crear(AtencionService.class);
            beans.registerSingleton("atencion", atencion);
        }

        <T> T repo(Class<T> tipo) {
            T doble = mock(tipo);
            beans.registerSingleton(tipo.getSimpleName(), doble);
            return doble;
        }

        <T> T crear(Class<T> tipo) {
            return tipo.cast(beans.autowire(tipo, DefaultListableBeanFactory.AUTOWIRE_CONSTRUCTOR, false));
        }
    }
}
