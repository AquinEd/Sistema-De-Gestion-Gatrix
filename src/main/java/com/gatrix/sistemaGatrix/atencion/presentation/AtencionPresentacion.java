package com.gatrix.sistemaGatrix.atencion.presentation;

import com.gatrix.sistemaGatrix.model.entity.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** Contratos de la vista, intervalos y cálculos puros; evaluar/paginar operan sobre listas ya cargadas. */
public final class AtencionPresentacion {
    private AtencionPresentacion() {}

    public static String formatearEstado(EstadoOrden estado) {
        if (estado == null) {
            return "";
        }

        return switch (estado) {
            case REGISTRADA -> "Registrada";
            case EN_PROCESO -> "En proceso";
            case FINALIZADA -> "Finalizada";
            case PAGADA -> "Pagada";
            case ENTREGADA -> "Entregada";
        };
    }

    public enum Periodo {
        HOY("Hoy"), SEMANA("Semana"), MES("Mes"), TODAS("Todas"), PERSONALIZADO("Rango personalizado");
        private final String etiqueta;
        Periodo(String etiqueta) { this.etiqueta = etiqueta; }
        @Override public String toString() { return etiqueta; }
    }

    public enum CampoOrden { INGRESO, CLIENTE, VEHICULO, ESTADO }
    public record Orden(CampoOrden campo, boolean ascendente) {
        public Orden { Objects.requireNonNull(campo, "Campo de orden obligatorio"); }
    }

    public record Intervalo(LocalDateTime inicio, LocalDateTime fin) {
        public boolean contiene(LocalDateTime fecha) {
            return fecha != null && (inicio == null || !fecha.isBefore(inicio)) && (fin == null || fecha.isBefore(fin));
        }
    }
    public record Filtro(Periodo periodo, String texto, EstadoOrden estado, Integer servicioId,
                         LocalDate fechaInicial, LocalDate fechaFinal, List<Orden> ordenes, Integer idOrden) {
        public Filtro(Periodo periodo, String texto, EstadoOrden estado, Integer servicioId,
                      LocalDate fechaInicial, LocalDate fechaFinal, List<Orden> ordenes) {
            this(periodo, texto, estado, servicioId, fechaInicial, fechaFinal, ordenes, null);
        }
        public Filtro { ordenes = List.copyOf(ordenes); }
        public Filtro(Periodo periodo, String texto, EstadoOrden estado, Integer servicioId,
                      LocalDate fechaInicial, LocalDate fechaFinal) {
            this(periodo, texto, estado, servicioId, fechaInicial, fechaFinal, List.of());
        }
        public Filtro(Periodo periodo, String texto, EstadoOrden estado, Integer servicioId) {
            this(periodo, texto, estado, servicioId, null, null);
        }
        public Intervalo intervalo(LocalDate hoy, boolean anterior) {
            if (periodo == null) throw new IllegalArgumentException("Selecciona un período.");
            if (periodo != Periodo.PERSONALIZADO) return AtencionPresentacion.intervalo(periodo, hoy, anterior);
            if (fechaInicial == null || fechaFinal == null)
                throw new IllegalArgumentException("Indica la fecha inicial y la fecha final.");
            if (fechaInicial.isAfter(fechaFinal))
                throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final.");
            if (fechaFinal.equals(LocalDate.MAX))
                throw new IllegalArgumentException("La fecha final no admite calcular el día siguiente.");
            return new Intervalo(fechaInicial.atStartOfDay(), fechaFinal.plusDays(1).atStartOfDay());
        }
        public boolean tieneComparacion() { return periodo != Periodo.TODAS && periodo != Periodo.PERSONALIZADO; }
        public List<Orden> ordenEfectivo(boolean ascendente) {
            return ordenes.isEmpty() ? List.of(new Orden(CampoOrden.INGRESO,ascendente)) : ordenes;
        }
    }
    public record Vista(Pagina pagina, Indicadores indicadores) {}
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
        if (periodo == Periodo.TODAS) return new Intervalo(null, null);
        LocalDate inicio = switch (periodo) {
            case HOY -> anterior ? hoy.minusDays(1) : hoy;
            case SEMANA -> hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(anterior ? 1 : 0);
            case MES -> hoy.withDayOfMonth(1).minusMonths(anterior ? 1 : 0);
            default -> throw new IllegalArgumentException("El rango personalizado requiere ambas fechas.");
        };
        LocalDate fin = switch (periodo) {
            case HOY -> inicio.plusDays(1);
            case SEMANA -> inicio.plusWeeks(1);
            case MES -> inicio.plusMonths(1);
            default -> throw new IllegalArgumentException("Período sin intervalo calendario.");
        };
        return new Intervalo(inicio.atStartOfDay(), fin.atStartOfDay());
    }

    public static Resultado evaluar(List<OrdenAtencion> datos, Filtro filtro, LocalDate hoy, boolean ascendente) {
        var actual = filtro.intervalo(hoy, false);
        var previo = filtro.intervalo(hoy, true);
        var base = datos.stream().filter(o -> coincide(o, filtro)).toList();
        var actuales = base.stream().filter(o -> actual.contiene(o.getFechaHoraIngreso())).toList();
        var anteriores = base.stream().filter(o -> filtro.tieneComparacion() && previo.contiene(o.getFechaHoraIngreso())).toList();
        var ordenadas = actuales.stream().sorted(comparador(filtro, ascendente)).toList();
        var a = contar(actuales);
        var b = contar(anteriores);
        var indicadores = new Indicadores(new Medida(a.atenciones(), b.atenciones()),
                new Medida(a.clientes(), b.clientes()), new Medida(a.enProceso(), b.enProceso()),
                new Medida(a.finalizadas(), b.finalizadas()));
        return new Resultado(ordenadas, indicadores);
    }

    public static Comparator<OrdenAtencion> comparador(Filtro filtro, boolean ascendente) {
        Comparator<OrdenAtencion> resultado = (a,b) -> 0;
        var ordenes = filtro.ordenEfectivo(ascendente);
        for (var orden : ordenes) {
            Comparator<OrdenAtencion> criterio = switch (orden.campo()) {
                case INGRESO -> Comparator.comparing(OrdenAtencion::getFechaHoraIngreso);
                case CLIENTE -> Comparator.comparing(o -> valor(o.getCliente() == null ? null : o.getCliente().getNombreRazon()).toLowerCase(Locale.ROOT));
                case VEHICULO -> Comparator.<OrdenAtencion,String>comparing(o -> valor(o.getVehiculo() == null ? null : o.getVehiculo().getMarca()).toLowerCase(Locale.ROOT))
                        .thenComparing(o -> valor(o.getVehiculo() == null ? null : o.getVehiculo().getPlaca()).toLowerCase(Locale.ROOT));
                case ESTADO -> Comparator.comparing(OrdenAtencion::getEstado);
            };
            resultado = resultado.thenComparing(orden.ascendente() ? criterio : criterio.reversed());
        }
        Comparator<OrdenAtencion> id = Comparator.comparing(OrdenAtencion::getIdOrden, Comparator.nullsLast(Comparator.naturalOrder()));
        return resultado.thenComparing(ordenes.getFirst().ascendente() ? id : id.reversed());
    }

    private static boolean coincide(OrdenAtencion orden, Filtro filtro) {
        if (filtro.idOrden() != null && !filtro.idOrden().equals(orden.getIdOrden())) return false;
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
