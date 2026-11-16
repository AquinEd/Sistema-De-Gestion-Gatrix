package com.gatrix.sistemaGatrix.controller;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.nio.file.Path;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Después de package, FXML y CSS del JAR con fábrica Spring y mocks, sin datasource. */
class EmpleadoMascarasJarIT {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }
    @Test void formularioYCssDesdeJarConservanFiltro() throws Exception {
        String base = "jar:" + Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath().toUri()
                + "!/BOOT-INF/classes/";
        fx(() -> { try (var v = new EmpleadoMascarasTest.Vista(
                URI.create(base + "views/formularios/empleado-form.fxml").toURL())) {
            assertEquals(1, v.root.getStylesheets().size());
            for (String css : v.root.getStylesheets()) {
                assertTrue(css.startsWith(base));
                try (var recurso = URI.create(css).toURL().openStream()) { assertTrue(recurso.read() >= 0); }
            }
            v.root.applyCss(); v.root.layout();
            v.dni().replaceSelection("00123456");
            v.dni().replaceSelection("a");
            assertEquals("00123456", v.dni().getText());
            v.dni().selectAll(); v.pegar("123456789");
            assertEquals("00123456", v.dni().getText());
        }});
    }
}
