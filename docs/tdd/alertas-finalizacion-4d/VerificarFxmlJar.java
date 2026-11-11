import com.gatrix.sistemaGatrix.controller.modulos.AtencionController;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.image.ImageView;
import org.springframework.context.support.GenericApplicationContext;
import java.nio.file.Path;
import java.net.URI;
import java.time.Clock;
import java.util.concurrent.*;
import static org.mockito.Mockito.mock;

/** Comprobación reproducible del recurso empaquetado; servicios simulados, sin datasource. */
public class VerificarFxmlJar {
    public static void main(String[] args) throws Exception {
        var listo = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); listo.countDown(); });
        if (!listo.await(20, TimeUnit.SECONDS)) throw new AssertionError("JavaFX no inició");
        var tarea = new FutureTask<Void>(() -> {
            try (var contexto = new GenericApplicationContext()) {
                var controller = new AtencionController(mock(AccesoService.class), mock(AtencionService.class),
                        mock(AlertManager.class), mock(ServicioService.class), Clock.systemUTC());
                contexto.registerBean(AtencionController.class, () -> controller);
                contexto.refresh();
                String base = "jar:" + Path.of(args[0]).toAbsolutePath().toUri() + "!/BOOT-INF/classes/";
                var loader = new FXMLLoader(URI.create(base + "views/modulos/atencion.fxml").toURL());
                loader.setControllerFactory(contexto::getBean);
                try {
                    Parent root = loader.load();
                    if (loader.getController() != controller) throw new AssertionError("No usó Spring");
                    for (var css : root.getStylesheets()) {
                        if (!css.startsWith("jar:")) throw new AssertionError("CSS fuera del JAR");
                        try (var entrada = URI.create(css).toURL().openStream()) {
                            if (entrada.read() < 0) throw new AssertionError("CSS vacío");
                        }
                    }
                    var icono = (ImageView)loader.getNamespace().get("iconoOrden");
                    if (icono.getImage().isError() || !icono.getImage().getUrl().startsWith("jar:"))
                        throw new AssertionError("Imagen no cargada desde JAR");
                    System.out.println("OK: Atención FXML, CSS e imagen desde JAR; Spring controllerFactory; sin PostgreSQL.");
                } finally { controller.cerrar(); }
            }
            return null;
        });
        try { Platform.runLater(tarea); tarea.get(30, TimeUnit.SECONDS); }
        finally { Platform.exit(); }
    }
}
