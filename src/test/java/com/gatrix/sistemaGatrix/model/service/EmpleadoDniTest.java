package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Caracterización del servicio existente: la máscara nunca sustituye estas reglas. */
class EmpleadoDniTest {
    final EmpleadoRepository empleados = mock(EmpleadoRepository.class);
    final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    final EmpleadoGestionService service = new EmpleadoGestionService(empleados, usuarios,
            mock(OrdenAtencionRepository.class), mock(PasswordEncoder.class),
            mock(SesionManager.class), mock(AccesoService.class));

    @ParameterizedTest @NullSource
    @ValueSource(strings = {"", "1234567", "123456789", "12a45678", "12-45678", "１２３４５６７８"})
    void caracterizacionDniInvalidoSinFormularioNoConsultaNiEscribe(String dni) {
        var error = assertThrows(IllegalArgumentException.class, () -> guardar(null, dni));
        assertEquals("El DNI debe contener exactamente 8 dígitos.", error.getMessage());
        verifyNoInteractions(empleados, usuarios);
    }

    @Test void caracterizacionAltaYEdicionConservanCerosSinCuentaOpcional() {
        when(empleados.save(any())).thenAnswer(inv -> inv.getArgument(0));
        guardar(null, "00123456");
        verify(empleados).save(argThat(e -> "00123456".equals(e.getDni())));
        clearInvocations(empleados);
        var existente = Empleado.builder().idEmpleado(7).dni("00000001").build();
        when(empleados.findById(7)).thenReturn(Optional.of(existente));
        guardar(7, "00000002");
        assertEquals("00000002", existente.getDni());
        verify(empleados).save(existente);
        verify(usuarios, never()).save(any());
    }

    private void guardar(Integer id, String dni) {
        service.guardarEmpleado(id, dni, "Ana", "Perez", Cargo.OPERARIO,
                true, false, "", "", true);
    }
}
