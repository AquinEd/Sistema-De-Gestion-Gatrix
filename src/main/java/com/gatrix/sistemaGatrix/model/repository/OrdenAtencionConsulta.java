package com.gatrix.sistemaGatrix.model.repository;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import java.util.List;

/** Consultas acotadas de la vista Atención. No pagina un fetch de colecciones. */
public interface OrdenAtencionConsulta {
    record Conteos(long atenciones, long clientes, long enProceso, long finalizadas) {
        public static final Conteos CERO = new Conteos(0, 0, 0, 0);
    }
    Conteos contarFiltro(Filtro filtro, Intervalo intervalo);
    List<Integer> idsPagina(Filtro filtro, Intervalo intervalo, boolean ascendente, int indice, int tamano);
}
