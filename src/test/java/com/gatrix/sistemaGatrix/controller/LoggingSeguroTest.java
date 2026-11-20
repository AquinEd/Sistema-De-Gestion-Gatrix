package com.gatrix.sistemaGatrix.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.event.Event;
import org.junit.jupiter.api.*;
import org.slf4j.LoggerFactory;
import java.sql.SQLException;
import java.util.Properties;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.fx;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoggingSeguroTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }
    @Test void valoresDeDistribucionNoActivanSqlNiParametros() throws Exception {
        var p = new Properties();
        try (var input = getClass().getResourceAsStream("/application.properties")) { p.load(input); }
        assertAll(() -> assertEquals("false", p.getProperty("spring.jpa.show-sql")),
                () -> assertEquals("false", p.getProperty("spring.jpa.properties.hibernate.show_sql")),
                () -> assertEquals("OFF", p.getProperty("logging.level.org.hibernate.orm.jdbc.bind")),
                () -> assertEquals("OFF", p.getProperty("logging.level.org.hibernate.SQL")),
                () -> assertEquals("INFO", p.getProperty("logging.level.com.gatrix")));
    }

    @Test void falloFxNoEntregaMensajesPrivadosNiThrowableAlLogger() throws Exception {
        fx(() -> {
            Logger logger = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            var eventos = new ListAppender<ILoggingEvent>(); eventos.start(); logger.addAppender(eventos);
            try {
                var alerts = mock(AlertManager.class);
                var ui = new AutorizacionUi(new SesionManager(), alerts);
                var scene = new Scene(new Pane());
                scene.setEventDispatcher((event, tail) -> { throw new IllegalStateException(
                        "password=privada $2a$10$hash jdbc:postgresql://privado",
                        new SQLException("DNI=12345678 SELECT clave_hash FROM usuario", "08006")); });
                ui.proteger(scene);
                scene.getEventDispatcher().dispatchEvent(new Event(Event.ANY), null);
                assertEquals(1, eventos.list.size());
                var evento = eventos.list.getFirst();
                assertNull(evento.getThrowableProxy(), "El throwable conserva mensajes y SQL privados");
                assertFalse(evento.getFormattedMessage().contains("privada"));
                assertTrue(evento.getFormattedMessage().contains("08006"), "Conservar código diagnóstico seguro");
                verify(alerts, times(1)).error(any(), anyString(), anyString());
            } finally { logger.detachAppender(eventos); eventos.stop(); }
        });
    }

    @Test void falloAlPresentarUnaLecturaConservaDiagnosticoYUnSoloCallback() throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        var eventos = new ListAppender<ILoggingEvent>(); eventos.start(); logger.addAppender(eventos);
        var fallo = new IllegalStateException("dato privado de presentación");
        var resultado = new java.util.concurrent.CompletableFuture<Throwable>();
        var llamadas = new java.util.concurrent.atomic.AtomicInteger();
        var request = new com.gatrix.sistemaGatrix.util.concurrent.FxRequest(FxTestSupport.executor());
        try {
            fx(() -> request.read(() -> 1, valor -> { throw fallo; }, e -> { llamadas.incrementAndGet(); resultado.complete(e); }));
            assertSame(fallo, resultado.get(5, java.util.concurrent.TimeUnit.SECONDS));
            fx(() -> {
                assertEquals(1, llamadas.get());
                assertTrue(eventos.list.stream().anyMatch(e -> e.getFormattedMessage().contains("IllegalStateException")
                        && !e.getFormattedMessage().contains("dato privado") && e.getThrowableProxy() == null),
                        "Un error de presentación capturado no debe perder su diagnóstico");
            });
        } finally { fx(request::close); logger.detachAppender(eventos); eventos.stop(); }
    }
}
