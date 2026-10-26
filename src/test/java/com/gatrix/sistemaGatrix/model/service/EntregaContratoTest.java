package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Lock;
import static org.junit.jupiter.api.Assertions.*;

/** Contrato declarativo; no demuestra bloqueo ni rollback real en PostgreSQL. */
class EntregaContratoTest {
    @Test
    void lecturaDeEntregaDeclaraBloqueoDentroDeOperacionTransaccional() throws Exception {
        assertNotNull(AtencionService.class.getMethod("entregarOrden", OrdenAtencion.class)
                .getAnnotation(Transactional.class));
        Lock lock = OrdenAtencionRepository.class.getMethod("findByIdParaEntrega", Integer.class)
                .getAnnotation(Lock.class);
        assertNotNull(lock, "La lectura de entrega debe bloquear la orden");
        assertEquals(LockModeType.PESSIMISTIC_WRITE, lock.value());
    }
}
