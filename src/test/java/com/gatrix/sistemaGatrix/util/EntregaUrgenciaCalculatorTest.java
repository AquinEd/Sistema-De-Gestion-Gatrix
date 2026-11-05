package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.atencion.calculation.EntregaUrgencia;
import com.gatrix.sistemaGatrix.atencion.calculation.EntregaUrgenciaCalculator;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;

import java.time.LocalDateTime;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EntregaUrgenciaCalculatorTest {
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 10, 24, 10, 0);

    static Stream<Arguments> casos() {
        return Stream.of(
                Arguments.of("entregada vencida", EstadoOrden.ENTREGADA, AHORA.minusSeconds(1), EntregaUrgencia.ENTREGADA),
                Arguments.of("entregada sin estimación", EstadoOrden.ENTREGADA, null, EntregaUrgencia.ENTREGADA),
                Arguments.of("abierta sin estimación", EstadoOrden.EN_PROCESO, null, EntregaUrgencia.SIN_ESTIMACION),
                Arguments.of("vencida un segundo", EstadoOrden.EN_PROCESO, AHORA.minusSeconds(1), EntregaUrgencia.RETRASADA),
                Arguments.of("igual a ahora", EstadoOrden.EN_PROCESO, AHORA, EntregaUrgencia.POR_VENCER),
                Arguments.of("quince minutos", EstadoOrden.REGISTRADA, AHORA.plusMinutes(15), EntregaUrgencia.POR_VENCER),
                Arguments.of("treinta minutos", EstadoOrden.EN_PROCESO, AHORA.plusMinutes(30), EntregaUrgencia.POR_VENCER),
                Arguments.of("treinta minutos y un segundo", EstadoOrden.EN_PROCESO, AHORA.plusMinutes(30).plusSeconds(1), EntregaUrgencia.A_TIEMPO),
                Arguments.of("cuarenta y cinco minutos", EstadoOrden.EN_PROCESO, AHORA.plusMinutes(45), EntregaUrgencia.A_TIEMPO),
                Arguments.of("finalizada vencida", EstadoOrden.FINALIZADA, AHORA.minusSeconds(1), EntregaUrgencia.RETRASADA),
                Arguments.of("pagada vencida", EstadoOrden.PAGADA, AHORA.minusSeconds(1), EntregaUrgencia.RETRASADA)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("casos")
    void calculaUrgencia(String caso, EstadoOrden estado, LocalDateTime estimada, EntregaUrgencia esperada) {
        assertEquals(esperada, EntregaUrgenciaCalculator.calcular(estado, estimada, AHORA));
    }
}
