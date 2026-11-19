package com.gatrix.sistemaGatrix.controller;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.jar.JarFile;
import static org.junit.jupiter.api.Assertions.*;

/** Solo artefacto: ejecutar explícitamente tras package, sin datasource ni toolkit FX. */
class DistribucionAcademicaJarIT {
    Path artifact() { return Path.of(System.getProperty("gatrix.testJar")); }

    @Test void distribucionNoIncluyeConfiguracionLocalDeDesarrollo() throws Exception {
        try (var jar = new JarFile(artifact().toFile())) {
            assertNull(jar.getEntry("BOOT-INF/classes/application-dev.properties"),
                    "El JAR distribuye configuración local ignorada por Git");
            assertNotNull(jar.getEntry("BOOT-INF/classes/application.properties"));
            assertNotNull(jar.getEntry("BOOT-INF/classes/application-dev.properties.example"));
        }
    }

    @Test void clasesYRecursosCoincidenConElWorkspaceSinRutasPersonales() throws Exception {
        try (var jar = new JarFile(artifact().toFile()); var paths = Files.walk(Path.of("target/classes"))) {
            var files = paths.filter(Files::isRegularFile).toList();
            int classes = 0, fxml = 0, css = 0, images = 0;
            for (var file : files) {
                String relative = Path.of("target/classes").relativize(file).toString().replace('\\', '/');
                if (!(relative.endsWith(".class") || relative.startsWith("views/") || relative.startsWith("css/") || relative.startsWith("images/"))) continue;
                var entry = jar.getEntry("BOOT-INF/classes/" + relative);
                assertNotNull(entry, relative);
                try (var input = jar.getInputStream(entry)) {
                    assertArrayEquals(Files.readAllBytes(file), input.readAllBytes(), relative);
                }
                if (relative.endsWith(".class")) classes++;
                if (relative.endsWith(".fxml")) fxml++;
                if (relative.endsWith(".css")) css++;
                if (relative.startsWith("images/")) images++;
                if (relative.endsWith(".fxml") || relative.endsWith(".css")) {
                    assertFalse(java.util.regex.Pattern.compile("(?i)[a-z]:[/\\\\](?:users|program files)[/\\\\]|file:/").matcher(Files.readString(file)).find(), relative);
                }
            }
            assertTrue(classes>0); assertTrue(fxml>0); assertTrue(css>0); assertTrue(images>0);
            assertEquals("org.springframework.boot.loader.launch.JarLauncher", jar.getManifest().getMainAttributes().getValue("Main-Class"));
            System.out.printf("7F1 JAR: clases=%d FXML=%d CSS=%d imagenes=%d%n", classes, fxml, css, images);
        }
    }
}
