package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.EstadoPago;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ActividadRecienteService {
    public static final int LIMITE = 8;
    private final AccesoService acceso;
    private final MovimientoInventarioRepository movimientos;
    private final PagoRepository pagos;
    private final OrdenAtencionRepository ordenes;
    private final Clock clock;

    public enum Tipo {
        AJUSTE(Modulo.ALMACEN, "Ajuste de inventario"),
        ENTRADA(Modulo.ALMACEN, "Entrada de inventario"),
        SALIDA(Modulo.ALMACEN, "Salida de inventario"),
        PAGO(Modulo.FINANZAS, "Pago confirmado"),
        FINALIZACION(Modulo.ATENCION, "Servicio finalizado"),
        ENTREGA(Modulo.ATENCION, "Orden entregada");

        public final Modulo modulo;
        public final String descripcion;
        Tipo(Modulo modulo, String descripcion) { this.modulo = modulo; this.descripcion = descripcion; }
    }

    public record Actividad(Tipo tipo, Integer id, LocalDateTime fecha, String referencia) {
        public String recurso() {
            return "/views/modulos/" + tipo.modulo.name().toLowerCase(Locale.ROOT) + ".fxml";
        }
    }

    public List<Actividad> consultar() {
        var permisos = acceso.modulosPermitidos(); // Recarga cargo vigente antes de consultar detalles.
        var ahora = LocalDateTime.now(clock);
        var limite = PageRequest.of(0, LIMITE);
        var eventos = new ArrayList<Actividad>();
        if (permisos.contains(Modulo.ALMACEN)) {
            for (var d : movimientos.findActividad(ahora, limite)) {
                eventos.add(new Actividad(Tipo.valueOf(d.getTipo().name()), d.getId(), d.getFecha(),
                        "Movimiento #" + d.getId() + " · Producto #" + d.getReferencia() + " — " + d.getNombre()));
            }
        }
        if (permisos.contains(Modulo.FINANZAS)) {
            for (var d : pagos.findActividad(EstadoPago.CONFIRMADO, ahora, limite)) {
                eventos.add(new Actividad(Tipo.PAGO, d.getId(), d.getFecha(),
                        "Pago #" + d.getId() + " · Orden #" + d.getReferencia()));
            }
        }
        if (permisos.contains(Modulo.ATENCION)) {
            for (var d : ordenes.findActividadFinalizada(ahora, limite))
                eventos.add(new Actividad(Tipo.FINALIZACION, d.getId(), d.getFecha(), "Orden #" + d.getId()));
            for (var d : ordenes.findActividadEntregada(ahora, limite))
                eventos.add(new Actividad(Tipo.ENTREGA, d.getId(), d.getFecha(), "Orden #" + d.getId()));
        }
        // No entregar una instantánea obtenida con permisos que ya cambiaron durante la lectura.
        if (!permisos.equals(acceso.modulosPermitidos()))
            throw new AccesoDenegadoException("Tus permisos cambiaron. Vuelve a abrir Dashboard.");
        return eventos.stream().filter(e -> e.fecha() != null && !e.fecha().isAfter(ahora))
                .sorted(Comparator.comparing(Actividad::fecha).reversed()
                        .thenComparing(e -> e.tipo().name()).thenComparing(Actividad::id, Comparator.reverseOrder()))
                .limit(LIMITE).toList();
    }

    public void verificarNavegacion(Actividad actividad) {
        acceso.verificarAcceso(actividad.tipo().modulo);
    }
}
