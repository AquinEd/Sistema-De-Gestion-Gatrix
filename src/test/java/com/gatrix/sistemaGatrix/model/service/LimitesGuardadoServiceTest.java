package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Contrato del SQL V4.6 con repositorios simulados; no prueba persistencia real. */
class LimitesGuardadoServiceTest {
    @Test void productoRechazaNombreSobre120AntesDeEscribir() {
        var f = new ProductoFixture();
        f.producto.setNombre("n".repeat(121));
        assertThrows(IllegalArgumentException.class, () -> f.service.guardarProducto(f.producto));
        verify(f.productos, never()).saveAndFlush(any());
    }

    @ParameterizedTest @ValueSource(strings = {"10000000000.00", "1.001", "1E+10"})
    void productoRechazaCostoNoRepresentable(String costo) {
        var f = new ProductoFixture();
        f.producto.setCosto(new BigDecimal(costo));
        assertThrows(IllegalArgumentException.class, () -> f.service.guardarProducto(f.producto));
        verify(f.productos, never()).saveAndFlush(any());
    }

    @ParameterizedTest @ValueSource(strings = {"0", "9999999999.99", "1.2300", "1E+9"})
    void productoAdmiteCostoExactamenteRepresentableSinCambiarlo(String costo) {
        var f = new ProductoFixture();
        f.producto.setNombre("n".repeat(120));
        f.producto.setCategoria("c".repeat(60));
        f.producto.setProveedor("p".repeat(120));
        f.producto.setMinimo(Integer.MAX_VALUE);
        BigDecimal importe = new BigDecimal(costo);
        f.producto.setCosto(importe);
        assertSame(importe, f.service.guardarProducto(f.producto).getCosto());
    }

    @Test void movimientoRechazaMotivoLargoSinCambiarStock() {
        var f = new ProductoFixture();
        assertThrows(IllegalArgumentException.class, () -> f.service.registrarMovimiento(
                f.producto, TipoMovimiento.ENTRADA, 1, "m".repeat(251)));
        assertEquals(5, f.producto.getStock());
        verify(f.productos, never()).save(any());
        verifyNoInteractions(f.movimientos);
    }

    @Test void caracterizacionMovimientoAdmiteMotivoNuloYLimite250() {
        var f = new ProductoFixture();
        f.service.registrarMovimiento(f.producto, TipoMovimiento.ENTRADA, 1, null);
        f.service.registrarMovimiento(f.producto, TipoMovimiento.ENTRADA, 1, "m".repeat(250));
        verify(f.movimientos, times(2)).save(any());
    }

    static class ProductoFixture {
        final ProductoRepository productos = mock(ProductoRepository.class);
        final MovimientoInventarioRepository movimientos = mock(MovimientoInventarioRepository.class);
        final ProductoService service = new ProductoService(productos, movimientos, mock(AccesoService.class));
        final Producto producto = Producto.builder().idProducto(1).nombre("Producto").categoria("Catálogo")
                .stock(5).minimo(0).costo(BigDecimal.ONE).build();
        ProductoFixture() {
            when(productos.findByIdParaMovimiento(1)).thenReturn(Optional.of(producto));
            when(productos.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        }
    }

    @ParameterizedTest @ValueSource(strings = {"correo", "modelo", "color", "tipo", "documento", "telefono", "nombre", "marca", "observaciones"})
    void atencionRechazaFueraDeContratoAntesDeTodaEscritura(String campo) {
        var f = new AtencionFixture();
        f.datos.put(campo, switch (campo) {
            case "correo" -> "c".repeat(101);
            case "modelo" -> "m".repeat(51);
            case "color", "tipo" -> "c".repeat(31);
            case "documento" -> "c".repeat(16);
            case "telefono" -> "";
            case "nombre" -> "n".repeat(151);
            case "marca" -> "m".repeat(51);
            default -> "o".repeat(251);
        });
        assertThrows(IllegalArgumentException.class, f::guardar);
        f.sinEscrituras();
    }

    @ParameterizedTest @ValueSource(strings = {"100000000.00", "1.001"})
    void atencionRechazaTotalNoRepresentableInclusoConCatalogoSimuladoInvalido(String precio) {
        var f = new AtencionFixture();
        f.catalogo.getFirst().setPrecioBase(new BigDecimal(precio));
        assertThrows(IllegalArgumentException.class, f::guardar);
        f.sinEscrituras();
    }

