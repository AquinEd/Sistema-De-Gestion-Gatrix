package com.gatrix.sistemaGatrix.security;

/** Identidad y contraseña verificadas, pero la cuenta o su empleado no permite ingresar. */
public final class CuentaDeshabilitadaException extends IllegalStateException {
    public CuentaDeshabilitadaException() {
        super("Tu cuenta se encuentra deshabilitada. Comunícate con el administrador del sistema.");
    }
}
