package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Filtro;
import com.gatrix.sistemaGatrix.model.service.TrabajoAsignado;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.*;

@Repository
@RequiredArgsConstructor
public class TrabajosAsignadosRepository {
    private final EntityManager em;

    public enum Columna {
        ID("o.idOrden"), INGRESO("o.fechaHoraIngreso"), PLACA("v.placa"), ESTADO("o.estado");
        final String campo;
        Columna(String campo) { this.campo = campo; }
    }
    public record Orden(Columna columna, boolean ascendente) {}
    public static final int TAMANO = 10;

    private static final String SELECT = """
        select o.idOrden, o.fechaHoraIngreso, o.fechaHoraEntregaEstimada, o.fechaHoraFinalizacion,
               v.placa, coalesce(listagg(s.nombre, ', ') within group (order by s.nombre), 'Sin servicios'), o.estado
        from OrdenAtencion o join o.vehiculo v left join o.detalles d left join d.servicio s
        where o.operario.idEmpleado = :actor
        """;
    private static final String GRUPO = """
         group by o.idOrden, o.fechaHoraIngreso, o.fechaHoraEntregaEstimada,
                  o.fechaHoraFinalizacion, v.placa, o.estado
        """;

    public Optional<TrabajoAsignado> detalle(int actor, int id) {
        return em.createQuery(SELECT + " and o.idOrden = :id" + GRUPO, TrabajoAsignado.class)
                .setParameter("actor", actor).setParameter("id", id).getResultList().stream().findFirst();
    }

    public List<TrabajoAsignado> pagina(int actor, Filtro filtro, LocalDate hoy, int pagina, List<Orden> ordenes) {
        var hql = new StringBuilder(SELECT);
        var params = new HashMap<String, Object>();
        params.put("actor", actor);
        var intervalo = filtro.intervalo(hoy, false);
        if (intervalo.inicio() != null) {
            hql.append(" and o.fechaHoraIngreso >= :inicio and o.fechaHoraIngreso < :fin");
            params.put("inicio", intervalo.inicio());
            params.put("fin", intervalo.fin());
        }
        if (filtro.estado() != null) {
            hql.append(" and o.estado = :estado");
            params.put("estado", filtro.estado());
        }
        if (!filtro.texto().isBlank()) {
            hql.append("""
                 and (locate(:texto, lower(v.placa)) > 0 or cast(o.idOrden as string) = :texto
                 or exists (select 1 from DetalleOrden t where t.ordenAtencion = o
                 and locate(:texto, lower(t.servicio.nombre)) > 0))
                """);
            params.put("texto", filtro.texto().strip().toLowerCase(Locale.ROOT));
        }
        var criterios = new StringJoiner(", ");
        for (Orden orden : ordenes) criterios.add(orden.columna().campo + (orden.ascendente() ? " asc" : " desc"));
        if (ordenes.isEmpty()) criterios.add("o.fechaHoraIngreso desc");
        if (ordenes.stream().noneMatch(o -> o.columna() == Columna.ID)) criterios.add("o.idOrden desc");
        hql.append(GRUPO).append(" order by ").append(criterios);
        var query = em.createQuery(hql.toString(), TrabajoAsignado.class);
        params.forEach(query::setParameter);
        return query.setFirstResult(Math.multiplyExact(pagina, TAMANO)).setMaxResults(TAMANO + 1).getResultList();
    }
}
