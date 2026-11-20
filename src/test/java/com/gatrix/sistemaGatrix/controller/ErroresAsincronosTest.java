package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.BoletaInternaController;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.concurrent.*;
import javafx.fxml.FXMLLoader;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.fx;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ErroresAsincronosTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    /** Caracterización de las guardas existentes de 7E.2, incluida la ruta onFailed. */
    @ParameterizedTest @ValueSource(strings={"cerrar", "sustituir", "sesion"})
    void falloDeLecturaObsoletaNoPublicaNiAlerta(String accion) throws Exception {
        var sesion = new SesionManager(); sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
        try (var executor = new FxExecutor(sesion)) {
            var request = new FxRequest(executor); var entrada = new CountDownLatch(1); var liberar = new CountDownLatch(1);
            var errores = new AtomicInteger(); var nueva = new CompletableFuture<Integer>();
            try {
                fx(() -> request.read(() -> { entrada.countDown(); liberar.await(5, TimeUnit.SECONDS);
                    throw new SesionInvalidaException("sesión anterior"); }, v -> fail(), e -> errores.incrementAndGet()));
                assertTrue(entrada.await(5, TimeUnit.SECONDS));
                fx(() -> { switch(accion) {
                    case "cerrar" -> request.close();
                    case "sustituir" -> request.read(() -> 2, nueva::complete, nueva::completeExceptionally);
                    case "sesion" -> sesion.setUsuarioActual(Usuario.builder().idUsuario(2).build());
                }});
            } finally { liberar.countDown(); executor.close(); }
            if (accion.equals("sustituir")) assertEquals(2, nueva.get(5, TimeUnit.SECONDS));
            fx(() -> { assertEquals(0, errores.get()); request.close(); });
        }
    }

    @ParameterizedTest @ValueSource(booleans={false,true})
    void publicacionWordFallidaConservaEmisionConfirmadaInclusoTrasCierre(boolean cerrado) throws Exception {
        fx(() -> {
            var alerts = mock(AlertManager.class);
            var controller = new BoletaInternaController(mock(AccesoService.class), mock(ComprobanteService.class),
                    mock(ComprobanteExportacionService.class), alerts, FxTestSupport.executor());
            var loader = new FXMLLoader(getClass().getResource("/views/dialogos/boleta-interna.fxml"));
            loader.setControllerFactory(t -> controller); loader.load();
            var campo = controller.getClass().getDeclaredField("cerrado"); campo.setAccessible(true); campo.setBoolean(controller,cerrado);
            var metodo = controller.getClass().getDeclaredMethod("falloExportacion", Throwable.class); metodo.setAccessible(true);
            metodo.invoke(controller, new java.io.IOException("C:/Users/privado/documento.docx"));
            if (cerrado) verify(alerts).advertencia(any(), eq("Comprobante registrado"), contains("permanece registrado"));
            else verify(alerts).error(any(), eq("No se pudo guardar el archivo"), contains("permanece registrado"));
            campo = controller.getClass().getDeclaredField("emitidoConfirmado"); campo.setAccessible(true);
            assertTrue(campo.getBoolean(controller));
            assertTrue(((javafx.scene.control.ComboBox<?>)loader.getNamespace().get("tipoComprobante")).isDisabled() || cerrado);
        });
    }
}
