package com.gatrix.sistemaGatrix.finanzas.reportes;

import java.time.*;
import java.time.temporal.TemporalAdjusters;

/** Fechas locales del negocio; los TIMESTAMP existentes no se convierten a instantes. */
public record PeriodoReporte(LocalDate desde, LocalDate hasta) {
    public static final ZoneId ZONA = ZoneId.of("America/Lima");
    public PeriodoReporte {
        if (desde == null || hasta == null || desde.isAfter(hasta) || hasta.equals(LocalDate.MAX))
            throw new IllegalArgumentException("Completa un rango válido de fechas.");
    }
    public static PeriodoReporte diario(LocalDate fecha) { return rango(fecha, fecha); }
    public static PeriodoReporte semanal(LocalDate fecha) {
        if (fecha == null) throw new IllegalArgumentException("Selecciona una fecha.");
        var lunes = fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return rango(lunes, lunes.plusDays(6));
    }
    public static PeriodoReporte mensual(LocalDate fecha) {
        if (fecha == null) throw new IllegalArgumentException("Selecciona una fecha.");
        return rango(fecha.withDayOfMonth(1),fecha.with(TemporalAdjusters.lastDayOfMonth()));
    }
    public static PeriodoReporte rango(LocalDate desde, LocalDate hasta) { return new PeriodoReporte(desde,hasta); }
    public LocalDateTime inicio() { return desde.atStartOfDay(); }
    public LocalDateTime finExclusivo() { return hasta.plusDays(1).atStartOfDay(); }
    public String etiqueta() {
        var f = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
        return f.format(desde) + " al " + f.format(hasta);
    }
}
