package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.EstadoOrden;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository;
import com.gatrix.sistemaGatrix.model.repository.ProductoRepository;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.security.AccesoService.Modulo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class NotificacionesService {
    private final AccesoService accesoService;
    private final ProductoRepository productos;
    private final OrdenAtencionRepository ordenes;
    private final Clock clock;

    public record Resumen(List<ProductoRepository.AvisoStock> inventario,
                          List<OrdenAtencionRepository.AvisoProgramado> atencion,
                          Set<Modulo> modulos, LocalDate hoy) {
        public Resumen {
            inventario = List.copyOf(inventario);
            atencion = List.copyOf(atencion);
            modulos = Set.copyOf(modulos);
        }
    }

    public boolean hayPendientes() {
        var permitidos = accesoService.modulosPermitidos();
        if (permitidos.contains(Modulo.ALMACEN) && productos.contarBajoStock() > 0) return true;
        var hoy = LocalDate.now(clock);
        return permitidos.contains(Modulo.ATENCION) && ordenes.contarEstadoEnPeriodo(
                EstadoOrden.REGISTRADA, hoy.atStartOfDay(), hoy.plusDays(8).atStartOfDay()) > 0;
    }

    public Resumen consultar() {
        Set<Modulo> permitidos = accesoService.modulosPermitidos();
        LocalDate hoy = LocalDate.now(clock);
        // No se consultan datos de los módulos excluidos ni se devuelven entidades JPA.
        var inventario = permitidos.contains(Modulo.ALMACEN)
                ? productos.findAvisosBajoStock() : List.<ProductoRepository.AvisoStock>of();
        var atencion = permitidos.contains(Modulo.ATENCION)
                ? ordenes.findAvisosProgramados(EstadoOrden.REGISTRADA,
                        hoy.atStartOfDay(), hoy.plusDays(8).atStartOfDay())
                : List.<OrdenAtencionRepository.AvisoProgramado>of();
        return new Resumen(inventario, atencion, permitidos, hoy);
    }
}
