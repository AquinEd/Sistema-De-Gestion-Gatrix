package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.Filtro;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MisAtencionesService {
    private final AccesoService acceso;
    private final TrabajosAsignadosRepository trabajos;
    private final OrdenAtencionRepository ordenes;
    private final AtencionService atencion;
    private final Clock clock;

    public List<TrabajoAsignado> pagina(Filtro filtro, int pagina, List<TrabajosAsignadosRepository.Orden> orden) {
        return trabajos.pagina(acceso.operarioVigente(), filtro, LocalDate.now(clock), pagina, orden);
    }

    public TrabajoAsignado detalle(int id) {
        return trabajos.detalle(acceso.operarioVigente(), id).orElseThrow(MisAtencionesService::indisponible);
    }

    private static AccesoDenegadoException indisponible() {
        return new AccesoDenegadoException("La atención ya no está disponible entre tus asignaciones.");
    }

    @Transactional
    public void finalizar(TrabajoAsignado seleccion, Usuario sesionConfirmada) {
        int actor = acceso.operarioVigente(sesionConfirmada);
        var orden = ordenes.findPropiaParaFinalizar(seleccion.id(), actor).orElseThrow(MisAtencionesService::indisponible);
        if (!Objects.equals(actor, orden.getOperario().getIdEmpleado())) throw indisponible();
        var vigente = trabajos.detalle(actor, seleccion.id()).orElseThrow(MisAtencionesService::indisponible);
        if (!vigente.equals(seleccion)) throw new IllegalArgumentException("La atención cambió. Revisa sus datos actualizados.");
        atencion.finalizarBloqueada(orden);
    }
}
