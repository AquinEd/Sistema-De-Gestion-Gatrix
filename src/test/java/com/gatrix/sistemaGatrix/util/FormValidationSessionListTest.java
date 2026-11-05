package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.util.validation.FormValidationSession;

import javafx.collections.FXCollections;
import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class FormValidationSessionListTest {
    @Test
    void observaCambiosYRetiraListenerAlCerrar() {
        var items = FXCollections.<String>observableArrayList();
        var session = new FormValidationSession();
        var cambios = new AtomicInteger();
        session.observeList(items, change -> cambios.incrementAndGet());
        items.add("Lavado");
        assertEquals(1, cambios.get());
        session.close();
        session.close();
        items.add("Encerado");
        assertEquals(1, cambios.get());
    }

    @Test
    void sesionCerradaNoAdmiteListenersNuevos() {
        var session = new FormValidationSession();
        session.close();
        assertThrows(IllegalStateException.class,
                () -> session.observeList(FXCollections.observableArrayList(), change -> {}));
    }
}
