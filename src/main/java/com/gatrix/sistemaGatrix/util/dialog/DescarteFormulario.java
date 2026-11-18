package com.gatrix.sistemaGatrix.util.dialog;

import javafx.event.EventHandler;
import javafx.scene.control.TextInputControl;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

import java.util.List;
import java.util.function.Supplier;

/** Una instantánea por ventana, tomada tras configurar y mostrar los controles. */
public final class DescarteFormulario implements EventHandler<WindowEvent> {
    private final Stage stage;
    private final Supplier<List<?>> estado;
    @FunctionalInterface
    public interface Confirmacion {
        boolean preguntar(Stage ventana, String titulo, String mensaje);
    }

    private final Confirmacion confirmar;
    private List<?> inicial;
    private boolean preguntando;
    private boolean guardado;

    private DescarteFormulario(Stage stage, Supplier<List<?>> estado, Confirmacion confirmar) {
        this.stage = stage;
        this.estado = estado;
        this.confirmar = confirmar;
    }

    public static void instalar(Stage stage, Supplier<List<?>> estado, Confirmacion confirmar) {
        if (stage.getProperties().containsKey(DescarteFormulario.class)) return;
        var registro = new DescarteFormulario(stage, estado, confirmar);
        stage.getProperties().put(DescarteFormulario.class, registro);
        stage.addEventHandler(WindowEvent.WINDOW_SHOWN, registro);
        stage.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, registro);
        stage.addEventHandler(WindowEvent.WINDOW_HIDDEN, registro);
    }

    @Override public void handle(WindowEvent evento) {
        if (evento.getEventType() == WindowEvent.WINDOW_SHOWN) {
            inicial = estado.get();
        } else if (evento.getEventType() == WindowEvent.WINDOW_HIDDEN) {
            stage.removeEventHandler(WindowEvent.WINDOW_SHOWN, this);
            stage.removeEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, this);
            stage.removeEventHandler(WindowEvent.WINDOW_HIDDEN, this);
            stage.getProperties().remove(DescarteFormulario.class);
        } else if (preguntando) {
            evento.consume();
        } else if (!guardado && inicial != null && !inicial.equals(estado.get())) {
            preguntando = true;
            try {
                if (!confirmar.preguntar(stage, "Descartar cambios", "¿Deseas descartar los cambios sin guardar?")) {
                    evento.consume();
                }
            } finally {
                preguntando = false;
            }
        }
    }

    public static void solicitar(Stage stage) {
        stage.fireEvent(new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST));
    }

    /** Solo después del retorno satisfactorio del servicio transaccional. */
    public static void marcarGuardado(Stage stage) {
        if (stage != null && stage.getProperties().get(DescarteFormulario.class) instanceof DescarteFormulario registro) {
            registro.guardado = true;
        }
    }

    /** JavaFX muestra el mismo campo vacío después de setText(null) y de clear(). */
    public static String texto(TextInputControl campo) {
        return java.util.Objects.toString(campo.getText(), "");
    }
}
