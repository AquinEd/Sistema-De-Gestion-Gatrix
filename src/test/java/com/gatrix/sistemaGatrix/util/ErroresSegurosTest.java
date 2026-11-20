package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;
import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros.Tipo;
import com.gatrix.sistemaGatrix.util.alert.MensajeLogSeguro;
import com.gatrix.sistemaGatrix.security.*;
import ch.qos.logback.classic.*;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.*;
import org.springframework.transaction.*;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;

class ErroresSegurosTest {
    @Test void unEstadoTecnicoSinCausaNoSeConfundeConValidacionDeNegocio() {
        var error = new IllegalStateException("Session/EntityManager is closed");
        assertEquals("No se pudo consultar.", ErroresSeguros.mensaje(error, "No se pudo consultar."));
        assertFalse(ErroresSeguros.rechazoConfirmado(error));
        assertEquals(Tipo.TECNICO, ErroresSeguros.tipo(new IllegalStateException()));
        assertEquals(Tipo.CONFLICTO, ErroresSeguros.tipo(new jakarta.persistence.PessimisticLockException()));
        assertEquals(Tipo.CONFLICTO, ErroresSeguros.tipo(new jakarta.persistence.OptimisticLockException()));
    }
    @ParameterizedTest @CsvSource({"23505,DUPLICADO", "23503,RELACION", "23514,DATOS", "23502,DATOS",
            "08001,CONEXION", "08006,CONEXION", "08007,CONEXION", "40003,CONEXION",
            "40001,CONFLICTO", "40P01,CONFLICTO", "55P03,CONFLICTO", "57014,ESPERA", "42601,TECNICO"})
    void clasificaCausasYExcepcionesJdbcEnlazadasSinLeerMensajes(String estado, Tipo tipo) {
        var sql = new SQLException("password=privada jdbc:postgresql://privado SELECT * FROM usuario", estado);
        var cabecera = new SQLException("Mensaje en cualquier idioma"); cabecera.setNextException(sql);
        var error = new RuntimeException("Fallo externo", new RuntimeException(cabecera));
        assertEquals(tipo, ErroresSeguros.tipo(error));
        String mensaje = ErroresSeguros.mensaje(error, "No se pudo consultar. Actualiza la lista.");
        assertFalse(mensaje.contains("SELECT")); assertFalse(mensaje.contains("privada"));
        assertFalse(mensaje.contains(estado)); assertFalse(mensaje.contains("FROM usuario"));
        assertTrue(ErroresSeguros.diagnostico(error).contains("estado=" + estado));
        assertFalse(ErroresSeguros.diagnostico(error).contains("privada"));
    }

    @Test void autorizacionTienePrioridadSobreConexion() {
        var error = new RuntimeException(new SesionInvalidaException("detalle privado"));
        error.addSuppressed(new SQLException("privado", "08006"));
        assertEquals(Tipo.SESION, ErroresSeguros.tipo(error));
        assertEquals("Tu sesión ya no está disponible. Inicia sesión nuevamente.", ErroresSeguros.mensaje(error, "alternativa"));
        assertEquals(Tipo.PERMISO, ErroresSeguros.tipo(new AccesoDenegadoException("detalle")));
    }

    @Test void preservaValidacionEspecificaSinAceptarMensajesTecnicos() {
        assertEquals("Completa el nombre del producto.", ErroresSeguros.mensaje(new IllegalArgumentException("Completa el nombre del producto."), "Revisa los datos."));
        for (String mensaje : new String[]{"jdbc:postgresql://privado", "org.hibernate.QueryException", "C:/Users/privado/fallo", "SELECT clave_hash FROM usuario", "$2a$10$hash", "Fallo\n at java.sql.Driver"})
            assertEquals("Revisa los datos.", ErroresSeguros.mensaje(new IllegalArgumentException(mensaje), "Revisa los datos."));
        assertEquals("Revisa los datos.", ErroresSeguros.mensaje(new NumberFormatException("12345678"), "Revisa los datos."));
    }

