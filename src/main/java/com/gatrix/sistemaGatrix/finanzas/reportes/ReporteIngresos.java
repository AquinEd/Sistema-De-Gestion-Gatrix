package com.gatrix.sistemaGatrix.finanzas.reportes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/** Instantánea reutilizable por exportadores y, en 8.6, por una lectura histórica autorizada. */
public record ReporteIngresos(LocalDateTime generado, PeriodoReporte periodo, List<IngresoReporte> pagos) {
    public ReporteIngresos { Objects.requireNonNull(generado); Objects.requireNonNull(periodo); pagos = List.copyOf(pagos); }
    public record Metodo(String nombre, int cantidad, BigDecimal total) { }
    public String moneda() { return "PEN"; }
    public int cantidad() { return pagos.size(); }
    public BigDecimal total() { return pagos.stream().map(IngresoReporte::monto).reduce(BigDecimal.ZERO, BigDecimal::add); }
    public List<Metodo> metodos() {
        var grupos = new TreeMap<String,List<IngresoReporte>>();
        pagos.forEach(p -> grupos.computeIfAbsent(p.metodo(), k -> new ArrayList<>()).add(p));
        return grupos.entrySet().stream().map(e -> new Metodo(e.getKey(),e.getValue().size(),
                e.getValue().stream().map(IngresoReporte::monto).reduce(BigDecimal.ZERO,BigDecimal::add))).toList();
    }
}
