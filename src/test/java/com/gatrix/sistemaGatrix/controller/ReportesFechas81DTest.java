package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.ReporteIngresosController.Periodo;
import com.gatrix.sistemaGatrix.util.validation.FormValidator;
import javafx.animation.PauseTransition;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.time.LocalDate;
import java.util.concurrent.*;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportesFechas81DTest {
    @org.junit.jupiter.api.io.TempDir java.nio.file.Path carpeta;
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }
    private Reportes81UiTest.Vista abrir() throws Exception {
        return new Reportes81UiTest.Vista(getClass().getResource("/views/dialogos/reporte-ingresos.fxml"));
    }
    static void esperarValidacion() throws Exception {
        var listo = new CountDownLatch(1);
        fx(() -> { var pausa = new PauseTransition(Duration.millis(450));
            pausa.setOnFinished(e -> listo.countDown()); pausa.play(); });
        assertTrue(listo.await(5, TimeUnit.SECONDS));
    }
    static boolean rojo(DatePicker campo) { return campo.getStyleClass().contains(FormValidator.ERROR_CLASS); }
    static void guardarCaptura(javafx.scene.Parent root, String nombre) throws Exception {
        // Captura del estado final del layout, sin la opacidad transitoria de entrada.
        root.setOpacity(1);
        if (root instanceof javafx.scene.layout.Pane pane && !pane.getChildren().isEmpty()) {
            var card = pane.getChildren().getFirst();
            card.setOpacity(1); card.setScaleX(1); card.setScaleY(1); card.setTranslateY(0);
        }
        root.applyCss(); root.layout();
        var imagen = root.snapshot(null, null);
        var png = new java.awt.image.BufferedImage((int) imagen.getWidth(), (int) imagen.getHeight(),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < png.getHeight(); y++) for (int x = 0; x < png.getWidth(); x++)
            png.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target/8-1d/visual"));
        javax.imageio.ImageIO.write(png, "png", java.nio.file.Path.of("target/8-1d/visual", nombre + ".png").toFile());
    }

    @ParameterizedTest @ValueSource(strings = {"texto", "2026-11-22", "31/02/2026", "", "22/11", "29/02/2025", "1/1/2026", "22-11-2026"})
    void inicioEditableInvalidoBloqueaSinUsarElValorAnterior(String texto) throws Exception {
        var v = fxValor(this::abrir);
        try {
            fx(() -> {
                // Instalar la skin antes de editar, como en el diálogo ya abierto por el usuario.
                v.stage.show(); v.root.applyCss(); v.root.layout();
                assertNotNull(v.desde().getValue()); v.desde().getEditor().setText(texto);
            });
            esperarValidacion();
            fx(() -> {
                assertTrue(v.boton().isDisabled(), "El texto inválido no debe exportar el valor anterior");
                assertEquals(texto, v.desde().getEditor().getText());
                assertTrue(rojo(v.desde()), "El error pertenece al campo inicial");
                v.root.applyCss(); v.root.layout();
                assertEquals(javafx.scene.paint.Color.web("#d83e45"),
                        v.desde().getBorder().getStrokes().getFirst().getTopStroke(),
                        "El estado inválido debe producir un borde rojo real tras aplicar CSS");
                assertFalse(rojo(v.hasta()), "El fin no se usa en Diario");
                assertNotNull(v.label("desdeError"));
                assertTrue(v.label("desdeError").isVisible());
                assertFalse(v.label("desdeError").getText().isBlank());
                if (texto.equals("31/02/2026")) {
                    guardarCaptura(v.root, "fecha-imposible");
                }
                try (var selectores = mockConstruction(FileChooser.class)) {
                    v.boton().fire();
                    assertTrue(selectores.constructed().isEmpty());
                }
                verifyNoInteractions(v.service, v.alerts);
            });
        } finally { fx(v::close); }
    }

    @Test void finEsIndependienteYLaRelacionNoMarcaUnaFechaValidaComoInvalida() throws Exception {
        var v = fxValor(this::abrir);
        try {
            fx(() -> { v.tipo().setValue(Periodo.Personalizado);
                v.desde().setValue(LocalDate.of(2026, 11, 20));
                v.hasta().getEditor().setText("incompleta"); });
            esperarValidacion();
            fx(() -> {
                assertFalse(rojo(v.desde())); assertTrue(rojo(v.hasta())); assertTrue(v.boton().isDisabled());
                v.hasta().getEditor().setText("");
            });
            esperarValidacion();
            fx(() -> {
                assertTrue(v.label("hastaError").getText().contains("obligatoria"));
                v.hasta().setValue(LocalDate.of(2026, 11, 19));
            });
            esperarValidacion();
            fx(() -> {
                assertFalse(rojo(v.desde())); assertFalse(rojo(v.hasta()));
                assertTrue(v.label("rangoError").isVisible());
                assertTrue(v.label("rangoError").getText().contains("posterior"));
                v.stage.show();
                guardarCaptura(v.root, "rango-invertido");
                assertTrue(v.boton().isDisabled());
                v.hasta().getEditor().setText("21/11/2026");
            });
            esperarValidacion();
            fx(() -> {
                assertFalse(rojo(v.desde())); assertFalse(rojo(v.hasta())); assertFalse(v.boton().isDisabled());
                v.root.applyCss();
                assertNotEquals(javafx.scene.paint.Color.web("#d83e45"),
                        v.hasta().getBorder().getStrokes().getFirst().getTopStroke());
                assertFalse(v.label("hastaError").isVisible()); assertFalse(v.label("rangoError").isVisible());
                assertTrue(v.label("periodoAplicado").getText().contains("20/11/2026 al 21/11/2026"));
                verifyNoInteractions(v.service, v.alerts);
            });
        } finally { fx(v::close); }
    }

    @Test void cambioDeModalidadConservaTextoEIgnoraSoloElFinNoAplicable() throws Exception {
        var v = fxValor(this::abrir);
        try {
            fx(() -> { v.tipo().setValue(Periodo.Personalizado); v.hasta().getEditor().setText("sin fecha"); });
            esperarValidacion();
            for (var periodo : new Periodo[]{Periodo.Diario, Periodo.Semanal, Periodo.Mensual}) {
                fx(() -> { v.tipo().setValue(periodo); assertFalse(v.boton().isDisabled());
                    assertFalse(rojo(v.hasta())); assertEquals("sin fecha", v.hasta().getEditor().getText()); });
            }
            fx(() -> v.tipo().setValue(Periodo.Personalizado));
            esperarValidacion();
            fx(() -> { assertTrue(rojo(v.hasta())); assertTrue(v.boton().isDisabled()); verifyNoInteractions(v.service); });
        } finally { fx(v::close); }
    }

    @Test void perderFocoNoDescartaLaEntradaErroneaYSePuedeCorregirSinReabrir() throws Exception {
        var v = fxValor(this::abrir);
        try {
            fx(() -> { v.stage.show(); v.desde().getEditor().requestFocus(); });
            fx(() -> { v.desde().getEditor().setText("31/02/2026"); v.tipo().requestFocus(); });
            esperarValidacion();
            fx(() -> { assertEquals("31/02/2026", v.desde().getEditor().getText()); assertTrue(rojo(v.desde()));
                v.desde().getEditor().setText("28/02/2026"); });
            esperarValidacion();
            fx(() -> { assertFalse(rojo(v.desde())); assertFalse(v.boton().isDisabled());
                assertTrue(v.label("periodoAplicado").getText().contains("28/02/2026")); verifyNoInteractions(v.service); });
            fx(() -> { v.desde().setValue(null); v.desde().getEditor().requestFocus(); });
            fx(() -> { v.desde().getEditor().setText("texto sin fecha anterior"); v.tipo().requestFocus(); });
            esperarValidacion();
            fx(() -> {
                assertEquals("texto sin fecha anterior", v.desde().getEditor().getText());
                assertTrue(rojo(v.desde()));
                v.desde().getEditor().setText("");
            });
            esperarValidacion();
            fx(() -> assertEquals("", v.desde().getEditor().getText()));
        } finally { fx(v::close); }
    }

    @Test void exportaElPeriodoEscritoAunqueNoSeHayaConfirmadoConEnter() throws Exception {
        fx(() -> {
            try (var v = abrir(); var selectores = mockConstruction(FileChooser.class, (selector, contexto) -> {
                when(selector.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList());
                when(selector.showSaveDialog(any())).thenReturn(carpeta.resolve("rango.pdf").toFile());
            })) {
                v.tipo().setValue(Periodo.Personalizado);
                v.desde().getEditor().setText("01/10/2026");
                v.hasta().getEditor().setText("22/11/2026");
                assertFalse(v.boton().isDisabled());
                v.boton().fire();
                FxTestSupport.await(v.loader.getController());
                verify(v.service).exportar(argThat(p -> p.desde().equals(LocalDate.of(2026, 10, 1))
                                && p.hasta().equals(LocalDate.of(2026, 11, 22))
                                && p.finExclusivo().equals(LocalDate.of(2026, 11, 23).atStartOfDay())),
                        eq(com.gatrix.sistemaGatrix.model.service.ReporteExportacionService.Formato.PDF),
                        any(), eq(false), any(), any());
            }
        });
    }
}
