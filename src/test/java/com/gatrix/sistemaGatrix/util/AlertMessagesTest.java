package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.util.alert.AlertMessages;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AlertMessagesTest {
    @Test
    void agrupaTodosLosErroresYAdvertenciasEnUnSoloMensaje() {
        String resultado = AlertMessages.agrupar(
                List.of("Marca: Debe contener una letra.", "Fecha: Debe ser posterior al ingreso."),
                List.of("Correo: Formato sospechoso."));
        assertTrue(resultado.contains("Errores:"));
        assertTrue(resultado.contains("• Marca: Debe contener una letra."));
        assertTrue(resultado.contains("• Fecha: Debe ser posterior al ingreso."));
        assertTrue(resultado.contains("Advertencias:"));
        assertTrue(resultado.contains("• Correo: Formato sospechoso."));
    }

    @Test
    void ignoraListasVaciasYMensajesEnBlanco() {
        assertEquals("Sin mensajes.", AlertMessages.agrupar(List.of(), List.of()));
        assertEquals("Sin mensajes.", AlertMessages.agrupar(List.of(" "), List.of()));
    }

    @Test
    void muestraSoloAdvertenciasCuandoNoHayErrores() {
        assertEquals("Advertencias:\n• Correo inválido",
                AlertMessages.agrupar(List.of(), List.of("Correo inválido")));
    }
}
