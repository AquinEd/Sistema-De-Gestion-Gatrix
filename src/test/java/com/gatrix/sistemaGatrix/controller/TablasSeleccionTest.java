package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.HistorialProductoController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.paint.Color;
import javafx.css.PseudoClass;
import javafx.scene.Cursor;
import javafx.scene.input.*;
import javafx.scene.layout.BorderPane;
import javafx.event.Event;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.GenericApplicationContext;

import java.util.List;
import java.util.ArrayList;
import java.time.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TablasSeleccionTest {
    private static final PseudoClass HOVER = PseudoClass.getPseudoClass("hover");
    @BeforeAll static void iniciar() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); }
        catch (IllegalStateException e) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test void historialDistingueSeleccionInclusoSinFoco() throws Exception {
        enFx(() -> {
            try (var f = new Historial()) {
                var fila = f.fila(0);
                var fondoNormal = fila.getBackground();
                f.tabla.requestFocus();
                assertSame(f.tabla, f.tabla.getScene().getFocusOwner());
                f.tabla.getSelectionModel().selectFirst();
                f.layout();
                assertTrue(fila.isSelected());
                assertNotEquals(fondoNormal, fila.getBackground(),
                        "La selección existe pero el fondo blanco general no debe ocultarla");
                ((Button)f.root.lookup(".secondary-btn")).requestFocus();
                f.layout();
                assertFalse(f.tabla.isFocused());
                assertSame(f.movimiento, f.tabla.getSelectionModel().getSelectedItem());
                assertNotEquals(fondoNormal, fila.getBackground(), "La selección debe verse sin foco");
            }
            return null;
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"atencion", "almacen", "finanzas", "empleados"})
    void patronComunConFxmlYControladoresSpring(String modulo) throws Exception {
        enFx(() -> {
            try (var f = new Modulo(modulo)) {
                comprobarEstados(f.root, f.tabla, f.salida);
                Object seleccion = f.tabla.getSelectionModel().getSelectedItem();
                ordenar(f.tabla);
                assertSame(seleccion, f.tabla.getSelectionModel().getSelectedItem());
                layout(f.root);
                capturar(f.root, modulo);
                f.actualizar(); FxTestSupport.awaitAll();
                Object trasRefresco = f.tabla.getSelectionModel().getSelectedItem();
                assertTrue(trasRefresco == null || f.tabla.getItems().contains(trasRefresco));
                if (!modulo.equals("finanzas")) assertSame(seleccion, trasRefresco);
                layout(f.root);
                f.vaciar.run();
                f.actualizar(); FxTestSupport.awaitAll();
                layout(f.root);
                assertTrue(f.tabla.getItems().isEmpty());
                assertNull(f.tabla.getSelectionModel().getSelectedItem());
            }
            return null;
        });
    }

    @Test void botonesDeEmpleadoConservanCursorYUnaSolaAccion() throws Exception {
        enFx(() -> {
            try (var f = new Modulo("empleados")) {
                var fila = fila(f.tabla, 1);
                var editar = fila.lookupAll(".emp-mini-btn").stream().filter(Button.class::isInstance)
                        .map(Button.class::cast).filter(b -> "Editar empleado".equals(b.getTooltip().getText()))
                        .findFirst().orElseThrow();
                var ver = fila.lookupAll(".emp-mini-btn").stream().filter(Button.class::isInstance)
                        .map(Button.class::cast).filter(b -> "Ver detalles".equals(b.getTooltip().getText()))
                        .findFirst().orElseThrow();
                assertEquals(Cursor.HAND, editar.getCursor());
                assertEquals(Cursor.HAND, ver.getCursor());
                var cambios = new java.util.concurrent.atomic.AtomicInteger();
                f.tabla.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> cambios.incrementAndGet());
                ver.fire(); FxTestSupport.awaitAll();
                assertEquals(1, cambios.get());
                assertEquals(1, f.tabla.getSelectionModel().getSelectedIndex());
                layout(f.root);
                for (var leyenda : fila.lookupAll(".emp-cell-caption"))
                    assertEquals(Color.web("#42536a"), ((Label)leyenda).getTextFill());
                try (var dialogos = mockStatic(com.gatrix.sistemaGatrix.util.dialog.DialogManager.class)) {
                    editar.fire(); FxTestSupport.awaitAll();
                    dialogos.verify(() -> com.gatrix.sistemaGatrix.util.dialog.DialogManager.show(
                            eq("/views/formularios/empleado-form.fxml"), any()), times(1));
                    dialogos.verifyNoMoreInteractions();
                }
            }
            return null;
        });
    }

    @Test void historialHoverTecladoOrdenacionRefrescoYClicksSinAccionesNuevas() throws Exception {
        enFx(() -> {
            try (var f = new Historial()) {
                var segundo = MovimientoInventario.builder().tipo(TipoMovimiento.SALIDA)
                        .cantidad(1).motivo("Salida sintética").build();
                f.tabla.getItems().add(segundo);
                comprobarEstados(f.root, f.tabla, (Button)f.root.lookup(".secondary-btn"));
                clearInvocations(f.servicio);
                f.tabla.getSelectionModel().clearSelection();
                var fila = f.fila(0);
                var destino = fila.lookup(".table-cell");
                var punto = destino.localToScene(10, 10);
                // Eventos reales del skin: pulsación selecciona, clic/doble clic no abren ni recargan.
                for (int veces : new int[]{1, 2}) {
                    for (var tipo : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
                        Event.fireEvent(destino, new MouseEvent(tipo, 10, 10, 10, 10, MouseButton.PRIMARY,
                                veces, false, false, false, false, tipo == MouseEvent.MOUSE_PRESSED,
                                false, false, false, false, true, new PickResult(destino, punto.getX(), punto.getY())));
                    }
                    assertSame(f.movimiento, f.tabla.getSelectionModel().getSelectedItem());
                }
                verifyNoInteractions(f.servicio);
                var columna = f.tabla.getColumns().get(2);
                f.tabla.getSortOrder().setAll(columna);
                f.tabla.sort();
                assertSame(f.movimiento, f.tabla.getSelectionModel().getSelectedItem());
                f.tabla.refresh();
                f.layout();
                assertSame(f.movimiento, f.tabla.getSelectionModel().getSelectedItem());
                assertEquals(Color.web("#dcecff"), fondo(f.fila(f.tabla.getSelectionModel().getSelectedIndex())));
                capturar(f.root, "historial");
                f.tabla.getItems().setAll(segundo);
                assertNotSame(f.movimiento, f.tabla.getSelectionModel().getSelectedItem());
                f.tabla.getItems().clear();
                f.layout();
                assertNull(f.tabla.getSelectionModel().getSelectedItem());
                assertEquals(-1, f.tabla.getSelectionModel().getSelectedIndex());
            }
            return null;
        });
    }

    private static void comprobarEstados(Parent root, TableView<?> tabla, Button salida) {
        assertTrue(tabla.getStyleClass().contains("gatrix-selection-table"));
        assertEquals(SelectionMode.SINGLE, tabla.getSelectionModel().getSelectionMode());
        tabla.getSelectionModel().clearSelection();
        layout(root);
        var fila = fila(tabla, 0);
        assertEquals(Color.WHITE, fondo(fila));
        assertEquals(Cursor.DEFAULT, fila.getCursor());
        // Pseudoclase real sobre skin real: resultado CSS independiente del ratón del usuario.
        fila.pseudoClassStateChanged(HOVER, true);
        layout(root);
        assertEquals(Color.web("#f0f6ff"), fondo(fila));
        tabla.requestFocus();
        assertSame(tabla, tabla.getScene().getFocusOwner());
        tabla.getSelectionModel().selectFirst();
        layout(root);
        assertTrue(fila.isSelected());
        assertEquals(Color.web("#dcecff"), fondo(fila));
        fila.pseudoClassStateChanged(HOVER, false);
        layout(root);
        assertEquals(Color.web("#dcecff"), fondo(fila));
        Object seleccion = tabla.getSelectionModel().getSelectedItem();
        salida.requestFocus();
        layout(root);
        assertFalse(tabla.isFocused());
        assertSame(seleccion, tabla.getSelectionModel().getSelectedItem());
        assertEquals(Color.web("#dcecff"), fondo(fila));
        for (var nodo : fila.lookupAll(".table-cell")) {
            var celda = (TableCell<?, ?>)nodo;
            assertEquals(Color.web("#12223a"), celda.getTextFill());
            assertTrue(celda.getBackground().getFills().stream()
                    .allMatch(fill -> Color.TRANSPARENT.equals(fill.getFill())));
        }
        var vacia = tabla.lookupAll(".table-row-cell").stream().filter(TableRow.class::isInstance)
                .map(TableRow.class::cast).filter(TableRow::isEmpty).findFirst().orElseThrow();
        vacia.pseudoClassStateChanged(HOVER, true);
        layout(root);
        assertEquals(Cursor.DEFAULT, vacia.getCursor());
        assertEquals(Color.WHITE, fondo(vacia));
        vacia.pseudoClassStateChanged(HOVER, false);
        var noSeleccionada = fila(tabla, 1);
        noSeleccionada.setDisable(true);
        noSeleccionada.pseudoClassStateChanged(HOVER, true);
        layout(root);
        assertEquals(Color.WHITE, fondo(noSeleccionada));
        assertEquals(Cursor.DEFAULT, noSeleccionada.getCursor());
        noSeleccionada.setDisable(false);
        noSeleccionada.pseudoClassStateChanged(HOVER, false);
        tabla.requestFocus();
        for (var tipo : List.of(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED)) {
            Event.fireEvent(tabla, new KeyEvent(tipo, "", "", KeyCode.DOWN, false, false, false, false));
        }
        layout(root);
        assertEquals(1, tabla.getSelectionModel().getSelectedIndex(), "Flecha abajo usa navegación JavaFX");
        assertEquals(Color.web("#dcecff"), fondo(fila(tabla, 1)));
        salida.requestFocus();
        layout(root);
        assertSame(salida, tabla.getScene().getFocusOwner());
        assertEquals(Color.web("#dcecff"), fondo(fila(tabla, 1)));
    }

    private static Color fondo(TableRow<?> fila) {
        return (Color)fila.getBackground().getFills().getLast().getFill();
    }
    private static <T> void ordenar(TableView<T> tabla) {
        var columna = tabla.getColumns().getFirst();
        if (columna.isSortable()) {
            tabla.getSortOrder().setAll(columna);
            tabla.sort();
        }
    }
    private static TableRow<?> fila(TableView<?> tabla, int indice) {
        return tabla.lookupAll(".table-row-cell").stream().filter(TableRow.class::isInstance)
                .map(TableRow.class::cast).filter(r -> r.getIndex() == indice).findFirst().orElseThrow();
    }
    private static void layout(Parent root) { root.applyCss(); root.layout(); root.applyCss(); root.layout(); }
    private static void capturar(Parent root, String nombre) throws Exception {
        var img = root.snapshot(null, null);
        var salida = new BufferedImage((int)img.getWidth(), (int)img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < salida.getHeight(); y++) for (int x = 0; x < salida.getWidth(); x++)
            salida.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        var path = Path.of("target/tablas-seleccion-5a", nombre + ".png");
        Files.createDirectories(path.getParent());
        ImageIO.write(salida, "png", path.toFile());
    }

    static class Modulo implements AutoCloseable {
        final GenericApplicationContext contexto = new GenericApplicationContext();
        final Stage stage = new Stage();
        final Button salida = new Button("Foco fuera de la tabla");
        final Parent root;
        final TableView<?> tabla;
        final Object controller;
        final Runnable vaciar;

        @SuppressWarnings({"unchecked", "rawtypes"}) Modulo(String nombre) throws Exception {
            var ordenes = new ArrayList<OrdenAtencion>();
            var productos = new ArrayList<Producto>();
            var pagos = new ArrayList<Pago>();
            var empleados = new ArrayList<com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista>();
            vaciar = () -> { ordenes.clear(); productos.clear(); pagos.clear(); empleados.clear(); };
            for (int i = 1; i <= 2; i++) {
                var orden = OrdenAtencion.builder().idOrden(i).estado(EstadoOrden.EN_PROCESO)
                        .fechaHoraIngreso(LocalDate.now().atTime(9, i))
                        .cliente(Cliente.builder().nombreRazon("Cliente sintético " + i).build())
                        .vehiculo(Vehiculo.builder().marca("Marca").placa("TEST-00" + i).build())
                        .detalles(List.of()).build();
                ordenes.add(orden);
                productos.add(Producto.builder().idProducto(i).nombre("Producto sintético " + i)
                        .stock(i).minimo(2).costo(BigDecimal.TEN).build());
                pagos.add(Pago.builder().idPago(i).ordenAtencion(orden).fechaHora(LocalDateTime.now())
                        .metodoPago(MetodoPago.builder().nombre("Efectivo").build())
                        .monto(BigDecimal.TEN).estadoPago(EstadoPago.CONFIRMADO).build());
                empleados.add(new com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista(
                        i, "0000000" + i, "Persona", "Sintética " + i, Cargo.OPERARIO, true, null, false, null));
            }
            var loader = new FXMLLoader(getClass().getResource("/views/modulos/" + nombre + ".fxml"));
            // Contenedor Spring sin autoconfiguración ni datasource; servicios simulados.
            loader.setControllerFactory(tipo -> contexto.getBean(tipo));
            Class tipo = Class.forName("com.gatrix.sistemaGatrix.controller.modulos." + switch(nombre) {
                case "atencion" -> "AtencionController";
                case "almacen" -> "AlmacenController";
                case "finanzas" -> "FinanzasController";
                default -> "EmpleadosController";
            });
            var constructor = tipo.getConstructors()[0];
            var args = new ArrayList<>();
            for (var dependencia : constructor.getParameterTypes()) {
                if (dependencia == Clock.class) { args.add(Clock.systemDefaultZone()); continue; }
                if (dependencia == com.gatrix.sistemaGatrix.util.concurrent.FxExecutor.class) { args.add(FxTestSupport.executor()); continue; }
                args.add(mock(dependencia, inv -> switch (inv.getMethod().getName()) {
                    case "listarOrdenes" -> List.copyOf(ordenes);
                    case "consultar" -> {
                        var resultado = com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.evaluar(
                                ordenes, inv.getArgument(0), LocalDate.now(), inv.getArgument(1));
                        yield new com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Vista(
                                com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.paginar(
                                        resultado.ordenes(), inv.getArgument(2), inv.getArgument(3)), resultado.indicadores());
                    }
                    case "listarProductos" -> List.copyOf(productos);
                    case "listarPagos" -> List.copyOf(pagos);
                    case "listarEmpleados" -> List.copyOf(empleados);
                    default -> RETURNS_DEFAULTS.answer(inv);
                }));
            }
            controller = constructor.newInstance(args.toArray());
            contexto.registerBean(tipo, () -> controller);
            contexto.registerBean(com.gatrix.sistemaGatrix.controller.modulos.FiltrosAlmacenController.class);
            FxTestSupport.register(contexto); contexto.refresh();
            Parent contenido = loader.load(); FxTestSupport.await(loader.getController());
            tabla = (TableView<?>)loader.getNamespace().get("tabla");
            root = new BorderPane(contenido, null, null, salida, null);
            var scene = new Scene(root, 1440, 1000);
            StyleManager.applyModules(scene);
            stage.setScene(scene);
            stage.setOpacity(0);
            stage.show();
            layout(root);
            assertEquals(2, tabla.getItems().size());
        }
        void actualizar() throws Exception { controller.getClass().getMethod("actualizar").invoke(controller); }
        @Override public void close() {
            if (controller instanceof com.gatrix.sistemaGatrix.controller.modulos.AtencionController atencion)
                atencion.cerrar();
            stage.close();
            contexto.close();
        }
    }

    static void enFx(Callable<Void> accion) throws Exception {
        var tarea = new FutureTask<>(accion);
        Platform.runLater(tarea);
        try { tarea.get(30, TimeUnit.SECONDS); }
        catch (ExecutionException e) {
            if (e.getCause() instanceof AssertionError a) throw a;
            throw e;
        }
    }

    static class Historial implements AutoCloseable {
        final ProductoService servicio = mock(ProductoService.class);
        final MovimientoInventario movimiento = MovimientoInventario.builder()
                .tipo(TipoMovimiento.ENTRADA).cantidad(3).motivo("Apertura sintética").build();
        final GenericApplicationContext contexto = new GenericApplicationContext();
        final HistorialProductoController controller = new HistorialProductoController(servicio);
        final Stage stage = new Stage();
        final Parent root;
        final TableView<MovimientoInventario> tabla;

        @SuppressWarnings("unchecked") Historial() throws Exception {
            when(servicio.listarMovimientos(any())).thenReturn(List.of(movimiento));
            contexto.registerBean(HistorialProductoController.class, () -> controller);
            FxTestSupport.register(contexto); contexto.refresh();
            var loader = new FXMLLoader(getClass().getResource("/views/dialogos/historial-producto.fxml"));
            loader.setControllerFactory(contexto::getBean);
            root = loader.load(); FxTestSupport.await(loader.getController());
            tabla = (TableView<MovimientoInventario>)loader.getNamespace().get("tabla");
            controller.configure(Producto.builder().nombre("Producto sintético").build());
            controller.setDialogStage(stage);
            var scene = new Scene(root, 900, 650);
            StyleManager.applyForms(scene);
            stage.setScene(scene);
            stage.setOpacity(0);
            stage.show();
            layout();
        }
        TableRow<?> fila(int indice) {
            return tabla.lookupAll(".table-row-cell").stream().filter(TableRow.class::isInstance)
                    .map(TableRow.class::cast).filter(r -> r.getIndex() == indice).findFirst().orElseThrow();
        }
        void layout() { root.applyCss(); root.layout(); root.applyCss(); root.layout(); }
        @Override public void close() { stage.close(); contexto.close(); }
    }
}
