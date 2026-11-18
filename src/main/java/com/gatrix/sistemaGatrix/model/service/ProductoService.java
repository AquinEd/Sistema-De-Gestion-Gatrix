package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import com.gatrix.sistemaGatrix.model.entity.MovimientoInventario;
import com.gatrix.sistemaGatrix.model.entity.TipoMovimiento;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.repository.MovimientoInventarioRepository;
import com.gatrix.sistemaGatrix.model.repository.ProductoRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import com.gatrix.sistemaGatrix.util.validation.LimitesDatos;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProductoService {
    private final ProductoRepository productoRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final AccesoService accesoService;

    public List<Producto> listarProductos() {
        accesoService.verificarAcceso(Modulo.ALMACEN);
        return productoRepository.findAllByOrderByNombreAsc();
    }

    public List<String> listarCategoriasParaFormulario() {
        accesoService.verificarAcceso(Modulo.ALMACEN);
        return productoRepository.findCategoriasEnOrdenDeNombre();
    }

    public boolean existeNombreParaFormulario(String nombre, Integer idExcluir) {
        accesoService.verificarAcceso(Modulo.ALMACEN);
        String normalizado = normalizarNombreFormulario(nombre);
        // Conserva strip Unicode y la compresión de espacios de la UI, distintos de LOWER(TRIM).
        return productoRepository.findNombresExcluyendo(idExcluir).stream()
                .anyMatch(actual -> normalizarNombreFormulario(actual).equals(normalizado));
    }

    private String normalizarNombreFormulario(String nombre) {
        return nombre.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    @Transactional
    public Producto guardarProducto(Producto producto) {
        accesoService.verificarAcceso(Modulo.ALMACEN);
        if (producto == null || producto.getNombre() == null || producto.getNombre().isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre del producto es obligatorio."
            );
        }

        String nombre = producto.getNombre().trim();
        LimitesDatos.longitud(nombre, 120, "El nombre del producto");
        Integer id = producto.getIdProducto();

        boolean duplicado = id == null ?
                productoRepository.existeNombreNormalizado(nombre) : productoRepository.existeNombreNormalizadoExcluyendo(nombre, id);

        if (duplicado) {
            throw new IllegalArgumentException(
                    "Ya existe un producto registrado con ese nombre."
            );
        }
        if (producto.getCategoria() == null
                || producto.getCategoria().isBlank()
                || producto.getCategoria().trim().length() > 60) {
            throw new IllegalArgumentException(
                    "Ingresa una categoría de hasta 60 caracteres."
            );
        }

        if ((id == null && (producto.getStock() == null || producto.getStock() < 0))
                || producto.getMinimo() == null || producto.getMinimo() < 0) {
            throw new IllegalArgumentException(
                    "El stock y el mínimo deben ser valores no negativos."
            );
        }

        if (producto.getCosto() == null
                || producto.getCosto().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "El costo no puede ser negativo."
            );
        }
        if (!LimitesDatos.decimalExacto(producto.getCosto(), 12, 2)) {
            throw new IllegalArgumentException("El costo admite hasta 10 enteros y 2 decimales, sin redondeo.");
        }

        if (producto.getProveedor() != null
                && producto.getProveedor().trim().length() > 120) {
            throw new IllegalArgumentException(
                    "El proveedor no debe superar 120 caracteres."
            );
        }
        Producto destino = id == null ? producto : bloquearProducto(id);
        destino.setNombre(nombre);
        destino.setCategoria(producto.getCategoria().trim());
        destino.setMinimo(producto.getMinimo());
        destino.setCosto(producto.getCosto());
        destino.setProveedor(producto.getProveedor() == null ? null : producto.getProveedor().trim());
        Producto guardado = productoRepository.saveAndFlush(destino);
        if (id == null && guardado.getStock() > 0) {
            guardarMovimiento(guardado, TipoMovimiento.ENTRADA, guardado.getStock(), "Stock inicial");
        }
        return guardado;
    }

    public long contarProductosBajoStock() {
        accesoService.verificarAcceso(Modulo.DASHBOARD);
        return productoRepository.contarBajoStock();
    }

    public long contarCategorias() {
        accesoService.verificarAcceso(Modulo.ALMACEN);
        return productoRepository.findAll().stream()
                .map(Producto::getCategoria)
                .filter(categoria -> categoria != null && !categoria.isBlank())
                .distinct()
                .count();
    }

    public long contarMovimientos() {
        accesoService.verificarAcceso(Modulo.ALMACEN);
        return movimientoInventarioRepository.count();
    }

    public List<MovimientoInventario> listarMovimientos(Producto producto) {
        accesoService.verificarAcceso(Modulo.ALMACEN);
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
        accesoService.verificarAcceso(Modulo.ALMACEN);
        if (producto == null || producto.getIdProducto() == null) {
            throw new IllegalArgumentException("Selecciona un producto válido.");
        }
        if (tipo == null) {
            throw new IllegalArgumentException("Selecciona un tipo de movimiento.");
        }
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor a cero.");
        }
        LimitesDatos.longitud(motivo, 250, "El motivo");

        Producto productoGestionado = bloquearProducto(producto.getIdProducto());

        int stockActual = productoGestionado.getStock();

        int stockNuevo = switch (tipo) {
            case ENTRADA -> {
                if (cantidad > Integer.MAX_VALUE - stockActual) {
                    throw new IllegalArgumentException(
                            "La entrada supera el límite permitido de stock."
                    );
                }

                yield stockActual + cantidad;
            }

            case SALIDA -> {
                if (cantidad > stockActual) {
                    throw new IllegalArgumentException(
                            "La salida supera el stock disponible."
                    );
                }

                yield stockActual - cantidad;
            }

            case AJUSTE -> cantidad;
        };

        productoGestionado.setStock(stockNuevo);
        productoRepository.save(productoGestionado);
        return guardarMovimiento(productoGestionado, tipo, cantidad, motivo);
    }

    private Producto bloquearProducto(Integer id) {
        return productoRepository.findByIdParaMovimiento(id)
                .orElseThrow(() -> new IllegalArgumentException("El producto ya no existe."));
    }

    private MovimientoInventario guardarMovimiento(Producto producto, TipoMovimiento tipo,
                                                   int cantidad, String motivo) {
        MovimientoInventario movimiento = MovimientoInventario.builder()
                .producto(producto)
                .tipo(tipo)
                .cantidad(cantidad)
                .motivo(motivo == null || motivo.isBlank() ? null : motivo.trim())
                .build();

        return movimientoInventarioRepository.save(movimiento);
    }
}
