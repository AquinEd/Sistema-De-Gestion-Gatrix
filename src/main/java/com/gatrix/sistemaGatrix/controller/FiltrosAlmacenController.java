package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.util.Animator;
import com.gatrix.sistemaGatrix.util.ValidationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import org.springframework.stereotype.Component;

import java.util.Objects;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Filtros combinables con la búsqueda, independientes de Atención y Finanzas.
 */
@Component
public class FiltrosAlmacenController implements DialogController {
    private static final String TODOS_ESTADOS = "Todos los estados";
    private static final String TODAS_CATEGORIAS = "Todas las categorías";
    private static final String TODOS_PROVEEDORES = "Todos los proveedores";
    // No puede existir en PostgreSQL como valor real: evita colisión con un
    // proveedor llamado "Sin proveedor".
    private static final String PROVEEDOR_NULO = "\u0000PROVEEDOR_NULO";

    @FXML
    private ComboBox<String> estado, categoria, proveedor;
    @FXML
    private TextField stockDesde, stockHasta, costoDesde, costoHasta;
    @FXML
    private Label error;

    private Stage stage;
    private Consumer<Criterios> aplicarCriterios;

    public record Criterios(String estado, String categoria, String proveedor,
            Integer stockDesde, Integer stockHasta,
            BigDecimal costoDesde, BigDecimal costoHasta) {
        public static Criterios todos() {
            return new Criterios(TODOS_ESTADOS, TODAS_CATEGORIAS, TODOS_PROVEEDORES,
                    null, null, null, null);
        }

        public boolean acepta(Producto p) {
            if (p == null)
                return false;
            String categoriaReal = p.getCategoria() == null ? "" : p.getCategoria();
            String proveedorReal = sinProveedor(p.getProveedor()) ? PROVEEDOR_NULO : p.getProveedor();
            if (!TODAS_CATEGORIAS.equals(categoria)
                    && (categoria == null || !categoria.equalsIgnoreCase(categoriaReal)))
                return false;
            // El marcador interno de NULL nunca coincide con el texto real "Sin proveedor".
            if (!TODOS_PROVEEDORES.equals(proveedor)
                    && (proveedor == null || !proveedor.equalsIgnoreCase(proveedorReal)))
                return false;
            int stock = p.getStock();
            int minimo = p.getMinimo();
            String estadoReal = stock == 0 || (minimo > 0 && stock * 2L <= minimo)
                    ? "Crítico"
                    : stock <= minimo ? "Stock bajo" : "Disponible";
            if (!TODOS_ESTADOS.equals(estado) && !Objects.equals(estado, estadoReal))
                return false;
            if (stockDesde != null && stock < stockDesde)
                return false;
            if (stockHasta != null && stock > stockHasta)
                return false;
            BigDecimal precio = p.getCosto();
            if (precio == null)
                return costoDesde == null && costoHasta == null;
            if (costoDesde != null && precio.compareTo(costoDesde) < 0)
                return false;
            return costoHasta == null || precio.compareTo(costoHasta) <= 0;
        }
    }

    private static boolean sinProveedor(String nombre) {
        return nombre == null || nombre.isBlank();
    }

    @FXML
    public void initialize() {
        ValidationUtils.applyNumericMask(stockDesde, 10);
        ValidationUtils.applyNumericMask(stockHasta, 10);
        costoDesde.setTextFormatter(
                new TextFormatter<>(c -> c.getControlNewText().matches("[0-9]{0,10}([\\.,][0-9]{0,2})?") ? c : null));
        costoHasta.setTextFormatter(
                new TextFormatter<>(c -> c.getControlNewText().matches("[0-9]{0,10}([\\.,][0-9]{0,2})?") ? c : null));
        proveedor.setConverter(new StringConverter<>() {
            @Override
            public String toString(String valor) {
                if (valor == null)
                    return "";
                return PROVEEDOR_NULO.equals(valor) ? "- (sin registrar)" : valor;
            }

            @Override
            public String fromString(String texto) {
                return texto;
            }
        });
    }

