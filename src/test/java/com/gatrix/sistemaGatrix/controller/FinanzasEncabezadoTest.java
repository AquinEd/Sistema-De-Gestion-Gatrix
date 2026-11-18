package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.*;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Medición con FXML/CSS reales; la decisión de separación visual no fabrica un RED funcional. */
class FinanzasEncabezadoTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void medirEncabezadoNormalAmplioYMaximizadoSinSolapamiento() throws Exception {
        var vista = fxValor(Vista::new); Stage stage = fxValor(Stage::new);
        try {
            fx(() -> { Scene scene = new Scene(vista.root, 900, 680); StyleManager.applyModules(scene); stage.setScene(scene); stage.show(); });
            for (int ancho : new int[]{820, 900, 1366, 1600, 0}) {
                fx(() -> { if (ancho == 0) stage.setMaximized(true); else { stage.setWidth(ancho); stage.setHeight(900); } });
                Thread.sleep(200);
                fx(() -> {
                    vista.root.applyCss(); vista.root.layout();
                    Node cabecera = vista.root.lookup(".fin-heading");
                    Label titulo = (Label) vista.root.lookup(".fin-page-title");
                    List<Button> botones = cabecera.lookupAll(".button").stream().map(Button.class::cast)
                            .sorted(Comparator.comparingDouble(b -> b.localToScene(b.getLayoutBounds()).getMinX())).toList();
                    assertEquals(List.of("Registrar Pago", "Generar Boleta / Factura", "Cerrar Caja"), botones.stream().map(Button::getText).toList());
                    var limite = cabecera.localToScene(cabecera.getLayoutBounds());
                    var texto = titulo.localToScene(titulo.getLayoutBounds());
                    var primero = botones.getFirst().localToScene(botones.getFirst().getLayoutBounds());
                    double separacion = primero.getMinX() - texto.getMaxX();
                    System.out.printf(Locale.ROOT, "FINANZAS ancho=%.0f maximizada=%s separacionTituloAcciones=%.1f%n", stage.getScene().getWidth(), stage.isMaximized(), separacion);
                    assertTrue(separacion >= 24, "La separación aprobada debe conservarse en todos los tamaños");
                    vista.tabla().getSelectionModel().selectFirst();
                    for (Button boton : botones) {
                        var bounds = boton.localToScene(boton.getLayoutBounds());
                        assertTrue(bounds.getMinX() >= limite.getMinX() - 1 && bounds.getMaxX() <= limite.getMaxX() + 1);
                        assertTrue(bounds.getMaxX() <= stage.getScene().getWidth() + 1);
                        assertFalse(bounds.intersects(texto), "Título y botones no deben solaparse");
                        assertTrue(boton.isFocusTraversable()); assertNotNull(boton.getOnAction());
                        assertTrue(boton.getHeight() >= 30);
                        if (!boton.isDisabled()) {
                            boton.requestFocus(); assertSame(boton, stage.getScene().getFocusOwner());
                        }
                    }
                    for (int i = 1; i < botones.size(); i++) {
                        var anterior = botones.get(i - 1).localToScene(botones.get(i - 1).getLayoutBounds());
                        var actual = botones.get(i).localToScene(botones.get(i).getLayoutBounds());
                        assertFalse(anterior.intersects(actual));
                    }
                    assertNotNull(botones.getFirst().getGraphic()); assertNotNull(botones.getLast().getGraphic());
                    assertEquals(limite.getMaxX(), botones.getLast().localToScene(botones.getLast().getLayoutBounds()).getMaxX(), 1,
                            "Las acciones deben alinearse con el borde derecho del encabezado");
                    capturar(cabecera, "target/aceptacion-7c4/finanzas-" + (ancho == 0 ? "maximizada" : ancho) + ".png");
                });
            }
        } finally { fx(() -> { stage.close(); vista.close(); }); }
    }

    static void capturar(Node node, String destino) throws Exception {
        var imagen = node.snapshot(null, null);
        var salida = new java.awt.image.BufferedImage((int) imagen.getWidth(), (int) imagen.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < salida.getHeight(); y++) for (int x = 0; x < salida.getWidth(); x++) salida.setRGB(x, y, imagen.getPixelReader().getArgb(x, y));
        Path path = Path.of(destino); Files.createDirectories(path.getParent()); javax.imageio.ImageIO.write(salida, "png", path.toFile());
    }
}
