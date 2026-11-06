package com.gatrix.sistemaGatrix.security;

/** La identidad local ya no permite continuar la sesión; no es una falta de permisos del cargo. */
public final class SesionInvalidaException extends AccesoDenegadoException {
    public SesionInvalidaException(String mensaje) {
        super(mensaje);
    }
}
