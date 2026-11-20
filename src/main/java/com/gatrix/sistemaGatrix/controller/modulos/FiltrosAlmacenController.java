package com.gatrix.sistemaGatrix.controller.modulos;
import com.gatrix.sistemaGatrix.model.entity.Producto;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.validation.ValidationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Consumer;

/** Filtros combinables con la búsqueda, independientes de Atención y Finanzas. */
@Component
@org.springframework.context.annotation.Scope("prototype")
public class FiltrosAlmacenController {
    private static final String TODOS_ESTADOS = "Todos los estados";
    private static final String TODAS_CATEGORIAS = "Todas las categorías";
    private static final String TODOS_PROVEEDORES = "Todos los proveedores";
    // No puede existir en PostgreSQL como valor real: evita colisión con un proveedor llamado "Sin proveedor".
    private static final String PROVEEDOR_NULO = "\u0000PROVEEDOR_NULO";

    @FXML private ComboBox<String> estado, categoria, proveedor;
    @FXML private TextField stockDesde, stockHasta, costoDesde, costoHasta;
    @FXML private Label stockError, costoError;
    @FXML private FlowPane grupos, filaPrincipal;
    @FXML private TextField buscar;
    @FXML private Button btnLimpiar, btnRefrescar;

    private boolean ajustando;
    private boolean valido = true;
    private Consumer<Criterios> aplicarCriterios;

