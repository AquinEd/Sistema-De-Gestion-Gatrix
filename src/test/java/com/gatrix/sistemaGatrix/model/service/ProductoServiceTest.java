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
}
