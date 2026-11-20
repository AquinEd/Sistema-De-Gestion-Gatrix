package com.gatrix.sistemaGatrix.controller;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.stage.Stage;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Optional;

/**
 * Adaptador exclusivo de Almacén. Nunca modifica AlertManager ni sus contratos
 * utilizados por Atención, Finanzas y los demás módulos.
 *
 * Primero invoca AlertManager existente cuando expone confirmar / advertencia /
 * error (Stage o Window, dos o tres argumentos); de lo contrario utiliza
 * diálogos estándares de JavaFX. Evita exigir nuevos métodos compartidos.
 */
public final class AlmacenAvisos {

    private static final String CLASE = "com.gatrix.sistemaGatrix.util.alert.AlertManager";

    private AlmacenAvisos() { }

    public static boolean confirmar(Stage ventana, String titulo, String mensaje) {
        Object r = usarAlertManager("confirmar", ventana, titulo, mensaje);
        if (r instanceof Boolean confirmado) return confirmado;
        if (r instanceof Optional<?> opcion) {
            return opcion.filter(v -> ButtonType.OK.equals(v) || ButtonType.YES.equals(v)).isPresent();
        }
        return dialogo(ventana, Alert.AlertType.CONFIRMATION, titulo, mensaje)
                .showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    public static void advertencia(Stage ventana, String titulo, String mensaje) {
        if (usarAlertManager("advertencia", ventana, titulo, mensaje) == NO_ENCONTRADO) {
            dialogo(ventana, Alert.AlertType.WARNING, titulo, mensaje).showAndWait();
        }
    }

    public static void error(Stage ventana, String titulo, String mensaje) {
        if (usarAlertManager("error", ventana, titulo, mensaje) == NO_ENCONTRADO) {
            dialogo(ventana, Alert.AlertType.ERROR, titulo, mensaje).showAndWait();
        }
    }

    private static final Object NO_ENCONTRADO = new Object();

    private static Object usarAlertManager(String nombre, Stage ventana, String titulo, String mensaje) {
        try {
            Class<?> clase = Class.forName(CLASE);
            Method opcionSinVentana = null;
            for (Method metodo : clase.getMethods()) {
                if (!nombre.equals(metodo.getName())) continue;
                Class<?>[] tipos = metodo.getParameterTypes();
                if (tipos.length == 3 && tipos[0].isAssignableFrom(Stage.class)
                        && tipos[1] == String.class && tipos[2] == String.class) {
                    return invocar(clase, metodo, ventana, titulo, mensaje);
                }
                if (tipos.length == 2 && tipos[0] == String.class && tipos[1] == String.class) {
                    opcionSinVentana = metodo;
                }
            }
            if (opcionSinVentana != null) {
                return invocar(clase, opcionSinVentana, titulo, mensaje);
            }
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            com.gatrix.sistemaGatrix.util.alert.ErroresSeguros.registrar("alerta-almacen", e);
            // Una invocación iniciada puede haber mostrado el aviso; no abrir un segundo diálogo.
            if (e instanceof java.lang.reflect.InvocationTargetException) return Boolean.FALSE;
        }
        return NO_ENCONTRADO;
    }

    private static Object invocar(Class<?> clase, Method metodo, Object... argumentos)
            throws ReflectiveOperationException {
        Object instancia = Modifier.isStatic(metodo.getModifiers())
                ? null : clase.getConstructor().newInstance();
        // Método void: invocación válida y ya mostró el aviso.
        Object resultado = metodo.invoke(instancia, argumentos);
        return metodo.getReturnType() == Void.TYPE ? Boolean.TRUE : resultado;
    }

    private static Alert dialogo(Stage ventana, Alert.AlertType tipo, String titulo, String mensaje) {
        Alert a = new Alert(tipo);
        com.gatrix.sistemaGatrix.util.WindowUtil.configureApplicationIcon(
                (Stage) a.getDialogPane().getScene().getWindow());
        a.setTitle("Gatrix · " + titulo);
        a.setHeaderText(titulo);
        a.setContentText(mensaje);
        if (ventana != null) a.initOwner(ventana);
        return a;
    }
}