    public record Criterios(String estado, String categoria, String proveedor,
                            Integer stockDesde, Integer stockHasta,
                            BigDecimal costoDesde, BigDecimal costoHasta) {
        public static Criterios todos() {
            return new Criterios(TODOS_ESTADOS, TODAS_CATEGORIAS, TODOS_PROVEEDORES,
                    null, null, null, null);
        }
        public boolean acepta(Producto p) {
            if (p == null) return false;
            String categoriaReal = p.getCategoria() == null ? "" : p.getCategoria();
            String proveedorReal = sinProveedor(p.getProveedor()) ? PROVEEDOR_NULO : p.getProveedor();
            if (!TODAS_CATEGORIAS.equals(categoria)
                    && (categoria == null || !categoria.equalsIgnoreCase(categoriaReal))) return false;
            // El marcador interno de NULL nunca coincide con el texto real "Sin proveedor".
            if (!TODOS_PROVEEDORES.equals(proveedor)
                    && (proveedor == null || !proveedor.equalsIgnoreCase(proveedorReal))) return false;
            int stock = p.getStock();
            int minimo = p.getMinimo();
            String estadoReal = stock == 0 || (minimo > 0 && stock * 2L <= minimo)
                    ? "Crítico" : stock <= minimo ? "Stock bajo" : "Disponible";
            if (!TODOS_ESTADOS.equals(estado) && !Objects.equals(estado, estadoReal)) return false;
            if (stockDesde != null && stock < stockDesde) return false;
            if (stockHasta != null && stock > stockHasta) return false;
            BigDecimal precio = p.getCosto();
            if (precio == null) return costoDesde == null && costoHasta == null;
            if (costoDesde != null && precio.compareTo(costoDesde) < 0) return false;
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
        costoDesde.setTextFormatter(new TextFormatter<>(c ->
                c.getControlNewText().matches("[0-9]{0,10}([\\.,][0-9]{0,2})?") ? c : null));
        costoHasta.setTextFormatter(new TextFormatter<>(c ->
                c.getControlNewText().matches("[0-9]{0,10}([\\.,][0-9]{0,2})?") ? c : null));
        observarCambios();
        for (Label error : java.util.List.of(stockError, costoError)) {
            error.visibleProperty().bind(error.textProperty().isNotEmpty());
            error.managedProperty().bind(error.visibleProperty());
        }
        filaPrincipal.widthProperty().addListener((o, a, b) -> distribuirFilaPrincipal(b.doubleValue()));
        grupos.widthProperty().addListener((o, a, b) -> distribuirGrupos(b.doubleValue()));
        proveedor.setConverter(new StringConverter<>() {
            @Override public String toString(String valor) {
                if (valor == null) return "";
                return PROVEEDOR_NULO.equals(valor) ? "- (sin registrar)" : valor;
            }
            @Override public String fromString(String texto) { return texto; }
        });
    }

    private void distribuirFilaPrincipal(double ancho) {
        Region busqueda = (Region) filaPrincipal.getChildren().get(0);
        Region categoriaGrupo = (Region) filaPrincipal.getChildren().get(1);
        Region acciones = (Region) filaPrincipal.getChildren().get(2);
        if (ancho >= 760) {
            categoriaGrupo.setPrefWidth(240);
            busqueda.setPrefWidth(Math.max(220, ancho - 240 - acciones.prefWidth(-1) - 24));
        } else {
            double columna = Math.max(220, Math.floor((ancho - 12) / 2));
            busqueda.setPrefWidth(columna);
            categoriaGrupo.setPrefWidth(columna);
        }
    }

    private void distribuirGrupos(double ancho) {
        ancho -= grupos.getInsets().getLeft() + grupos.getInsets().getRight();
        // Cuatro o dos grupos evitan dejar un único rango en una tercera fila.
        int columnas = ancho >= 996 ? 4 : ancho >= 492 ? 2 : 1;
        double anchoGrupo = Math.max(0, Math.floor((ancho - (columnas - 1) * 12) / columnas));
        for (var nodo : grupos.getChildren()) {
            Region grupo = (Region) nodo;
            grupo.setPrefWidth(anchoGrupo);
        }
    }

    private void observarCambios() {
        for (ComboBox<String> combo : java.util.List.of(estado, categoria, proveedor))
            combo.valueProperty().addListener((o, a, b) -> aplicar());
        for (TextField campo : java.util.List.of(stockDesde, stockHasta, costoDesde, costoHasta))
            campo.textProperty().addListener((o, a, b) -> aplicar());
    }

    public void configure(Collection<Producto> productos, Criterios actuales, Consumer<Criterios> alAplicar) {
        ajustando = true;
        this.aplicarCriterios = alAplicar;
        estado.getItems().setAll(TODOS_ESTADOS, "Disponible", "Stock bajo", "Crítico");
        TreeSet<String> categorias = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        TreeSet<String> proveedores = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Producto p : productos) {
            if (p.getCategoria() != null && !p.getCategoria().isBlank()) categorias.add(p.getCategoria());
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
        stockError.setText(""); costoError.setText("");
        ajustando = false;
    }

    public void limpiar() {
        ajustando = true;
        estado.setValue(TODOS_ESTADOS);
        categoria.setValue(TODAS_CATEGORIAS);
        proveedor.setValue(TODOS_PROVEEDORES);
        stockDesde.clear(); stockHasta.clear(); costoDesde.clear(); costoHasta.clear();
        ajustando = false;
        aplicar();
    }

    public boolean esValido() { return valido; }

    private void aplicar() {
        if (ajustando || aplicarCriterios == null) return;
        stockError.setText(""); costoError.setText("");
        Integer sDesde = null, sHasta = null;
        BigDecimal cDesde = null, cHasta = null;
        try {
            sDesde = entero(stockDesde.getText(), "Stock desde");
            sHasta = entero(stockHasta.getText(), "Stock hasta");
            if (sDesde != null && sHasta != null && sDesde > sHasta)
                throw new IllegalArgumentException("El stock inicial no puede superar al final.");
        } catch (IllegalArgumentException e) { stockError.setText(ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente.")); }
        try {
            cDesde = decimal(costoDesde.getText(), "Costo desde");
            cHasta = decimal(costoHasta.getText(), "Costo hasta");
            if (cDesde != null && cHasta != null && cDesde.compareTo(cHasta) > 0)
                throw new IllegalArgumentException("El costo inicial no puede superar al final.");
        } catch (IllegalArgumentException e) { costoError.setText(ErroresSeguros.mensaje(e, "Revisa los datos ingresados e inténtalo nuevamente.")); }
        valido = stockError.getText().isEmpty() && costoError.getText().isEmpty();
        aplicarCriterios.accept(valido ? new Criterios(estado.getValue(), categoria.getValue(), proveedor.getValue(),
                sDesde, sHasta, cDesde, cHasta) : null);
    }

    public TextField getBusqueda() { return buscar; }

    /** Las acciones pertenecen al módulo; este panel solo presenta sus controles. */
    public void configurarAcciones(Runnable limpiar, Runnable refrescar) {
        btnLimpiar.setOnAction(e -> limpiar.run());
        btnRefrescar.setOnAction(e -> refrescar.run());
    }

    /** Actualiza opciones sin descartar un criterio que dejó de existir en el catálogo. */
    public void actualizarOpciones(Collection<Producto> productos) {
        ajustando = true;
        String categoriaActual = categoria.getValue(), proveedorActual = proveedor.getValue();
        TreeSet<String> categorias = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        TreeSet<String> proveedores = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (categoriaActual != null && !TODAS_CATEGORIAS.equals(categoriaActual)) categorias.add(categoriaActual);
        if (proveedorActual != null && !TODOS_PROVEEDORES.equals(proveedorActual)) proveedores.add(proveedorActual);
        for (Producto p : productos) {
            if (p.getCategoria() != null && !p.getCategoria().isBlank()) categorias.add(p.getCategoria());
            String valor = sinProveedor(p.getProveedor()) ? PROVEEDOR_NULO : p.getProveedor();
            proveedores.add(valor);
        }
        actualizarSelector(categoria, TODAS_CATEGORIAS, categorias, categoriaActual);
        actualizarSelector(proveedor, TODOS_PROVEEDORES, proveedores, proveedorActual);
        ajustando = false;
    }

    private void actualizarSelector(ComboBox<String> selector, String todos,
                                     Collection<String> opciones, String seleccionado) {
        var nuevos = new java.util.ArrayList<String>();
        nuevos.add(todos);
        nuevos.addAll(opciones);
        // Una sola sustitución evita retirar transitoriamente el elemento elegido del skin.
        selector.getItems().setAll(nuevos);
        selector.getSelectionModel().select(seleccionado);
    }

    private Integer entero(String valor, String nombre) {
        if (valor == null || valor.isBlank()) return null;
        try {
            int n = Integer.parseInt(valor.strip());
            if (n < 0) throw new NumberFormatException();
            return n;
        }
        catch (NumberFormatException e) { throw new IllegalArgumentException(nombre + ": cantidad no válida."); }
    }
    private BigDecimal decimal(String valor, String nombre) {
        if (valor == null || valor.isBlank()) return null;
        try {
            BigDecimal n = new BigDecimal(valor.strip().replace(',', '.'));
            if (n.signum() < 0) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) { throw new IllegalArgumentException(nombre + ": importe no válido."); }
    }
}
