package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.modulos.FinanzasController;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.*;
import org.springframework.context.support.GenericApplicationContext;
import java.net.URI;
import java.nio.file.Path;
import java.util.jar.JarFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Ejecutar explícitamente DESPUÉS de package con -Dgatrix.testJar=target/...jar. Sin BD. */
class FinanzasJarIT {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    @Test void fxmlCssImagenesYLogoSeResuelvenDesdeElJarEmpaquetado() throws Exception {
        Path archivo = Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath();
        try (var jar = new JarFile(archivo.toFile())) {
            for (String recurso : new String[]{"views/modulos/finanzas.fxml", "css/finanzas.css", "images/negocio/logo.jpeg",
                    "com/gatrix/sistemaGatrix/util/WindowUtil.class"}) assertNotNull(jar.getEntry("BOOT-INF/classes/" + recurso), recurso);
        }
        String base = "jar:" + archivo.toUri() + "!/BOOT-INF/classes/";
        FinanzasFiltrosTest.fx(() -> {
            try (var context = new GenericApplicationContext()) {
                context.registerBean(FinanzasController.class, () -> new FinanzasController(mock(PagoService.class), mock(AlertManager.class), FinanzasFiltrosTest.CLOCK, FxTestSupport.executor()));
                FxTestSupport.register(context); context.refresh();
                var loader = new FXMLLoader(URI.create(base + "views/modulos/finanzas.fxml").toURL());
                loader.setControllerFactory(context::getBean);
                Parent root = loader.load(); FxTestSupport.await(loader.getController());
                Scene scene = new Scene(root, 1080, 680);
                scene.getStylesheets().add(URI.create(base + "css/general.css").toString());
                scene.getStylesheets().add(URI.create(base + "css/modules.css").toString());
                root.applyCss(); root.layout();
                assertTrue(root.getStylesheets().stream().anyMatch(s -> s.startsWith("jar:") && s.endsWith("finanzas.css")));
                assertFalse(root.lookupAll("ImageView").isEmpty());
                for (var node : root.lookupAll("ImageView")) {
                    Image img = ((ImageView)node).getImage(); assertNotNull(img); assertFalse(img.isError(), img.getUrl());
                    assertTrue(img.getUrl().startsWith("jar:"));
                }
                Image logo = new Image(base + "images/negocio/logo.jpeg", 32, 32, true, true);
                assertFalse(logo.isError()); assertEquals(32, logo.getWidth());
            }
        });
    }
}
