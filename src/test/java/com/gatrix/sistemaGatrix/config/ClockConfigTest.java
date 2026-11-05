package com.gatrix.sistemaGatrix.config;

import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.model.service.AtencionService;
import com.gatrix.sistemaGatrix.model.service.PagoService;
import com.gatrix.sistemaGatrix.security.SesionManager;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Clock;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

// Wiring smoke test only: no JPA, transactional proxy or PostgreSQL.
class ClockConfigTest {
    @Test
    void springResuelveClockYServiciosPorConstructor() {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(ClockConfig.class, AtencionService.class, PagoService.class);
            context.registerBean(OrdenAtencionRepository.class, () -> mock(OrdenAtencionRepository.class));
            context.registerBean(PagoRepository.class, () -> mock(PagoRepository.class));
            context.registerBean(MetodoPagoRepository.class, () -> mock(MetodoPagoRepository.class));
            context.registerBean(DetalleOrdenRepository.class, () -> mock(DetalleOrdenRepository.class));
            context.registerBean(EmpleadoRepository.class, () -> mock(EmpleadoRepository.class));
            context.registerBean(ClienteRepository.class, () -> mock(ClienteRepository.class));
            context.registerBean(VehiculoRepository.class, () -> mock(VehiculoRepository.class));
            context.registerBean(ServicioRepository.class, () -> mock(ServicioRepository.class));
            context.registerBean(SesionManager.class, () -> mock(SesionManager.class));
            context.registerBean(AccesoService.class, () -> mock(AccesoService.class));
            context.refresh();
            assertNotNull(context.getBean(AtencionService.class));
            assertNotNull(context.getBean(PagoService.class));
            assertEquals(1, context.getBeansOfType(Clock.class).size());
            assertEquals(ZoneId.systemDefault(), context.getBean(Clock.class).getZone());
        }
    }
}
