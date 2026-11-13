package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.AlmacenController;
import com.gatrix.sistemaGatrix.controller.modulos.FiltrosAlmacenController;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Caracterización de diseño y regresión funcional con FXML/CSS reales y fábrica Spring, sin BD. */
class AlmacenUxFiltrosTest {
    @BeforeAll static void iniciar() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); } catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test void textoCategoriaRangosDecimalesYRefrescoConservanCriteriosSinConsultarAlEscribir() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                clearInvocations(f.servicio, f.jdbc);
                f.texto("buscar").setText("champ");
                f.combo("categoria").setValue("Químicos");
                f.texto("stockDesde").setText("2");
                f.texto("stockHasta").setText("5");
                f.texto("costoDesde").setText("12,29");
                f.texto("costoHasta").setText("12.30");
                assertEquals(List.of(f.champu), f.tabla.getItems());
                verifyNoInteractions(f.servicio, f.jdbc);
                f.tabla.getSelectionModel().select(f.champu);
                f.boton("btnOrdenar").fire();
                f.boton("btnRefrescar").fire();
                verify(f.servicio, times(1)).listarProductos();
                verify(f.servicio, times(1)).contarMovimientos();
                verify(f.servicio, never()).contarCategorias();
                assertEquals(List.of(f.champu), f.tabla.getItems());
                assertSame(f.champu, f.tabla.getSelectionModel().getSelectedItem());
                assertFalse(f.tabla.getSortOrder().isEmpty());
                assertFalse(f.boton("btnHistorial").isDisabled());
                clearInvocations(f.servicio, f.jdbc);
                f.boton("btnLimpiar").fire();
                assertEquals(3, f.tabla.getItems().size());
                assertEquals("", f.texto("buscar").getText());
                for (String id : List.of("stockDesde", "stockHasta", "costoDesde", "costoHasta"))
                    assertEquals("", f.texto(id).getText());
                verifyNoInteractions(f.servicio, f.jdbc);
                f.texto("buscar").setText("inexistente");
                f.texto("buscar").setText("cepillo");
                assertEquals(List.of(f.cepillo), f.tabla.getItems(), "No hay tareas ni resultados anteriores pendientes");
            }
        });
    }

    @Test void refrescarConservaCategoriaEnSeleccionYEnCeldaVisible() throws Exception {
        Vista f = fxValor(Vista::new);
        try {
            fx(() -> f.combo("categoria").getSelectionModel().select("Químicos"));
            esperarPulso();
            fx(() -> comprobarSeleccionVisible(f.combo("categoria"), "Químicos"));
            for (int i = 0; i < 3; i++) {
                fx(() -> {
                    clearInvocations(f.servicio, f.jdbc);
                    f.boton("btnRefrescar").fire();
                });
                esperarPulso();
                fx(() -> {
                    comprobarSeleccionVisible(f.combo("categoria"), "Químicos");
                    assertEquals(List.of(f.champu, f.sinProveedor), f.tabla.getItems());
                    verify(f.servicio, times(1)).listarProductos();
                    verify(f.servicio, times(1)).contarMovimientos();
                    verifyNoMoreInteractions(f.servicio);
                    verify(f.jdbc, times(1)).query(anyString(), org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.RowMapper<Object>>any());
                    verifyNoMoreInteractions(f.jdbc);
                });
            }
            fx(() -> f.combo("categoria").getSelectionModel().select("Accesorios"));
            esperarPulso();
            fx(() -> {
                comprobarSeleccionVisible(f.combo("categoria"), "Accesorios");
                assertEquals(List.of(f.cepillo), f.tabla.getItems());
                f.boton("btnLimpiar").fire();
            });
            esperarPulso();
            fx(() -> {
                comprobarSeleccionVisible(f.combo("categoria"), "Todas las categorías");
                assertEquals(3, f.tabla.getItems().size());
            });
        } finally { fx(f::close); }
    }

    private static void comprobarSeleccionVisible(ComboBox<String> combo, String valor) {
        var celda = combo.getChildrenUnmodifiable().stream().filter(ListCell.class::isInstance)
                .map(n -> (ListCell<?>)n).findFirst().orElseThrow();
        assertNotNull(celda, "Skin real del ComboBox");
        assertTrue(celda.getHeight() >= celda.minHeight(-1) - 0.5, "Texto de categoría sin recorte vertical");
        assertAll(
                () -> assertEquals(valor, celda.getText(), "Texto realmente mostrado"),
                () -> assertEquals(valor, combo.getValue(), "Valor del filtro"),
                () -> assertEquals(valor, combo.getSelectionModel().getSelectedItem(), "Elemento seleccionado"),
                () -> assertEquals(combo.getItems().indexOf(valor), combo.getSelectionModel().getSelectedIndex(), "Índice de selección")
        );
    }

    @Test void refrescarConservaVisualmenteCategoriaProveedorYTodosLosRangos() throws Exception {
        Vista f = fxValor(Vista::new);
        try {
            fx(() -> {
                f.combo("categoria").getSelectionModel().select("Químicos");
                f.combo("proveedor").getSelectionModel().select("Sin proveedor");
                f.texto("buscar").setText("champ");
                f.texto("stockDesde").setText("2"); f.texto("stockHasta").setText("8");
                f.texto("costoDesde").setText("12,29"); f.texto("costoHasta").setText("12.30");
                f.boton("btnRefrescar").fire();
            });
            esperarPulso();
            fx(() -> {
                comprobarSeleccionVisible(f.combo("categoria"), "Químicos");
                comprobarSeleccionVisible(f.combo("proveedor"), "Sin proveedor");
                assertEquals("champ", f.texto("buscar").getText());
                assertEquals("2", f.texto("stockDesde").getText());
                assertEquals("8", f.texto("stockHasta").getText());
                assertEquals("12,29", f.texto("costoDesde").getText());
                assertEquals("12.30", f.texto("costoHasta").getText());
                assertEquals(List.of(f.champu), f.tabla.getItems());
            });
        } finally { fx(f::close); }
    }

    // Caracterización visual de la corrección: controles/Scene, CSS compartido y FXML reales.
    @Test void estilosCompartidosYMostrarOcultarConservanValoresSinEspacioResidual() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                var grupos = (javafx.scene.layout.FlowPane)f.control("grupos");
                var panel = (javafx.scene.layout.VBox)f.control("panelFiltros");
                for (int ancho : new int[]{1100, 1720}) {
                    f.root.resize(ancho, 1100);
                    f.layout();
                    assertFalse(grupos.isVisible());
                    assertFalse(grupos.isManaged());
                    double alturaCerrada = panel.getHeight();
                    assertTrue(f.avanzados().getStyleClass().contains("secondary-btn"));
                    assertEquals(f.boton("btnRefrescar").getFont(), f.avanzados().getFont());
                    assertEquals(f.boton("btnRefrescar").getTextFill(), f.avanzados().getTextFill());
                    assertTrue(f.avanzados().getText().startsWith("▸ Mostrar"));
                    f.avanzados().fire();
                    f.layout();
                    assertTrue(grupos.isVisible());
                    assertTrue(grupos.isManaged());
                    assertTrue(f.avanzados().getText().startsWith("▾ Ocultar"));
                    assertTrue(panel.getHeight() > alturaCerrada);
                    var etiqueta = f.mensaje("categoriaLabel");
                    for (String id : List.of("estadoLabel", "proveedorLabel", "stockLabel", "costoLabel")) {
                        assertEquals(etiqueta.getFont(), f.mensaje(id).getFont());
                        assertEquals(etiqueta.getTextFill(), f.mensaje(id).getTextFill());
                    }
                    for (String id : List.of("stockDesde", "costoDesde")) assertEquals("Mínimo", f.texto(id).getPromptText());
                    for (String id : List.of("stockHasta", "costoHasta")) assertEquals("Máximo", f.texto(id).getPromptText());
                    assertEquals(f.texto("stockDesde").getFont(), f.texto("costoDesde").getFont());
                    assertEquals(f.texto("stockDesde").getHeight(), f.texto("costoDesde").getHeight(), 0.5);
                    f.texto("stockDesde").setText("1");
                    f.texto("costoDesde").setText("12,30");
                    var esperados = List.copyOf(f.tabla.getItems());
                    f.capturar("correccion-filtros-abiertos-" + ancho + ".png");
                    clearInvocations(f.servicio, f.jdbc);
                    f.avanzados().fire();
                    f.layout();
                    assertFalse(grupos.isManaged());
                    assertEquals(alturaCerrada, panel.getHeight(), 1);
                    assertEquals("1", f.texto("stockDesde").getText());
                    assertEquals("12,30", f.texto("costoDesde").getText());
                    assertEquals(esperados, f.tabla.getItems());
                    assertTrue(f.avanzados().getText().contains("Activos"));
                    verifyNoInteractions(f.servicio, f.jdbc);
                    f.capturar("correccion-filtros-cerrados-" + ancho + ".png");
                    f.boton("btnLimpiar").fire();
                }
            }
        });
    }

    @Test void rangosAbiertosInvalidosOverflowYMascarasNoConsultan() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                clearInvocations(f.servicio, f.jdbc);
                f.texto("stockDesde").setText("6");
                assertEquals(List.of(f.cepillo), f.tabla.getItems());
                f.texto("stockHasta").setText("5");
                assertTrue(f.tabla.getItems().isEmpty());
                assertFalse(f.mensaje("stockError").getText().isEmpty());
                f.boton("btnRefrescar").fire();
                verifyNoInteractions(f.servicio, f.jdbc);
                f.texto("stockDesde").clear();
                assertEquals(2, f.tabla.getItems().size());
                f.texto("stockHasta").setText("2147483648");
                assertTrue(f.tabla.getItems().isEmpty());
                assertTrue(f.mensaje("stockError").getText().contains("no válida"));
                f.boton("btnLimpiar").fire();
                f.texto("costoDesde").setText("12,30");
                assertEquals(2, f.tabla.getItems().size());
                f.texto("costoHasta").setText("12.29");
                assertTrue(f.tabla.getItems().isEmpty());
                assertFalse(f.mensaje("costoError").getText().isEmpty());
                f.texto("costoDesde").clear();
                assertEquals(1, f.tabla.getItems().size());
                f.texto("costoHasta").setText("1.234");
                assertEquals("12.29", f.texto("costoHasta").getText(), "Máscara previa: dos decimales");
                f.boton("btnLimpiar").fire();
                f.texto("stockDesde").setText("0");
                assertEquals(3, f.tabla.getItems().size());
                verifyNoInteractions(f.servicio, f.jdbc);
            }
        });
    }

    @Test void estadoYProveedorConservanMarcadorSinRegistrarSinColision() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                f.combo("estado").setValue("Crítico");
                assertEquals(List.of(f.sinProveedor), f.tabla.getItems());
                f.combo("proveedor").setValue("Sin proveedor");
                assertTrue(f.tabla.getItems().isEmpty());
                f.combo("estado").setValue("Todos los estados");
                assertEquals(List.of(f.champu), f.tabla.getItems());
                f.boton("btnLimpiar").fire();
                var sinRegistrar = f.combo("proveedor").getItems().stream().filter(v -> v.startsWith("\u0000")).findFirst().orElseThrow();
                f.combo("proveedor").setValue(sinRegistrar);
                assertEquals(List.of(f.sinProveedor, f.cepillo), f.tabla.getItems());
            }
        });
    }

    @Test void refrescoConservaCategoriaYProveedorAunqueDesaparezcanDelCatalogo() throws Exception {
        Vista f = fxValor(Vista::new);
        try {
            fx(() -> {
                f.combo("categoria").getSelectionModel().select("Químicos");
                f.combo("proveedor").getSelectionModel().select("Sin proveedor");
                assertEquals(List.of(f.champu), f.tabla.getItems());
                when(f.servicio.listarProductos()).thenReturn(List.of(f.cepillo));
                clearInvocations(f.servicio);
                f.boton("btnRefrescar").fire();
            });
            esperarPulso();
            fx(() -> {
                assertTrue(f.tabla.getItems().isEmpty());
                comprobarSeleccionVisible(f.combo("categoria"), "Químicos");
                comprobarSeleccionVisible(f.combo("proveedor"), "Sin proveedor");
                assertTrue(f.combo("categoria").getItems().contains("Químicos"));
                assertTrue(f.combo("proveedor").getItems().contains("Sin proveedor"));
                verify(f.servicio, times(1)).listarProductos();
                clearInvocations(f.servicio);
                f.boton("btnLimpiar").fire();
            });
            esperarPulso();
            fx(() -> {
                comprobarSeleccionVisible(f.combo("categoria"), "Todas las categorías");
                comprobarSeleccionVisible(f.combo("proveedor"), "Todos los proveedores");
                assertEquals(List.of(f.cepillo), f.tabla.getItems());
                verifyNoInteractions(f.servicio);
            });
        } finally { fx(f::close); }
    }

    @Test void encabezadoFiltrosYTablaSeAdaptanSinRecortarTrasCambiosRepetidos() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                // Área de módulo aproximada de Shell 960 (sidebar + padding), normal y amplia.
                for (int ancho : new int[]{680, 1100, 1720, 680, 1720}) {
                    f.root.resize(ancho, 900);
                    f.layout();
                    var cabecera = (BorderPane) f.loader.getNamespace().get("encabezado");
                    var acciones = f.boton("btnMovimiento").getParent();
                    var limite = acciones.localToScene(acciones.getLayoutBounds());
                    var borde = cabecera.localToScene(cabecera.getLayoutBounds());
                    assertEquals(borde.getMaxX(), limite.getMaxX(), 1.5, "Acciones al extremo derecho");
                    for (String id : List.of("btnNuevo", "btnMovimiento", "btnLimpiar", "btnRefrescar")) {
                        var b = f.boton(id);
                        assertTrue(b.getWidth() >= b.prefWidth(-1) - 1, id + " sin recorte");
                    }
                    assertTrue(f.tabla.getHeight() >= 235);
                    f.avanzados().setSelected(true);
                    f.layout();
                    assertTrue(f.texto("stockDesde").isVisible());
                    var panel = (Parent) f.loader.getNamespace().get("panelFiltros");
                    assertTrue(panel.getLayoutBounds().getWidth() <= ancho);
                    f.capturar("almacen-" + ancho + ".png");
                    f.avanzados().setSelected(false);
                    f.layout();
                }
                assertNull(getClass().getResource("/views/dialogos/filtros-almacen.fxml"));
                assertFalse(Files.readString(Path.of("src/main/java/com/gatrix/sistemaGatrix/controller/modulos/AlmacenController.java"))
                        .contains("/views/dialogos/filtros-almacen.fxml"));
            }
        });
    }

    @Test void ventanaRealAlternaMinimoNormalYMaximizadaSinPerderFiltros() throws Exception {
        Vista f = fxValor(Vista::new);
        try {
            fx(() -> {
                // Reserva el ancho real de sidebar (220) y una franja para la barra de Shell.
                var sidebar = new javafx.scene.layout.Region();
                sidebar.setPrefWidth(220);
                var barra = new javafx.scene.layout.Region();
                barra.setPrefHeight(90);
                f.stage.getScene().setRoot(new javafx.scene.layout.StackPane());
                var marco = new BorderPane(f.root, barra, null, null, sidebar);
                f.stage.getScene().setRoot(marco);
                f.stage.setMinWidth(960); f.stage.setMinHeight(620);
                f.stage.setWidth(960); f.stage.setHeight(620);
                f.texto("buscar").setText("champ");
            });
            esperarPulso();
            fx(() -> {
                f.layout();
                assertEquals(960, f.stage.getWidth(), 1);
                assertEquals(620, f.stage.getHeight(), 1);
                for (String id : List.of("btnNuevo", "btnMovimiento", "btnLimpiar", "btnRefrescar")) {
                    var boton = f.boton(id);
                    assertTrue(boton.getWidth() >= boton.prefWidth(-1) - 1, id);
                }
                f.capturar("ventana-minima.png");
            });
            for (boolean maximizada : new boolean[]{false, true, false, true, false}) {
                fx(() -> {
                    f.stage.setMaximized(maximizada);
                    if (!maximizada) { f.stage.setWidth(1080); f.stage.setHeight(780); }
                });
                esperarPulso();
                fx(() -> {
                    f.avanzados().setSelected(maximizada);
                    f.layout();
                    assertEquals(maximizada, f.stage.isMaximized());
                    assertEquals(List.of(f.champu), f.tabla.getItems());
                    var encabezado = (BorderPane) f.control("encabezado");
                    var boton = f.boton("btnMovimiento");
                    var borde = encabezado.localToScene(encabezado.getLayoutBounds());
                    var limites = boton.localToScene(boton.getLayoutBounds());
                    assertTrue(limites.getMaxX() <= borde.getMaxX() + 1);
                    assertEquals(borde.getMaxX(), limites.getMaxX(), 2);
                    assertTrue(boton.getWidth() >= boton.prefWidth(-1) - 1);
                    assertTrue(f.tabla.getHeight() >= 235);
                    f.capturar(maximizada ? "ventana-maximizada.png" : "ventana-normal.png");
                });
            }
        } finally { fx(f::close); }
    }

    @Test void dosAperturasAislanControladoresFiltrosYListeners() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                var segundo = new FXMLLoader(getClass().getResource("/views/modulos/almacen.fxml"));
                segundo.setControllerFactory(f.contexto::getBean);
                segundo.load();
                assertNotSame(f.loader.getController(), segundo.getController());
                assertNotSame(f.loader.getNamespace().get("panelFiltrosController"), segundo.getNamespace().get("panelFiltrosController"));
                f.texto("buscar").setText("champ");
                assertEquals(3, ((TableView<?>)segundo.getNamespace().get("tabla")).getItems().size());
                clearInvocations(f.servicio, f.jdbc);
                f.texto("stockHasta").setText("5");
                assertEquals(List.of(f.champu), f.tabla.getItems());
                verifyNoInteractions(f.servicio, f.jdbc);
            }
        });
    }

    @Test void ventanaAmpliaAprovechaAlturaSinScrollExteriorInnecesario() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                f.root.resize(1720, 1100);
                f.avanzados().setSelected(true);
                f.layout();
                ScrollPane scroll = (ScrollPane)f.root;
                assertTrue(scroll.getContent().getLayoutBounds().getHeight() <= scroll.getViewportBounds().getHeight() + 2,
                        "El contenido debe caber cuando hay altura suficiente");
                assertTrue(f.tabla.getHeight() > 500, "La tabla crece al maximizar");
                f.capturar("almacen-amplio-alto.png");
            }
        });
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "gatrix.resourceJar", matches = ".+")
    void fxmlIncluidoYCssCarganDesdeJarConFabricaSpring() throws Exception {
        Path archivo = Path.of(System.getProperty("gatrix.resourceJar")).toAbsolutePath();
        String prefijo;
        try (var jar = new java.util.jar.JarFile(archivo.toFile())) {
            prefijo = jar.getEntry("BOOT-INF/classes/views/modulos/almacen.fxml") == null ? "" : "BOOT-INF/classes/";
            for (String recurso : List.of("views/modulos/almacen.fxml", "views/modulos/filtros-almacen.fxml", "css/almacen.css"))
                assertNotNull(jar.getEntry(prefijo + recurso), recurso);
            assertNull(jar.getEntry(prefijo + "views/dialogos/filtros-almacen.fxml"));
        }
        var url = new java.net.URI("jar:" + archivo.toUri() + "!/" + prefijo + "views/modulos/almacen.fxml").toURL();
        fx(() -> {
            try (var f = new Vista(url)) {
                f.avanzados().setSelected(true);
                f.layout();
                f.combo("categoria").setValue("Químicos");
                assertEquals(2, f.tabla.getItems().size());
                assertFalse(f.root.getStylesheets().isEmpty());
            }
        });
    }

    private static void esperarPulso() throws Exception {
        var listo = new CountDownLatch(1);
        fx(() -> {
            var pausa = new javafx.animation.PauseTransition(javafx.util.Duration.millis(180));
            pausa.setOnFinished(e -> listo.countDown());
            pausa.play();
        });
        assertTrue(listo.await(5, TimeUnit.SECONDS));
    }

    @Test void avisoDeStockSeleccionaIdOcultoPorBusqueda() throws Exception {
        fx(() -> {
            try (var f = new Vista()) {
                f.texto("buscar").setText("cepillo");
                var controlador = (AlmacenController) f.loader.getController();
                assertTrue(controlador.seleccionarAviso(2));
                assertSame(f.sinProveedor, f.tabla.getSelectionModel().getSelectedItem());
                assertTrue(f.texto("buscar").getText().isEmpty());
                assertFalse(controlador.seleccionarAviso(3));
                assertNull(f.tabla.getSelectionModel().getSelectedItem());
            }
        });
    }

    private static class Vista implements AutoCloseable {
        final ProductoService servicio = mock(ProductoService.class);
        final JdbcTemplate jdbc = mock(JdbcTemplate.class);
        final AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext();
        final Producto champu = producto(1, "Champú", "Químicos", 5, "12.30", "Sin proveedor");
        final Producto sinProveedor = producto(2, "Cera", "Químicos", 0, "12.29", null);
        final Producto cepillo = producto(3, "Cepillo", "Accesorios", 10, "20.00", null);
        final FXMLLoader loader;
        final Parent root;
        final Stage stage = new Stage();
        final TableView<Producto> tabla;
        Vista() throws Exception { this(AlmacenUxFiltrosTest.class.getResource("/views/modulos/almacen.fxml")); }
        @SuppressWarnings("unchecked") Vista(java.net.URL recurso) throws Exception {
            loader = new FXMLLoader(recurso);
            when(servicio.listarProductos()).thenReturn(List.of(champu, sinProveedor, cepillo));
            contexto.registerBean(ProductoService.class, () -> servicio);
            contexto.registerBean(JdbcTemplate.class, () -> jdbc);
            contexto.register(AlmacenController.class, FiltrosAlmacenController.class);
            contexto.refresh();
            loader.setControllerFactory(contexto::getBean);
            root = loader.load();
            tabla = (TableView<Producto>) loader.getNamespace().get("tabla");
            var scene = new Scene(root, 1100, 900);
            StyleManager.applyModules(scene);
            stage.setScene(scene);
            stage.setOpacity(0);
            stage.show();
            layout();
        }
        Object control(String id) {
            Object propio = loader.getNamespace().get(id);
            return propio != null ? propio : ((Parent)loader.getNamespace().get("panelFiltros")).lookup("#" + id);
        }
        TextField texto(String id) { return (TextField) control(id); }
        ButtonBase boton(String id) { return (ButtonBase) control(id); }
        @SuppressWarnings("unchecked") ComboBox<String> combo(String id) { return (ComboBox<String>)control(id); }
        Label mensaje(String id) { return (Label)control(id); }
        ToggleButton avanzados() { return (ToggleButton)control("avanzados"); }
        void layout() { for (int i = 0; i < 4; i++) { root.applyCss(); root.layout(); } }
        void capturar(String nombre) throws Exception {
            var imagen = root.snapshot(null, null);
            var salida = new java.awt.image.BufferedImage((int)imagen.getWidth(), (int)imagen.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < salida.getHeight(); y++) for (int x = 0; x < salida.getWidth(); x++)
                salida.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
            var ruta = Path.of("target/almacen-ux-filtros-5d", nombre);
            Files.createDirectories(ruta.getParent());
            javax.imageio.ImageIO.write(salida, "png", ruta.toFile());
        }
        @Override public void close() { stage.close(); contexto.close(); }
    }
    private static Producto producto(int id, String nombre, String categoria, int stock, String costo, String proveedor) {
        return Producto.builder().idProducto(id).nombre(nombre).categoria(categoria).stock(stock).minimo(1)
                .costo(new BigDecimal(costo)).proveedor(proveedor).build();
    }
    private static void fx(Accion accion) throws Exception {
        fxValor(() -> { accion.run(); return null; });
    }
    private static <T> T fxValor(Callable<T> accion) throws Exception {
        var tarea = new FutureTask<T>(accion);
        Platform.runLater(tarea);
        try { return tarea.get(45, TimeUnit.SECONDS); }
        catch (ExecutionException e) {
            if (e.getCause() instanceof AssertionError a) throw a;
            throw e;
        }
    }
    private interface Accion { void run() throws Exception; }
}
