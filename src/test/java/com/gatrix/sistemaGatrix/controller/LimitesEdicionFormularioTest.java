package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.formularios.*;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.service.AtencionService.FichaVehiculo;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Edición y paste() JavaFX reales; portapapeles sintético, sin datasource. */
class LimitesEdicionFormularioTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }
    static int maximo(String campo) { return switch (campo) { case "nombre" -> 120; case "modelo" -> 50; default -> 30; }; }
    static String formulario(String campo) { return campo.equals("nombre") ? "producto-form" : "atencion-form"; }
    static TextField campo(GuardadoFormularioTest.Fixture f, String nombre) { return (TextField) f.loader.getNamespace().get(nombre); }

    @ParameterizedTest @ValueSource(strings = {"modelo", "tipoVehiculo"})
    @EnabledIfSystemProperty(named = "gatrix.testJar", matches = ".+")
    void limitesDeEdicionTambienFuncionanConFxmlDelJar(String nombre) throws Exception {
        var archivo = java.nio.file.Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath();
        var recurso = java.net.URI.create("jar:" + archivo.toUri() + "!/BOOT-INF/classes/views/formularios/atencion-form.fxml").toURL();
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture("atencion-form", recurso)) {
            f.configurar(null); TextField texto = campo(f, nombre);
            texto.setText("x".repeat(maximo(nombre))); texto.appendText("z");
            assertEquals("x".repeat(maximo(nombre)), texto.getText());
            texto.selectAll(); pegar(texto, "y".repeat(maximo(nombre) + 1));
            assertEquals("x".repeat(maximo(nombre)), texto.getText());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"nombre", "modelo", "tipoVehiculo"})
    void escrituraRespetaMaximoSinModificarEspaciosNiOtrosCampos(String nombre) throws Exception {
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture(formulario(nombre))) {
            f.configurar(null); f.completar(); f.stage.show();
            TextField texto = campo(f, nombre); texto.clear();
            for (int i = 0; i < maximo(nombre); i++) texto.appendText("a");
            assertEquals("a".repeat(maximo(nombre)), texto.getText());
            texto.appendText("b");
            assertEquals("a".repeat(maximo(nombre)), texto.getText(), "Debe rechazar el carácter excedente");
            texto.selectAll(); texto.replaceSelection("  dato legítimo  ");
            assertEquals("  dato legítimo  ", texto.getText());
            texto.selectAll(); texto.deleteText(texto.getSelection()); assertEquals("", texto.getText());
            f.ceroEscrituras();
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"nombre", "modelo", "tipoVehiculo"})
    void pegadoRechazaCambioCompletoYConservaSeleccionYCursor(String nombre) throws Exception {
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture(formulario(nombre))) {
            f.configurar(null); TextField texto = campo(f, nombre);
            texto.setText("abcdef"); texto.selectRange(1, 4);
            int ancla = texto.getAnchor(), cursor = texto.getCaretPosition();
            pegar(texto, "x".repeat(maximo(nombre) + 1));
            assertEquals("abcdef", texto.getText()); assertEquals(ancla, texto.getAnchor()); assertEquals(cursor, texto.getCaretPosition());
            pegar(texto, "XYZ"); assertEquals("aXYZef", texto.getText());
            texto.selectAll(); pegar(texto, "x".repeat(maximo(nombre)));
            assertEquals("x".repeat(maximo(nombre)), texto.getText());
            texto.positionCaret(1); pegar(texto, "z");
            assertEquals("x".repeat(maximo(nombre)), texto.getText());
            texto.selectAll(); pegar(texto, "x".repeat(maximo(nombre) + 1));
            assertEquals("x".repeat(maximo(nombre)), texto.getText(), "No debe truncar el pegado");
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"nombre", "modelo", "tipoVehiculo"})
    void historicoInvalidoSePrecargaIntactoBloqueaGuardarYPermiteCorregir(String nombre) throws Exception {
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture(formulario(nombre)); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos); f.configurar(null); f.completar();
            String historico = "x".repeat(maximo(nombre) + 5);
            if (nombre.equals("nombre")) {
                var producto = Producto.builder().idProducto(1).nombre(historico).categoria("Químicos")
                        .stock(5).minimo(2).costo(BigDecimal.TEN).proveedor("Proveedor").build();
                ((ProductoFormController) f.controller).configure(producto, null);
                assertEquals("Proveedor", campo(f, "proveedor").getText()); assertEquals("5", campo(f, "stock").getText());
            } else {
                f.orden.getVehiculo().setColor("Rojo");
                if (nombre.equals("modelo")) f.orden.getVehiculo().setModelo(historico);
                else f.orden.getVehiculo().setTipoVehiculo(historico);
                f.configurar(null); assertEquals("Rojo", campo(f, "color").getText());
                assertEquals("ABC-123", campo(f, "placa").getText());
            }
            TextField texto = campo(f, nombre); assertEquals(historico, texto.getText());
            f.stage.show(); f.guardar(); f.ceroEscrituras(); assertTrue(f.stage.isShowing());
            texto.deleteText(0, 1); assertEquals(historico.substring(1), texto.getText());
            String trasBorrar = texto.getText(); texto.appendText("z"); assertEquals(trasBorrar, texto.getText());
            texto.selectAll(); texto.replaceSelection("x".repeat(maximo(nombre)));
            assertEquals(maximo(nombre), texto.getLength());
            f.guardar(); f.unaEscritura(); assertFalse(f.stage.isShowing());
        }});
    }

    @Test void fichaRecuperadaNoRecortaAtributosHistoricos() throws Exception {
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture("atencion-form")) {
            f.configurar(null);
            var metodo = AtencionFormController.class.getDeclaredMethod("presentarVehiculos", java.util.List.class, String.class, java.util.function.BooleanSupplier.class); metodo.setAccessible(true);
            metodo.invoke(f.controller, java.util.List.of(new FichaVehiculo(1, "ABC-123", "Toyota", "m".repeat(51), "Rojo", "t".repeat(31))),
                    "ABC-123", (java.util.function.BooleanSupplier) () -> true);
            assertEquals("m".repeat(51), campo(f, "modelo").getText());
            assertEquals("t".repeat(31), campo(f, "tipoVehiculo").getText());
            assertEquals("Rojo", campo(f, "color").getText());
            f.guardar(); f.ceroEscrituras();
        }});
    }

    @ParameterizedTest @ValueSource(ints = {30, 31})
    void caracterizacionColorMantieneSuValidacionAlGuardar(int longitud) throws Exception {
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture("atencion-form")) {
            f.configurar(null); TextField color = campo(f, "color");
            assertNull(color.getTextFormatter(), "No introducir un filtro nuevo en Color");
            color.setText("c".repeat(longitud)); f.stage.show(); f.guardar();
            if (longitud == 30) { f.unaEscritura(); assertFalse(f.stage.isShowing()); }
            else { f.ceroEscrituras(); assertTrue(f.stage.isShowing()); assertEquals("c".repeat(31), color.getText()); }
        }});
    }

    static void pegar(TextField campo, String texto) {
        var clipboard = mock(Clipboard.class); when(clipboard.hasString()).thenReturn(true); when(clipboard.getString()).thenReturn(texto);
        try (var sistema = mockStatic(Clipboard.class)) { sistema.when(Clipboard::getSystemClipboard).thenReturn(clipboard); campo.paste(); }
    }
}
