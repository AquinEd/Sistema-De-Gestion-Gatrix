package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.JavaFxApplication;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;
import java.sql.SQLException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class InicioSeguroTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }
    @Test void falloDeInicioSePresentaEnFxSinPropagarCausaPrivadaNiArrancarDatasource() throws Exception {
        FinanzasFiltrosTest.fx(() -> {
            var app = new JavaFxApplication();
            var campo = JavaFxApplication.class.getDeclaredField("falloInicio"); campo.setAccessible(true);
            campo.set(app, new IllegalStateException("jdbc:postgresql://privado password=privada", new SQLException("detalle privado", "08006")));
            try (var alertas = mockConstruction(AlertManager.class)) {
                var informar = JavaFxApplication.class.getDeclaredMethod("informarFalloInicio", Stage.class); informar.setAccessible(true);
                assertTrue((boolean) informar.invoke(app, new Stage()));
                assertEquals(1, alertas.constructed().size());
                verify(alertas.constructed().getFirst()).error(any(), eq("No se pudo iniciar Gatrix"),
                        argThat(m -> m.contains("base de datos") && !m.contains("jdbc:") && !m.contains("privada")));
                assertNull(campo.get(app));
                app.stop();
            }
        });
    }
}
