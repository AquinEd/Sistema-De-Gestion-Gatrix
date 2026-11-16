package com.gatrix.sistemaGatrix.empleados.export;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas puras: no inicia JavaFX, Spring ni PostgreSQL. */
class EmpleadosCsvCeldaTest {
    @ParameterizedTest
    @ValueSource(strings = {"=1+1", "+1+2", "-1+2", "@SUM(1;2)", "  =1+1",
            "\t=1+1", "\r=1+1", "\n=1+1", "\u0000=1+1", "\u001b=1+1",
            "\u00a0=1+1", "\u200b=1+1", "\ufeff=1+1", "\u2060=1+1",
            "\u3000＝1+1", "＝1+1", "＋1+2", "－1+2", "＠SUM(1;2)",
            "=1+1\";\"+1+2", "\ttexto", "\u0000texto"})
    void anteponeTratamientoTextoAntesDelEscape(String valor) {
        assertTrue(EmpleadosCsv.celda(valor).startsWith("\"'"), "La celda exportada debe comenzar con apóstrofo dentro de comillas");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ana\r\nPérez", "Ana\n=1+1", "Ana\rPérez", "Ana\u0085Pérez",
            "Ana\u2028Pérez", "Ana\u2029Pérez"})
    void datosNoCreanFilasFisicasAdicionales(String valor) {
        String celda = EmpleadosCsv.celda(valor);
        assertFalse(celda.contains("\r") || celda.contains("\n") || celda.contains("\u0085")
                || celda.contains("\u2028") || celda.contains("\u2029"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ana Ñúñez", "  José  ", "00123456", "EMP-0001", "a+b", "a;=1+1", "O'Connor"})
    void conservaTextoNormal(String valor) {
        assertEquals("\"" + valor + "\"", EmpleadosCsv.celda(valor));
    }

    @ParameterizedTest @NullAndEmptySource
    void nullYVacioSonCeldaVacia(String valor) {
        assertEquals("\"\"", EmpleadosCsv.celda(valor));
    }
}
