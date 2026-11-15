package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;

public record ClienteResumen(Integer id, String nombreRazon, TipoDocumento tipoDocumento, String nroDocumento) {}
