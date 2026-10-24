package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.MovimientoInventario;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.repository.MovimientoInventarioRepository;
import com.gatrix.sistemaGatrix.model.repository.ProductoRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductoService {
    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;

    public List<Producto> listarProductos() {
        return productoRepository.findAllByOrderByNombreAsc();
    }

    @Transactional
    public Producto guardarProducto(Producto producto) {
        if (producto == null || producto.getNombre() == null || producto.getNombre().isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre del producto es obligatorio."
            );
        }

        String nombre = producto.getNombre().trim();
        Integer id = producto.getIdProducto();

        boolean duplicado = id == null ?
                productoRepository.existeNombreNormalizado(nombre) : productoRepository.existeNombreNormalizadoExcluyendo(nombre, id);

        if (duplicado) {
            throw new IllegalArgumentException(
                    "Ya existe un producto registrado con ese nombre."
            );
        }

        producto.setNombre(nombre);

        return productoRepository.saveAndFlush(producto);
    }

    public long contarProductosBajoStock() {
        return productoRepository.findAll().stream()
                .filter(producto -> producto.getStock() <= producto.getMinimo())
                .count();
    }

    public long contarCategorias() {
        return productoRepository.findAll().stream()
                .map(Producto::getCategoria)
                .filter(categoria -> categoria != null && !categoria.isBlank())
                .distinct()
                .count();
    }

    public long contarMovimientos() {
        return movimientoInventarioRepository.count();
    }

    public List<MovimientoInventario> listarMovimientos(Producto producto) {
        if (producto == null || producto.getIdProducto() == null) {
            return List.of();
        }

        return movimientoInventarioRepository
                .findByProducto_IdProductoOrderByFechaHoraDesc(producto.getIdProducto());
    }

    @Transactional
    public MovimientoInventario registrarMovimiento(
            Producto producto,
            TipoMovimiento tipo,
            int cantidad,
            String motivo
    ) {
        if (producto == null || producto.getIdProducto() == null) {
            throw new IllegalArgumentException("Selecciona un producto válido.");
        }
        if (tipo == null) {
            throw new IllegalArgumentException("Selecciona un tipo de movimiento.");
        }
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor a cero.");
        }

        Producto productoGestionado = productoRepository.findById(producto.getIdProducto())
                .orElseThrow(() -> new IllegalArgumentException("El producto ya no existe."));

        int stockActual = productoGestionado.getStock();
        int stockNuevo = 0;

        switch (tipo) {
            case ENTRADA -> stockNuevo = stockActual + cantidad;

            case SALIDA -> {
                if (cantidad > stockActual) {
                    throw new IllegalArgumentException(
                            "La salida supera el stock disponible."
                    );
                }

                stockNuevo = stockActual - cantidad;
            }

            case AJUSTE -> stockNuevo = cantidad;
        }

        productoGestionado.setStock(stockNuevo);
        productoRepository.save(productoGestionado);

        MovimientoInventario movimiento = MovimientoInventario.builder()
                .producto(productoGestionado)
                .tipo(tipo)
                .cantidad(cantidad)
                .motivo(motivo == null || motivo.isBlank() ? null : motivo.trim())
                .build();

        return movimientoInventarioRepository.save(movimiento);
    }
}
