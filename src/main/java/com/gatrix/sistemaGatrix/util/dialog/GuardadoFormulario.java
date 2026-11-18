package com.gatrix.sistemaGatrix.util.dialog;

import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Los formularios deben recibir el retorno del proxy después de terminar su transacción. */
public final class GuardadoFormulario {
    private GuardadoFormulario() { }

    public static void exigirSinTransaccion() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Cierra la operación en curso antes de guardar desde el formulario.");
        }
    }

    public static String resultadoNoConfirmado(String operacion) {
        return "No se pudo confirmar " + operacion
                + ". Verifica el registro en el módulo antes de repetir la operación.";
    }
}
