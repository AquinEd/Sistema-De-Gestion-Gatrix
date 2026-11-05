package com.gatrix.sistemaGatrix.atencion.presentation;

import com.gatrix.sistemaGatrix.model.entity.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** Presentation-only calculations over an already loaded set of orders. */
public final class AtencionPresentacion {
    private AtencionPresentacion() {}

    public enum Periodo {
        HOY("Hoy"), SEMANA("Semana"), MES("Mes");
        private final String etiqueta;
        Periodo(String etiqueta) { this.etiqueta = etiqueta; }
        @Override public String toString() { return etiqueta; }
    }

    public record Intervalo(LocalDateTime inicio, LocalDateTime fin) {
        public boolean contiene(LocalDateTime fecha) {
            return fecha != null && !fecha.isBefore(inicio) && fecha.isBefore(fin);
        }
    }
    public record Filtro(Periodo periodo, String texto, EstadoOrden estado, Integer servicioId) {}
    public record Medida(long actual, long anterior) {
        public Optional<BigDecimal> variacion() {
            if (anterior == 0) return Optional.empty();
            return Optional.of(BigDecimal.valueOf(actual).subtract(BigDecimal.valueOf(anterior))
                    .multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(anterior), 1, RoundingMode.HALF_UP));
        }
    }
    public record Indicadores(Medida atenciones, Medida clientes, Medida enProceso, Medida finalizadas) {}
    public record Resultado(List<OrdenAtencion> ordenes, Indicadores indicadores) {}
    public record Pagina(List<OrdenAtencion> filas, int indice, int paginas, int desde, int hasta, int total) {}

    public static Intervalo intervalo(Periodo periodo, LocalDate hoy, boolean anterior) {
        LocalDate inicio = switch (periodo) {
            case HOY -> anterior ? hoy.minusDays(1) : hoy;
            case SEMANA -> hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(anterior ? 1 : 0);
            case MES -> hoy.withDayOfMonth(1).minusMonths(anterior ? 1 : 0);
        };
        LocalDate fin = switch (periodo) {
            case HOY -> inicio.plusDays(1);
            case SEMANA -> inicio.plusWeeks(1);
            case MES -> inicio.plusMonths(1);
        };
        return new Intervalo(inicio.atStartOfDay(), fin.atStartOfDay());
    }

    public static Resultado evaluar(List<OrdenAtencion> datos, Filtro filtro, LocalDate hoy, boolean ascendente) {
        var actual = intervalo(filtro.periodo(), hoy, false);
        var previo = intervalo(filtro.periodo(), hoy, true);
        var base = datos.stream().filter(o -> coincide(o, filtro)).toList();
        var actuales = base.stream().filter(o -> actual.contiene(o.getFechaHoraIngreso())).toList();
        var anteriores = base.stream().filter(o -> previo.contiene(o.getFechaHoraIngreso())).toList();
        Comparator<OrdenAtencion> comparador = Comparator.comparing(OrdenAtencion::getFechaHoraIngreso)
                .thenComparing(OrdenAtencion::getIdOrden, Comparator.nullsLast(Comparator.naturalOrder()));
        var ordenadas = actuales.stream().sorted(ascendente ? comparador : comparador.reversed()).toList();
        var a = contar(actuales);
        var b = contar(anteriores);
        var indicadores = new Indicadores(new Medida(a.atenciones(), b.atenciones()),
                new Medida(a.clientes(), b.clientes()), new Medida(a.enProceso(), b.enProceso()),
                new Medida(a.finalizadas(), b.finalizadas()));
        return new Resultado(ordenadas, indicadores);
    }

    private static boolean coincide(OrdenAtencion orden, Filtro filtro) {
        if (filtro.estado() != null && orden.getEstado() != filtro.estado()) return false;
        if (filtro.servicioId() != null && (orden.getDetalles() == null || orden.getDetalles().stream()
                .noneMatch(d -> d.getServicio() != null && filtro.servicioId().equals(d.getServicio().getIdServicio())))) return false;
        String texto = valor(filtro.texto()).trim().toLowerCase(Locale.ROOT);
        if (texto.isBlank()) return true;
        var cliente = orden.getCliente();
        var vehiculo = orden.getVehiculo();
        return (cliente != null && (contiene(cliente.getNombreRazon(), texto)
                || contiene(cliente.getNroDocumento(), texto) || contiene(cliente.getTelefono(), texto)))
                || (vehiculo != null && contiene(vehiculo.getPlaca(), texto));
    }

    private static boolean contiene(String valor, String texto) {
        return valor(valor).toLowerCase(Locale.ROOT).contains(texto);
    }
    private static String valor(String valor) { return valor == null ? "" : valor; }
    private record Conteo(long atenciones, long clientes, long enProceso, long finalizadas) {}

    private static Conteo contar(List<OrdenAtencion> ordenes) {
        Set<Integer> clientes = new HashSet<>();
        long enProceso = 0;
        long finalizadas = 0;
        for (OrdenAtencion orden : ordenes) {
            if (orden.getCliente() != null && orden.getCliente().getIdCliente() != null) {
                clientes.add(orden.getCliente().getIdCliente());
            }
            if (orden.getEstado() == EstadoOrden.EN_PROCESO) enProceso++;
            if (orden.getEstado() == EstadoOrden.FINALIZADA || orden.getEstado() == EstadoOrden.PAGADA
                    || orden.getEstado() == EstadoOrden.ENTREGADA) finalizadas++;
        }
        return new Conteo(ordenes.size(), clientes.size(), enProceso, finalizadas);
    }

    public static Pagina paginar(List<OrdenAtencion> datos, int indice, int tamano) {
        if (tamano <= 0) throw new IllegalArgumentException("El tamaño de página debe ser positivo.");
        int paginas = Math.max(1, (int) (((long) datos.size() + tamano - 1) / tamano));
        int pagina = Math.max(0, Math.min(indice, paginas - 1));
        int desde = pagina * tamano;
        int hasta = (int) Math.min((long) desde + tamano, datos.size());
        return new Pagina(List.copyOf(datos.subList(desde, hasta)), pagina, paginas,
                datos.isEmpty() ? 0 : desde + 1, hasta, datos.size());
    }
    public static OrdenAtencion seleccionVisible(List<OrdenAtencion> filas, Integer id) {
        return id == null ? null : filas.stream().filter(o -> id.equals(o.getIdOrden())).findFirst().orElse(null);
    }
}
