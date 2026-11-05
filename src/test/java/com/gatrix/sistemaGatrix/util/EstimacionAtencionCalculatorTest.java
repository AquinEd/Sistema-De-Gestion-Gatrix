package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.atencion.calculation.EstimacionAtencionCalculator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class EstimacionAtencionCalculatorTest {
    private static final LocalDateTime INGRESO = LocalDateTime.of(2026, 10, 24, 10, 0, 37, 123);

    static Stream<Arguments> calculos() {
        return Stream.of(
                Arguments.of(INGRESO, List.of(30), INGRESO.plusMinutes(30)),
                Arguments.of(INGRESO, List.of(30, 60, 45, 40), INGRESO.plusMinutes(175)),
                Arguments.of(INGRESO, List.of(1), INGRESO.plusMinutes(1)),
                Arguments.of(LocalDateTime.of(2026, 12, 31, 23, 45), List.of(30), LocalDateTime.of(2027, 1, 1, 0, 15)),
                Arguments.of(LocalDateTime.of(2028, 2, 28, 23, 45), List.of(30), LocalDateTime.of(2028, 2, 29, 0, 15)),
                Arguments.of(INGRESO, List.of(Integer.MAX_VALUE, Integer.MAX_VALUE), INGRESO.plusMinutes(4294967294L))
        );
    }

    @ParameterizedTest
    @MethodSource("calculos")
    void sumaDuracionesSinTruncarNiDependerDelReloj(LocalDateTime ingreso, List<Integer> minutos, LocalDateTime esperada) {
        assertEquals(esperada, EstimacionAtencionCalculator.calcular(ingreso, minutos));
    }

    @Test
    void rechazaIngresoNulo() {
        assertThrows(IllegalArgumentException.class, () -> EstimacionAtencionCalculator.calcular(null, List.of(30)));
    }

    @Test
    void rechazaListaNula() {
        assertThrows(IllegalArgumentException.class, () -> EstimacionAtencionCalculator.calcular(INGRESO, null));
    }

    @Test
    void rechazaListaVacia() {
        assertThrows(IllegalArgumentException.class, () -> EstimacionAtencionCalculator.calcular(INGRESO, List.of()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rechazaDuracionInvalida(Integer minutos) {
        assertThrows(IllegalArgumentException.class,
                () -> EstimacionAtencionCalculator.calcular(INGRESO, Arrays.asList(30, minutos)));
    }

    @Test
    void convierteDesbordamientoTemporalEnErrorDeValidacion() {
        assertThrows(IllegalArgumentException.class,
                () -> EstimacionAtencionCalculator.calcular(LocalDateTime.MAX, List.of(1)));
    }
}
