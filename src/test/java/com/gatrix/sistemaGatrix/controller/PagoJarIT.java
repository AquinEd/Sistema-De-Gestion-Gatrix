package com.gatrix.sistemaGatrix.controller;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.*;
import org.junit.jupiter.api.*;

import java.net.URI;
import java.nio.file.Path;
import java.util.jar.JarFile;

import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Recursos reales de BOOT-INF/classes; fábrica Spring y servicios sintéticos. Ejecutar después de package. */
class PagoJarIT {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void pagoYCssSeCarganDesdeJarConFabricaSpring() throws Exception {
        Path archivo = Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath();
        String base = "jar:" + archivo.toUri() + "!/BOOT-INF/classes/";
        try (var jar = new JarFile(archivo.toFile())) {
            for (String recurso : new String[]{"views/formularios/pago-form.fxml", "css/general.css", "css/modules.css",
                    "css/forms.css", "css/alerts.css", "images/negocio/logo.jpeg",
                    "com/gatrix/sistemaGatrix/controller/formularios/PagoFormController.class"}) {
                assertNotNull(jar.getJarEntry("BOOT-INF/classes/" + recurso), recurso);
            }
        }
        fx(() -> { try (var f = new PagoCicloVidaTest.Fixture()) {
            var loader = new FXMLLoader(URI.create(base + "views/formularios/pago-form.fxml").toURL());
            loader.setControllerFactory(f.context::getBean);
            Parent root = loader.load();
            var controller = (com.gatrix.sistemaGatrix.controller.formularios.PagoFormController) loader.getController();
            Stage stage = new Stage(StageStyle.TRANSPARENT);
            try {
                stage.initOwner(f.owner);
                stage.initModality(Modality.WINDOW_MODAL);
                Scene scene = new Scene(root, 960, 620);
                for (String css : new String[]{"general", "modules", "forms"}) {
                    scene.getStylesheets().add(base + "css/" + css + ".css");
                }
                stage.setScene(scene);
                controller.setDialogStage(stage);
                controller.configure(f.callbacks::incrementAndGet);
                stage.show();
                root.applyCss(); root.layout();
                assertTrue(scene.getStylesheets().stream().allMatch(s -> s.startsWith("jar:")));
                Image icono = new Image(base + "images/negocio/logo.jpeg");
                assertFalse(icono.isError());
                var vista = new PagoCicloVidaTest.Vista(controller, stage);
                vista.orden().setValue(f.b);
                assertEquals("Cliente B", vista.texto("cliente").getText());
                vista.metodo().setValue(f.efectivo);
                vista.boton("Registrar pago").fire();
                verify(f.service).registrarPago(f.b, f.efectivo, "");
                assertFalse(stage.isShowing());
                assertNull(PagoCicloVidaTest.Fixture.stageDe(controller));
            } finally { stage.close(); }
        }});
    }
}