    @Test void atencionRechazaSumaQueExcedeNumeric10_2() {
        var f = new AtencionFixture();
        f.catalogo.getFirst().setPrecioBase(new BigDecimal("99999999.99"));
        var segundo = Servicio.builder().idServicio(2).precioBase(BigDecimal.ONE)
                .activo(true).duracionEstimadaMinutos(1).build();
        f.catalogo.add(segundo);
        when(f.servicios.findById(2)).thenReturn(Optional.of(segundo));
        assertThrows(IllegalArgumentException.class, f::guardar);
        f.sinEscrituras();
    }

    @Test void atencionAdmiteLimitesExactosYOpcionalesNulos() {
        var f = new AtencionFixture();
        f.datos.putAll(Map.of("nombre", "n".repeat(150), "marca", "m".repeat(50),
                "documento", "c".repeat(15), "correo", "c".repeat(100), "modelo", "m".repeat(50),
                "color", "c".repeat(30), "tipo", "t".repeat(30), "observaciones", "o".repeat(250)));
        f.catalogo.getFirst().setPrecioBase(new BigDecimal("99999999.9900"));
        assertEquals(0, f.guardar().getTotal().compareTo(new BigDecimal("99999999.99")));
        for (String campo : List.of("correo", "modelo", "color", "tipo", "observaciones")) f.datos.put(campo, null);
        assertNotNull(f.guardar());
    }

    @Test void atencionRechazaIngresoAnteriorAlMargenSqlSoloEnAlta() {
        var f = new AtencionFixture();
        f.ingreso = LocalDateTime.now(f.clock).minusMinutes(1).minusNanos(1);
        assertThrows(IllegalArgumentException.class, f::guardar);
        f.sinEscrituras();
        f.ingreso = LocalDateTime.now(f.clock).minusMinutes(1);
        assertNotNull(f.guardar());
    }

    static class AtencionFixture {
        final Clock clock = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneOffset.UTC);
        LocalDateTime ingreso = LocalDateTime.now(clock);
        final OrdenAtencionRepository ordenes = mock(OrdenAtencionRepository.class);
        final DetalleOrdenRepository detalles = mock(DetalleOrdenRepository.class);
        final ClienteRepository clientes = mock(ClienteRepository.class);
        final VehiculoRepository vehiculos = mock(VehiculoRepository.class);
        final ServicioRepository servicios = mock(ServicioRepository.class);
        final List<Servicio> catalogo = new ArrayList<>();
        final Map<String, String> datos = new HashMap<>();
        final Empleado operario = Empleado.builder().idEmpleado(1).cargo(Cargo.OPERARIO).activo(true).build();
        final AtencionService service;
        AtencionFixture() {
            var empleados = mock(EmpleadoRepository.class);
            var sesion = mock(SesionManager.class);
            var actor = Empleado.builder().idEmpleado(2).cargo(Cargo.RECEPCIONISTA).activo(true).build();
            when(empleados.findById(1)).thenReturn(Optional.of(operario));
            when(empleados.findById(2)).thenReturn(Optional.of(actor));
            when(sesion.getUsuarioActual()).thenReturn(Usuario.builder().empleado(actor).build());
            service = new AtencionService(ordenes, detalles, empleados, clientes, vehiculos,
                    servicios, sesion, mock(PagoService.class), clock, mock(AccesoService.class));
            var servicio = Servicio.builder().idServicio(1).precioBase(BigDecimal.TEN)
                    .activo(true).duracionEstimadaMinutos(1).build();
            catalogo.add(servicio);
            when(servicios.findById(1)).thenReturn(Optional.of(servicio));
            when(clientes.save(any())).thenAnswer(i -> { Cliente c = i.getArgument(0); c.setIdCliente(1); return c; });
            when(vehiculos.save(any())).thenAnswer(i -> i.getArgument(0));
            when(ordenes.saveAndFlush(any())).thenAnswer(i -> { OrdenAtencion o = i.getArgument(0); o.setIdOrden(1); return o; });
            datos.putAll(Map.of("nombre", "Cliente", "documento", "CE-1", "telefono", "999999999", "marca", "Toyota"));
        }
        OrdenAtencion guardar() {
            return service.guardarOrden(null, datos.get("nombre"), TipoDocumento.CE, datos.get("documento"),
                    datos.get("telefono"), datos.get("correo"), "ABC-123", datos.get("marca"), datos.get("modelo"),
                    datos.get("color"), datos.get("tipo"), ingreso, null, operario, catalogo,
                    datos.get("observaciones"), ModoEstimacion.AUTOMATICA);
        }
        void sinEscrituras() {
            verify(clientes, never()).save(any()); verify(vehiculos, never()).save(any());
            verify(ordenes, never()).saveAndFlush(any()); verify(detalles, never()).saveAllAndFlush(any());
        }
    }

}