    @Test void diferenciaRechazoDeResultadoInciertoSinReintentar() {
        assertTrue(ErroresSeguros.rechazoConfirmado(new DataIntegrityViolationException("privado", new SQLException("privado", "23505"))));
        assertTrue(ErroresSeguros.rechazoConfirmado(new UnexpectedRollbackException("privado")));
        assertTrue(ErroresSeguros.rechazoConfirmado(new CannotCreateTransactionException("privado")));
        assertFalse(ErroresSeguros.rechazoConfirmado(new TransactionSystemException("privado", new SQLException("privado", "08006"))));
        assertFalse(ErroresSeguros.rechazoConfirmado(new QueryTimeoutException("No demuestra rollback")));
        assertTrue(ErroresSeguros.escritura(new SQLException("privado", "08006"), "el pago").contains("Verifica"));
    }

    @Test void cadenasCiclicasYEstadosMaliciososNoCuelganNiFiltran() {
        var a = new RuntimeException("privado"); var b = new RuntimeException("privado", a); a.initCause(b);
        assertEquals(Tipo.TECNICO, ErroresSeguros.tipo(a));
        assertFalse(ErroresSeguros.diagnostico(new SQLException("secreto", "08006\npassword=privada")).contains("privada"));
    }

    @Test void consolaRealNoEmiteSqlValoresNiThrowableDeBibliotecas() throws Exception {
        var context = new LoggerContext();
        try {
            var layout = new PatternLayout(); layout.setContext(context);
            layout.getInstanceConverterMap().put("seguro", MensajeLogSeguro::new);
            layout.setPattern("%seguro %nopex%n"); layout.start();
            var logger = context.getLogger("org.hibernate.orm.jdbc.error");
            var evento = new LoggingEvent("test", logger, Level.ERROR,
                    "SELECT clave_hash FROM usuario WHERE password=privada", new SQLException("$2a$10$hash jdbc:postgresql://privado", "23505"), null);
            String salida = layout.doLayout(evento);
            assertTrue(salida.contains("23505")); assertTrue(salida.contains("SQLException"));
            for (String prohibido : new String[]{"privada", "SELECT", "clave_hash", "$2a$", "jdbc:", "\tat "}) assertFalse(salida.contains(prohibido));
            evento = new LoggingEvent("test", logger, Level.INFO, "jdbc:postgresql://privado", null, null);
            assertFalse(layout.doLayout(evento).contains("jdbc:"));
            // Spring puede usar el logger de la clase principal para mensajes con usuario/ruta de arranque.
            logger = context.getLogger("com.gatrix.sistemaGatrix.SistemaGatrixApplication");
            evento = new LoggingEvent("test", logger, Level.INFO, "started by persona in C:/Users/persona", null, null);
            assertFalse(layout.doLayout(evento).contains("persona"));
        } finally { context.stop(); }
    }

    @Test void configuracionRealUsaLaConsolaSanitizadaSinArchivoPermanente() throws Exception {
        var context = new LoggerContext();
        context.setMDCAdapter(new ch.qos.logback.classic.util.LogbackMDCAdapter());
        try {
            var configurador = new ch.qos.logback.classic.joran.JoranConfigurator(); configurador.setContext(context);
            configurador.doConfigure(getClass().getResource("/logback-spring.xml"));
            var appender = (ch.qos.logback.core.ConsoleAppender<ch.qos.logback.classic.spi.ILoggingEvent>)
                    context.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).getAppender("CONSOLE");
            assertNotNull(appender); assertTrue(appender.isStarted());
            var bytes = new java.io.ByteArrayOutputStream(); appender.setOutputStream(bytes);
            context.getLogger("org.hibernate.SQL").error("SELECT clave_hash FROM usuario WHERE password=privada",
                    new SQLException("jdbc:postgresql://privado $2a$10$hash", "23505"));
            String salida = bytes.toString(java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(salida.contains("23505")); assertFalse(salida.contains("privada")); assertFalse(salida.contains("jdbc:"));
            assertFalse(salida.contains("SELECT")); assertFalse(salida.contains("$2a$")); assertFalse(salida.contains("\tat "));
            assertFalse(context.getStatusManager().getCopyOfStatusList().stream().anyMatch(st -> st.getLevel() == ch.qos.logback.core.status.Status.ERROR));
        } finally { context.stop(); }
    }
}
