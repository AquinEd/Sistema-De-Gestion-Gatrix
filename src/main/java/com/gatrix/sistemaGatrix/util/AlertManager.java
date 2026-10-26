package com.gatrix.sistemaGatrix.util;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Window;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Dialogos de Gatrix compartidos por Almacen y Atencion.
 * Acepta Window (tambien admite Stage, que es una subclase).
 * No modifica los datos de inventario ni otros servicios.
 */
@Component
public class AlertManager {

    // Constructor publico para que Spring pueda inyectar esta utilidad.
    public AlertManager() {}

    public static boolean confirmar(String titulo, String mensaje) {
        return confirmar((Window) null, titulo, mensaje);
    }

    public static boolean confirmar(Window owner, String titulo, String mensaje) {
        return mostrar(owner, Alert.AlertType.CONFIRMATION, titulo, mensaje)
                .showAndWait()
                .filter(ButtonType.OK::equals)
                .isPresent();
    }

    public static void advertencia(String titulo, String mensaje) {
        advertencia((Window) null, titulo, mensaje);
    }

    public static void advertencia(Window owner, String titulo, String mensaje) {
        mostrar(owner, Alert.AlertType.WARNING, titulo, mensaje).showAndWait();
    }

    public static void error(String titulo, String mensaje) {
        error((Window) null, titulo, mensaje);
    }

    public static void error(Window owner, String titulo, String mensaje) {
        mostrar(owner, Alert.AlertType.ERROR, titulo, mensaje).showAndWait();
    }

    public static void exito(String titulo, String mensaje) {
        exito((Window) null, titulo, mensaje);
    }

    public static void exito(Window owner, String titulo, String mensaje) {
        mostrar(owner, Alert.AlertType.INFORMATION, titulo, mensaje).showAndWait();
    }

    // Compatibilidad con AtencionController: informacion(Window, String, String)
    public static void informacion(String titulo, String mensaje) {
        informacion((Window) null, titulo, mensaje);
    }

    public static void informacion(Window owner, String titulo, String mensaje) {
        mostrar(owner, Alert.AlertType.INFORMATION, titulo, mensaje).showAndWait();
    }

    // Compatibilidad con AtencionFormController.
    public static void erroresValidacion(Window owner, FormValidator.ValidationResult resultado) {
        if (resultado == null) {
            return;
        }
        resultado.showErrors();
        if (!resultado.getErrors().isEmpty()) {
            error(owner, "Corrige los datos", resumen(resultado.getErrors()));
        }
    }

    // Retorna true solo cuando no hay advertencias o el usuario confirma.
    public static boolean confirmarAdvertencias(Window owner, FormValidator.ValidationResult resultado) {
        if (resultado == null || !resultado.hasWarnings()) {
            return true;
        }
        return confirmar(owner, "Confirmar advertencias",
                resumen(resultado.getWarnings()) + "\n\n¿Deseas continuar?");
    }

    private static String resumen(List<FormValidator.FieldError> campos) {
        if (campos == null || campos.isEmpty()) {
            return "Revisa la información del formulario.";
        }
        String texto = campos.stream()
                .limit(8)
                .map(c -> "• " + c.fieldName() + ": " + c.message())
                .collect(Collectors.joining("\n"));
        if (campos.size() > 8) {
            texto += "\n• Y " + (campos.size() - 8) + " observaciones más.";
        }
        return texto;
    }

    private static Alert mostrar(Window owner, Alert.AlertType tipo, String titulo, String mensaje) {
        Alert dialogo = new Alert(tipo);
        dialogo.setTitle("Gatrix · " + (titulo == null ? "Aviso" : titulo));
        dialogo.setHeaderText(titulo);
        dialogo.setContentText(mensaje);
        if (owner != null) {
            dialogo.initOwner(owner);
        }
        return dialogo;
    }
}
