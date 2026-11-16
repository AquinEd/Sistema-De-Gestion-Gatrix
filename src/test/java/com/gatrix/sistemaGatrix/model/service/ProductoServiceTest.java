package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.repository.MovimientoInventarioRepository;
import com.gatrix.sistemaGatrix.model.repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

    @Mock private ProductoRepository productos;
    @Mock private MovimientoInventarioRepository movimientos;
    @Mock private AccesoService acceso;
    @InjectMocks private ProductoService servicio;
    private Producto shampoo;

    @BeforeEach
    void preparar() {
        shampoo = Producto.builder()
                .idProducto(1).nombre("Shampoo")
                .categoria("Limpieza").stock(20).minimo(5)
                .costo(new BigDecimal("12.00")).build();
    }

    @Test
    void editarTrasUnaSalidaConservaElStockVigente() {
        shampoo.setStock(10);
        Producto formulario = Producto.builder().idProducto(1).nombre("Nuevo nombre")
                .categoria("Limpieza").minimo(5).costo(BigDecimal.TEN).stock(10).build();
        when(productos.findByIdParaMovimiento(1)).thenReturn(Optional.of(shampoo));
        when(productos.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        servicio.registrarMovimiento(shampoo, TipoMovimiento.SALIDA, 4, "Uso");

        Producto guardado = servicio.guardarProducto(formulario);

        assertEquals(6, guardado.getStock());
        assertEquals("Nuevo nombre", guardado.getNombre());
        verify(productos, times(2)).findByIdParaMovimiento(1);
        verify(movimientos, times(1)).save(any());
    }

    private Producto abrirFormulario() {
        return Producto.builder().idProducto(shampoo.getIdProducto()).nombre(shampoo.getNombre())
                .categoria(shampoo.getCategoria()).minimo(shampoo.getMinimo())
                .costo(shampoo.getCosto()).proveedor(shampoo.getProveedor()).build();
    }

    private void simularFilaVigente() {
        when(productos.findByIdParaMovimiento(1)).thenReturn(Optional.of(shampoo));
        when(productos.saveAndFlush(shampoo)).thenReturn(shampoo);
    }

    // Caracterizaciones 7A.4: ambas aperturas preceden al primer guardado.
    @Test
    void edicionesDelMismoNombreAceptanElUltimoSinAvisar() {
        simularFilaVigente();
        Producto a = abrirFormulario();
        Producto b = abrirFormulario();
        a.setNombre("Gel");
        servicio.guardarProducto(a);
        assertEquals("Gel", shampoo.getNombre());
        b.setNombre("Cera");
        servicio.guardarProducto(b);
        assertEquals("Cera", shampoo.getNombre());
        verify(productos, times(2)).saveAndFlush(shampoo);
    }

    @Test
    void editarSoloElMinimoReponeLosOtrosValoresDelFormularioObsoleto() {
        simularFilaVigente();
        Producto a = abrirFormulario();
        Producto b = abrirFormulario();
        a.setNombre("Gel");
        a.setCategoria("Insumos");
        a.setCosto(BigDecimal.TEN);
        a.setProveedor("Norte");
        servicio.guardarProducto(a);
        assertEquals("Gel", shampoo.getNombre());
        assertEquals("Insumos", shampoo.getCategoria());
        assertEquals(BigDecimal.TEN, shampoo.getCosto());
        assertEquals("Norte", shampoo.getProveedor());

        b.setMinimo(7);
        servicio.guardarProducto(b);
        assertEquals("Shampoo", shampoo.getNombre());
        assertEquals(7, shampoo.getMinimo());
        assertEquals("Limpieza", shampoo.getCategoria());
        assertEquals(new BigDecimal("12.00"), shampoo.getCosto());
        assertNull(shampoo.getProveedor());
        verify(productos, times(2)).findByIdParaMovimiento(1);
        verify(productos, times(2)).saveAndFlush(shampoo);
        verifyNoInteractions(movimientos);
    }

    @Test
    void ajusteGuardaLaCantidadAbsolutaEnElHistorial() {
        when(productos.findByIdParaMovimiento(1)).thenReturn(Optional.of(shampoo));
        servicio.registrarMovimiento(shampoo, TipoMovimiento.AJUSTE, 8, " Conteo ");
        assertEquals(8, shampoo.getStock());
        verify(movimientos).save(argThat(m -> m.getTipo() == TipoMovimiento.AJUSTE
                && m.getCantidad() == 8 && m.getProducto() == shampoo && "Conteo".equals(m.getMotivo())));
    }

    @Test
    void altaConExistenciasRegistraUnaEntradaInicial() {
        shampoo.setIdProducto(null);
        when(productos.saveAndFlush(shampoo)).thenAnswer(inv -> {
            shampoo.setIdProducto(1);
            return shampoo;
        });
        servicio.guardarProducto(shampoo);
        verify(movimientos).save(argThat(m -> m.getTipo() == TipoMovimiento.ENTRADA
                && m.getCantidad() == 20 && m.getProducto() == shampoo));
        assertEquals(20, shampoo.getStock());
    }

    @Test
    void salidaValidaDescuentaStockYRegistraMovimiento() {
        when(productos.findByIdParaMovimiento(1)).thenReturn(Optional.of(shampoo));

        servicio.registrarMovimiento(shampoo, TipoMovimiento.SALIDA, 5, "Lavado");

        assertEquals(15, shampoo.getStock());
        verify(productos).save(shampoo);
        verify(movimientos).save(argThat(m ->
                m.getTipo() == TipoMovimiento.SALIDA
                        && m.getCantidad() == 5
                        && m.getProducto() == shampoo));
    }

    @Test
    void noPermiteSalidaMayorAlStockNiGrabaMovimiento() {
        when(productos.findByIdParaMovimiento(1)).thenReturn(Optional.of(shampoo));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMovimiento(shampoo, TipoMovimiento.SALIDA, 21, "Lavado"));

        assertEquals(20, shampoo.getStock());
        verify(productos, never()).save(any());
        verifyNoInteractions(movimientos);
    }

    @Test
    void noPermiteOverflowEnEntrada() {
        shampoo.setStock(Integer.MAX_VALUE - 2);
        when(productos.findByIdParaMovimiento(1)).thenReturn(Optional.of(shampoo));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMovimiento(shampoo, TipoMovimiento.ENTRADA, 3, "Compra"));

        assertEquals(Integer.MAX_VALUE - 2, shampoo.getStock());
        verify(productos, never()).save(any());
        verifyNoInteractions(movimientos);
    }

    @Test
    void rechazaCantidadNoPositivaAntesDeConsultarBaseDeDatos() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMovimiento(shampoo, TipoMovimiento.AJUSTE, 0, "Ajuste"));
        verifyNoInteractions(productos, movimientos);
    }

    @Test
    void rechazaStockNegativoAlCrearProducto() {
        shampoo.setIdProducto(null);
        shampoo.setStock(-1);
        assertThrows(IllegalArgumentException.class, () -> servicio.guardarProducto(shampoo));
        verify(productos, never()).saveAndFlush(any());
    }

    // Caracterización del límite de servicio: la validación visual no lo sustituye.
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void rechazaNombreVacioSinEscribir(String nombre) {
        shampoo.setNombre(nombre);
        assertEquals("El nombre del producto es obligatorio.",
                assertThrows(IllegalArgumentException.class, () -> servicio.guardarProducto(shampoo)).getMessage());
        verifyNoInteractions(productos, movimientos);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rechazaCantidadesNoPositivasSinEscribir(int cantidad) {
        assertEquals("La cantidad debe ser mayor a cero.", assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMovimiento(shampoo, TipoMovimiento.ENTRADA, cantidad, "")).getMessage());
        verifyNoInteractions(productos, movimientos);
    }

    @Test void rechazaMinimoYCostoNegativosSinEscribir() {
        shampoo.setMinimo(-1);
        assertThrows(IllegalArgumentException.class, () -> servicio.guardarProducto(shampoo));
        shampoo.setMinimo(0);
        shampoo.setCosto(new BigDecimal("-0.01"));
        assertThrows(IllegalArgumentException.class, () -> servicio.guardarProducto(shampoo));
        verify(productos, never()).findByIdParaMovimiento(any());
        verify(productos, never()).saveAndFlush(any());
        verifyNoInteractions(movimientos);
    }
}
