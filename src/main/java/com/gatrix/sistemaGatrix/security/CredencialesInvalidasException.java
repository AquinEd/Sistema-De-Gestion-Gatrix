package com.gatrix.sistemaGatrix.security;

/** Rechazo de autenticación que no identifica cuál de las credenciales falló. */
public final class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException() {
        super("Usuario o contraseña incorrectos. Inténtalo de nuevo.");
    }
}
