
package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Producto;

import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Consumer;
import com.gatrix.sistemaGatrix.util.ValidationUtils;
import com.gatrix.sistemaGatrix.util.Animator;

@Component
public class FiltrosAlmacenController
                implements DialogController {

        private static final String TODAS = "Todas las categorías";

        private static final String TODOS_PROVEEDORES = "Todos los proveedores";

        private static final String TODOS_ESTADOS = "Todos los estados";

        private static final String SIN_PROVEEDOR = "Sin proveedor";

        @FXML
        private void initialize() {
                ValidationUtils.applyNumericMask(stockDesde, 10);
                ValidationUtils.applyNumericMask(stockHasta, 10);
        }

        @FXML
        private ComboBox<String> estado;

        @FXML
        private ComboBox<String> categoria;

        @FXML
        private ComboBox<String> proveedor;

        @FXML
        private TextField stockDesde;

        @FXML
        private TextField stockHasta;

        @FXML
        private TextField costoDesde;

        @FXML
        private TextField costoHasta;

        @FXML
        private Label error;

        private Stage stage;

        private Consumer<Criterios> alAplicar;

        // CONDICIONES DEL FILTRO

        public record Criterios(
                        String estado,
                        String categoria,
                        String proveedor,
                        Integer stockDesde,
                        Integer stockHasta,
                        BigDecimal costoDesde,
                        BigDecimal costoHasta) {

                public static Criterios todos() {

                        return new Criterios(
                                        TODOS_ESTADOS,
                                        TODAS,
                                        TODOS_PROVEEDORES,
                                        null,
                                        null,
                                        null,
                                        null);
                }

                public boolean acepta(Producto p) {

                        if (p == null) {
                                return false;
                        }

                        String nombreCategoria = p.getCategoria() == null
                                        ? ""
                                        : p.getCategoria();

                        String nombreProveedor = p.getProveedor() == null
                                        || p.getProveedor().isBlank()
                                                        ? SIN_PROVEEDOR
                                                        : p.getProveedor();

                        // FILTRO POR CATEGORIA

                        if (!TODAS.equals(categoria)
                                        && !Objects.equals(
                                                        categoria,
                                                        nombreCategoria)) {

                                return false;
                        }

                        // FILTRO POR PROVEEDOR

                        if (!TODOS_PROVEEDORES.equals(proveedor)
                                        && !Objects.equals(
                                                        proveedor,
                                                        nombreProveedor)) {

                                return false;
                        }

                        // ESTADO SEGUN STOCK ACTUAL Y MINIMO

                        int stock = p.getStock();
                        int minimo = p.getMinimo();

                        String estadoReal;

                        if (stock == 0
                                        || (minimo > 0
                                                        && stock * 2L <= minimo)) {

                                estadoReal = "Crítico";

                        } else if (stock <= minimo) {

                                estadoReal = "Stock bajo";

                        } else {

                                estadoReal = "Disponible";
                        }

                        if (!TODOS_ESTADOS.equals(estado)
                                        && !estado.equals(estadoReal)) {

                                return false;
                        }

                        // RANGO DE STOCK

                        if (stockDesde != null
                                        && stock < stockDesde) {

                                return false;
                        }

                        if (stockHasta != null
                                        && stock > stockHasta) {

                                return false;
                        }

                        // RANGO DE COSTO UNITARIO

                        if (costoDesde != null
                                        && p.getCosto()
                                                        .compareTo(costoDesde) < 0) {

                                return false;
                        }

                        return costoHasta == null
                                        || p.getCosto()
                                                        .compareTo(costoHasta) <= 0;
                }
        }

        // CONFIGURAR FILTROS

        public void configure(
                        Collection<Producto> productos,
                        Criterios actuales,
                        Consumer<Criterios> alAplicar) {

                this.alAplicar = alAplicar;

                estado.getItems().setAll(
                                TODOS_ESTADOS,
                                "Disponible",
                                "Stock bajo",
                                "Crítico");

                categoria.getItems().clear();
                categoria.getItems().add(TODAS);

                proveedor.getItems().clear();
                proveedor.getItems().add(TODOS_PROVEEDORES);

                TreeSet<String> categorias = new TreeSet<>(
                                String.CASE_INSENSITIVE_ORDER);

                TreeSet<String> proveedores = new TreeSet<>(
                                String.CASE_INSENSITIVE_ORDER);

                // OBTENER DATOS REGISTRADOS

                for (Producto p : productos) {

                        if (p.getCategoria() != null
                                        && !p.getCategoria().isBlank()) {

                                categorias.add(p.getCategoria());
                        }

                        proveedores.add(
                                        p.getProveedor() == null
                                                        || p.getProveedor().isBlank()
                                                                        ? SIN_PROVEEDOR
                                                                        : p.getProveedor());
                }

                categoria.getItems().addAll(categorias);
                proveedor.getItems().addAll(proveedores);

                Criterios c = actuales == null
                                ? Criterios.todos()
                                : actuales;

                estado.setValue(
                                estado.getItems().contains(c.estado())
                                                ? c.estado()
                                                : TODOS_ESTADOS);

                categoria.setValue(
                                categoria.getItems().contains(c.categoria())
                                                ? c.categoria()
                                                : TODAS);

                proveedor.setValue(
                                proveedor.getItems().contains(c.proveedor())
                                                ? c.proveedor()
                                                : TODOS_PROVEEDORES);

                stockDesde.setText(
                                c.stockDesde() == null
                                                ? ""
                                                : c.stockDesde().toString());

                stockHasta.setText(
                                c.stockHasta() == null
                                                ? ""
                                                : c.stockHasta().toString());

                costoDesde.setText(
                                c.costoDesde() == null
                                                ? ""
                                                : c.costoDesde().toPlainString());

                costoHasta.setText(
                                c.costoHasta() == null
                                                ? ""
                                                : c.costoHasta().toPlainString());

                error.setText("");
        }

        // LIMPIAR TODOS LOS CAMPOS

        @FXML
        private void limpiar() {

                estado.setValue(TODOS_ESTADOS);

                categoria.setValue(TODAS);

                proveedor.setValue(TODOS_PROVEEDORES);

                stockDesde.clear();
                stockHasta.clear();

                costoDesde.clear();
                costoHasta.clear();

                error.setText("");
        }

        // APLICAR FILTROS

        @FXML
        private void aplicar() {

                try {

                        Integer sDesde = entero(
                                        stockDesde.getText(),
                                        "Stock mínimo");

                        Integer sHasta = entero(
                                        stockHasta.getText(),
                                        "Stock máximo");

                        BigDecimal cDesde = decimal(
                                        costoDesde.getText(),
                                        "Costo desde");

                        BigDecimal cHasta = decimal(
                                        costoHasta.getText(),
                                        "Costo hasta");

                        // VALIDACION DEL RANGO DE STOCK

                        if (sDesde != null
                                        && sHasta != null
                                        && sDesde > sHasta) {

                                throw new IllegalArgumentException(
                                                "El stock mínimo no puede superar al máximo.");
                        }

                        // VALIDACION DEL RANGO DE COSTO

                        if (cDesde != null
                                        && cHasta != null
                                        && cDesde.compareTo(cHasta) > 0) {

                                throw new IllegalArgumentException(
                                                "El costo inicial no puede superar al costo final.");
                        }

                        Criterios criterios = new Criterios(
                                        estado.getValue(),
                                        categoria.getValue(),
                                        proveedor.getValue(),
                                        sDesde,
                                        sHasta,
                                        cDesde,
                                        cHasta);

                        alAplicar.accept(criterios);

                        stage.close();

                } catch (

                IllegalArgumentException e) {
                        error.setText(e.getMessage());
                        Animator.shake(error);
                }

        }

        // VALIDAR ENTEROS

        private Integer entero(
                        String texto,
                        String nombre) {

                if (texto == null || texto.isBlank()) {
                        return null;
                }

                try {

                        int valor = Integer.parseInt(
                                        texto.trim());

                        if (valor < 0) {
                                throw new NumberFormatException();
                        }

                        return valor;

                } catch (NumberFormatException e) {

                        throw new IllegalArgumentException(
                                        nombre
                                                        + ": escribe un número entero no negativo.");
                }
        }

        // VALIDAR COSTOS

        private BigDecimal decimal(
                        String texto,
                        String nombre) {

                if (texto == null || texto.isBlank()) {
                        return null;
                }

                try {

                        BigDecimal valor = new BigDecimal(
                                        texto.trim().replace(',', '.'));

                        if (valor.signum() < 0) {
                                throw new NumberFormatException();
                        }

                        return valor;

                } catch (NumberFormatException e) {

                        throw new IllegalArgumentException(
                                        nombre
                                                        + ": escribe un importe válido no negativo.");
                }
        }

        // CANCELAR

        @FXML
        private void cancelar() {

                stage.close();
        }

        @Override
        public void setDialogStage(Stage stage) {

                this.stage = stage;
        }
}
