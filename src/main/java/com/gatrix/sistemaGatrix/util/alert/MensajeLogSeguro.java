package com.gatrix.sistemaGatrix.util.alert;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;

/** La consola tampoco confía en mensajes/causas de drivers y bibliotecas. Sin salida a archivos. */
public final class MensajeLogSeguro extends ClassicConverter {
    @Override public String convert(ILoggingEvent evento) {
        if (evento.getThrowableProxy() instanceof ThrowableProxy proxy)
            return ErroresSeguros.diagnostico(proxy.getThrowable());
        if (evento.getThrowableProxy() != null) return "Fallo de infraestructura sin detalle público";
        // Spring también puede emitir mensajes de arranque con el logger de nuestra clase principal.
        if (!evento.getLoggerName().equals(ErroresSeguros.class.getName())) return "Evento de infraestructura";
        return evento.getFormattedMessage();
    }
}
