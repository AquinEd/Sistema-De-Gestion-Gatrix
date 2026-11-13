package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.*;

public class OrdenAtencionConsultaImpl implements OrdenAtencionConsulta {
    @PersistenceContext private EntityManager entityManager;

    // Un único predicado para página, total e indicadores. EXISTS evita multiplicar órdenes por detalles.
    public record Consulta(String desde, Map<String, Object> parametros) {}
    public static Consulta consulta(Filtro filtro, Intervalo intervalo) {
        StringBuilder hql = new StringBuilder(" from OrdenAtencion o left join o.cliente c left join o.vehiculo v where 1=1");
        Map<String, Object> params = new LinkedHashMap<>();
        if (filtro.idOrden() != null) {
            hql.append(" and o.idOrden = :idOrden");
            params.put("idOrden", filtro.idOrden());
        }
        if (intervalo.inicio() != null) { hql.append(" and o.fechaHoraIngreso >= :inicio"); params.put("inicio", intervalo.inicio()); }
        if (intervalo.fin() != null) { hql.append(" and o.fechaHoraIngreso < :fin"); params.put("fin", intervalo.fin()); }
        if (filtro.estado() != null) { hql.append(" and o.estado = :estado"); params.put("estado", filtro.estado()); }
        if (filtro.servicioId() != null) {
            hql.append(" and exists (select d from DetalleOrden d where d.ordenAtencion = o and d.servicio.idServicio = :servicio)");
            params.put("servicio", filtro.servicioId());
        }
        String texto = filtro.texto() == null ? "" : filtro.texto().trim().toLowerCase(Locale.ROOT);
        if (!texto.isBlank()) {
            hql.append(" and (lower(c.nombreRazon) like :texto escape '!' or lower(c.nroDocumento) like :texto escape '!'"
                    + " or lower(c.telefono) like :texto escape '!' or lower(v.placa) like :texto escape '!')");
            params.put("texto", "%" + texto.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
        }
        return new Consulta(hql.toString(), Collections.unmodifiableMap(params));
    }
    public static final String AGREGADOS = "select count(o), count(distinct c.idCliente), "
            + "sum(case when o.estado = com.gatrix.sistemaGatrix.model.entity.EstadoOrden.EN_PROCESO then 1 else 0 end), "
            + "sum(case when o.estado in (com.gatrix.sistemaGatrix.model.entity.EstadoOrden.FINALIZADA, "
            + "com.gatrix.sistemaGatrix.model.entity.EstadoOrden.PAGADA, com.gatrix.sistemaGatrix.model.entity.EstadoOrden.ENTREGADA) then 1 else 0 end)";

    private <T> TypedQuery<T> crear(String select, Class<T> tipo, Consulta consulta, String orden) {
        var query = entityManager.createQuery(select + consulta.desde() + orden, tipo);
        consulta.parametros().forEach(query::setParameter);
        return query;
    }
    @Override public Conteos contarFiltro(Filtro filtro, Intervalo intervalo) {
        Object[] valores = crear(AGREGADOS, Object[].class, consulta(filtro, intervalo), "").getSingleResult();
        return new Conteos(numero(valores[0]), numero(valores[1]), numero(valores[2]), numero(valores[3]));
    }
    private long numero(Object valor) { return valor == null ? 0 : ((Number)valor).longValue(); }

    /** Lista permitida cerrada: nunca incorpora nombres de propiedades recibidos de la UI. */
    public static String orden(Filtro filtro, boolean ascendente) {
        List<String> partes = new ArrayList<>();
        var ordenes = filtro.ordenEfectivo(ascendente);
        for (var orden : ordenes) {
            List<String> expresiones = switch (orden.campo()) {
                case INGRESO -> List.of("o.fechaHoraIngreso");
                case CLIENTE -> List.of("lower(coalesce(c.nombreRazon, ''))");
                case VEHICULO -> List.of("lower(coalesce(v.marca, ''))", "lower(coalesce(v.placa, ''))");
                case ESTADO -> List.of("case o.estado "
                        + "when com.gatrix.sistemaGatrix.model.entity.EstadoOrden.REGISTRADA then 0 "
                        + "when com.gatrix.sistemaGatrix.model.entity.EstadoOrden.EN_PROCESO then 1 "
                        + "when com.gatrix.sistemaGatrix.model.entity.EstadoOrden.FINALIZADA then 2 "
                        + "when com.gatrix.sistemaGatrix.model.entity.EstadoOrden.PAGADA then 3 else 4 end");
            };
            for (String expresion : expresiones) partes.add(expresion + (orden.ascendente() ? " asc" : " desc"));
        }
        partes.add("o.idOrden" + (ordenes.getFirst().ascendente() ? " asc" : " desc"));
        return " order by " + String.join(", ",partes);
    }

    @Override public List<Integer> idsPagina(Filtro filtro, Intervalo intervalo, boolean ascendente, int indice, int tamano) {
        return crear("select o.idOrden", Integer.class, consulta(filtro, intervalo),
                orden(filtro, ascendente))
                .setFirstResult(Math.multiplyExact(indice, tamano)).setMaxResults(tamano).getResultList();
    }
}
