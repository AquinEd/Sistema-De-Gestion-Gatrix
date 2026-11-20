package com.gatrix.sistemaGatrix.util.navigation;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.security.SesionInvalidaException;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.scene.Scene;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.IdentityHashMap;

/** Límite de presentación: clasifica causas, nunca decide ni concede permisos. */
@Component
@RequiredArgsConstructor
@Slf4j
public class AutorizacionUi {
    private final SesionManager sesionManager;
    private final AlertManager alertManager;
    private boolean mostrandoAviso;
    private boolean invalidada;

    public static boolean esAutorizacion(Throwable error) {
        return buscar(error) != null;
    }

    private static AccesoDenegadoException buscar(Throwable error) {
        var visitadas = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
        AccesoDenegadoException permiso = null;
        for (Throwable causa = error; causa != null && visitadas.add(causa); causa = causa.getCause()) {
            if (causa instanceof SesionInvalidaException sesion) return sesion;
            if (causa instanceof AccesoDenegadoException acceso) permiso = acceso;
        }
        return permiso;
    }

    public boolean bloqueaCargas() {
        return mostrandoAviso || invalidada && !sesionManager.haySesionActiva();
    }

    public boolean manejar(Throwable error) {
        AccesoDenegadoException causa = buscar(error);
        if (causa == null) return false;
        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> manejar(error));
            return true;
        }
        if (bloqueaCargas()) return true;
        mostrandoAviso = true;
        try {
            if (causa instanceof SesionInvalidaException) {
                invalidarSesion();
            } else {
                alertManager.advertencia(Navigator.stage(), "Acceso restringido", ErroresSeguros.mensaje(causa, "Revisa los datos ingresados e inténtalo nuevamente."));
            }
        } finally {
            mostrandoAviso = false;
        }
        return true;
    }

    private void invalidarSesion() {
        invalidada = true;
        try {
            alertManager.advertencia(Navigator.stage(), "Sesión no válida",
                    "Tu cuenta ha sido desactivada o tu sesión ya no es válida. Se cerrará la sesión. Contacta al administrador");
        } finally {
            sesionManager.cerrarSesion();
            Navigator.showLogin();
        }
    }

    public void proteger(Scene scene) {
        var original = scene.getEventDispatcher();
        scene.setEventDispatcher((evento, cadena) -> {
            try {
                return original.dispatchEvent(evento, cadena);
            } catch (RuntimeException e) {
                if (!manejar(e)) {
                    ErroresSeguros.registrar("Fallo técnico en un evento JavaFX", e);
                    alertManager.error(Navigator.stage(), "No se pudo completar la acción",
                            "Ocurrió un problema al realizar la acción. Inténtalo de nuevo.");
                }
                return null;
            }
        });
    }

    /** Respaldo para callbacks fuera de la cadena de eventos; conserva el tratamiento técnico anterior. */
    public void instalarEnHiloFx() {
        Thread hilo = Thread.currentThread();
        hilo.setUncaughtExceptionHandler((origen, error) -> {
            if (!manejar(error)) {
                ErroresSeguros.registrar("evento-fx-no-gestionado", error);
                alertManager.error(Navigator.stage(), "No se pudo completar la acción",
                        "No se pudo confirmar la acción. Revisa el registro antes de volver a intentarlo.");
            }
        });
    }
}
