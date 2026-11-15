package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.TipoDocumento;

public record ClienteDetalle(Integer id, String nombreRazon, TipoDocumento tipoDocumento,
                             String nroDocumento, String telefono, String correo) {}
