package com.gatrix.sistemaGatrix.atencion.calculation;

import java.time.LocalDateTime;
import java.time.DateTimeException;
import java.util.List;

public final class EstimacionAtencionCalculator {
    private EstimacionAtencionCalculator() {}

    public static LocalDateTime calcular(LocalDateTime ingreso, List<Integer> duraciones) {
        if (ingreso == null || duraciones == null || duraciones.isEmpty()) {
            throw new IllegalArgumentException("Indica el ingreso y al menos una duración.");
        }
        long minutos = 0;
        for (Integer duracion : duraciones) {
            if (duracion == null || duracion <= 0) {
                throw new IllegalArgumentException("Cada duración debe ser un entero positivo en minutos.");
            }
            minutos += duracion;
        }
        try {
            return ingreso.plusMinutes(minutos);
        } catch (DateTimeException | ArithmeticException e) {
            throw new IllegalArgumentException("La estimación excede el rango de fechas admitido.", e);
        }
    }
}
