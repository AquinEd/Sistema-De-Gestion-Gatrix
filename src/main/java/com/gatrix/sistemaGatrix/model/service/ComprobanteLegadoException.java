package com.gatrix.sistemaGatrix.model.service;

/** Comprobante emitido cuya fila carece de instantánea histórica. */
public final class ComprobanteLegadoException extends IllegalArgumentException {
    public ComprobanteLegadoException() {
        super("Este comprobante carece de una instantánea verificable. Conserva el documento original.");
    }
}