    public void configure(Collection<Producto> productos, Criterios actuales, Consumer<Criterios> alAplicar) {
        this.aplicarCriterios = alAplicar;
        estado.getItems().setAll(TODOS_ESTADOS, "Disponible", "Stock bajo", "Crítico");
        TreeSet<String> categorias = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        TreeSet<String> proveedores = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Producto p : productos) {
            if (p.getCategoria() != null && !p.getCategoria().isBlank())
                categorias.add(p.getCategoria());
            proveedores.add(sinProveedor(p.getProveedor()) ? PROVEEDOR_NULO : p.getProveedor());
        }
        categoria.getItems().setAll(TODAS_CATEGORIAS);
        categoria.getItems().addAll(categorias);
        proveedor.getItems().setAll(TODOS_PROVEEDORES);
        proveedor.getItems().addAll(proveedores);

        Criterios c = actuales == null ? Criterios.todos() : actuales;
        estado.setValue(estado.getItems().contains(c.estado()) ? c.estado() : TODOS_ESTADOS);
        categoria.setValue(categoria.getItems().contains(c.categoria()) ? c.categoria() : TODAS_CATEGORIAS);
        proveedor.setValue(proveedor.getItems().contains(c.proveedor()) ? c.proveedor() : TODOS_PROVEEDORES);
        stockDesde.setText(c.stockDesde() == null ? "" : c.stockDesde().toString());
        stockHasta.setText(c.stockHasta() == null ? "" : c.stockHasta().toString());
        costoDesde.setText(c.costoDesde() == null ? "" : c.costoDesde().toPlainString());
        costoHasta.setText(c.costoHasta() == null ? "" : c.costoHasta().toPlainString());
        error.setText("");
    }

    @FXML
    private void limpiar() {
        estado.setValue(TODOS_ESTADOS);
        categoria.setValue(TODAS_CATEGORIAS);
        proveedor.setValue(TODOS_PROVEEDORES);
        stockDesde.clear();
        stockHasta.clear();
        costoDesde.clear();
        costoHasta.clear();
        error.setText("");
    }

    @FXML
    private void aplicar() {
        try {
            Integer sDesde = entero(stockDesde.getText(), "Stock desde");
            Integer sHasta = entero(stockHasta.getText(), "Stock hasta");
            BigDecimal cDesde = decimal(costoDesde.getText(), "Costo desde");
            BigDecimal cHasta = decimal(costoHasta.getText(), "Costo hasta");
            if (sDesde != null && sHasta != null && sDesde > sHasta)
                throw new IllegalArgumentException("El stock inicial no puede superar al final.");
            if (cDesde != null && cHasta != null && cDesde.compareTo(cHasta) > 0)
                throw new IllegalArgumentException("El costo inicial no puede superar al final.");
            aplicarCriterios.accept(new Criterios(estado.getValue(), categoria.getValue(), proveedor.getValue(),
                    sDesde, sHasta, cDesde, cHasta));
            stage.close();
        } catch (IllegalArgumentException e) {
            error.setText(e.getMessage());
            Animator.shake(error);
        }
    }

    private Integer entero(String valor, String nombre) {
        if (valor == null || valor.isBlank())
            return null;
        try {
            return Integer.valueOf(valor.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(nombre + ": cantidad no válida.");
        }
    }

    private BigDecimal decimal(String valor, String nombre) {
        if (valor == null || valor.isBlank())
            return null;
        try {
            BigDecimal n = new BigDecimal(valor.strip().replace(',', '.'));
            if (n.signum() < 0)
                throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(nombre + ": importe no válido.");
        }
    }

    @FXML
    private void cancelar() {
        stage.close();
    }

    @Override
    public void setDialogStage(Stage stage) {
        this.stage = stage;
    }
}
