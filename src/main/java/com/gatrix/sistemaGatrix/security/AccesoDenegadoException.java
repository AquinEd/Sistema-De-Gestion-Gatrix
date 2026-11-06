package com.gatrix.sistemaGatrix.security;

/** Rechazo explícito de autorización; no representa un fallo técnico. */
public class AccesoDenegadoException extends IllegalStateException {
    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
