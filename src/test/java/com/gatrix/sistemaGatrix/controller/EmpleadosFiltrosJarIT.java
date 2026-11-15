package com.gatrix.sistemaGatrix.controller;

import javafx.scene.image.ImageView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.net.URI;
import java.nio.file.Path;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Ejecutar explícitamente después de package con -Dgatrix.testJar=target/...jar; sin BD. */
class EmpleadosFiltrosJarIT {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }
    @Test void recursosDelJarConFabricaSpring() throws Exception {
        var archivo=Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath();
        String base="jar:"+archivo.toUri()+"!/BOOT-INF/classes/";
        fx(() -> { try (var v=new EmpleadosFiltrosTest.Vista(URI.create(base+"views/modulos/empleados.fxml").toURL())) {
            assertEquals(2,v.root.getStylesheets().size());
            for (String css : v.root.getStylesheets()) assertTrue(css.startsWith(base),css);
            assertFalse(v.root.lookupAll("ImageView").isEmpty());
            for (var n:v.root.lookupAll("ImageView")) {
                var img=((ImageView)n).getImage(); assertNotNull(img); assertFalse(img.isError(),img.getUrl());
                assertTrue(img.getUrl().startsWith(base));
            }
            assertEquals(36,v.estado().getHeight(),1);
            assertEquals(36,v.refrescar().getHeight(),1);
            v.buscar().setText("ana"); v.estado().setValue("Activos"); v.refrescar().fire();
            assertEquals(1,v.tabla().getItems().size()); assertEquals("Activos",v.estado().getValue());
        }});
    }
}
