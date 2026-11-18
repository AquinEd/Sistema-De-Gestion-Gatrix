package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.security.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmpleadoClaveTest {
    final EmpleadoRepository empleados = mock(EmpleadoRepository.class);
    final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    final PasswordEncoder encoder = mock(PasswordEncoder.class);
    final EmpleadoGestionService service = new EmpleadoGestionService(empleados, usuarios,
            mock(OrdenAtencionRepository.class), encoder, mock(SesionManager.class), mock(AccesoService.class));

    @ParameterizedTest @ValueSource(strings = {"a", "á"})
    void claveSobreLimiteRealBcryptSeRechazaAntesDeEscribir(String caracter) {
        var real = new SecurityConfig().passwordEncoder();
        String clave = caracter.repeat(caracter.equals("a") ? 73 : 37);
        // Caracteriza la restricción del encoder real, independiente de la validación del servicio.
        assertThrows(IllegalArgumentException.class, () -> real.encode(clave));
        when(encoder.encode(anyString())).thenAnswer(inv -> real.encode(inv.getArgument(0)));
        var error = assertThrows(IllegalArgumentException.class, () -> guardar(null, clave));
        verify(empleados, never()).save(any());
        verify(usuarios, never()).save(any());
        assertTrue(error.getMessage().contains("contraseña"));
        verifyNoInteractions(encoder);
    }

    @ParameterizedTest @ValueSource(strings = {"a", "á"})
    void claveDe72BytesSeCifraSinTruncar(String caracter) {
        Usuario usuario = prepararCuenta();
        var real = new SecurityConfig().passwordEncoder();
        String clave = caracter.repeat(caracter.equals("a") ? 72 : 36);
        when(encoder.encode(clave)).thenAnswer(inv -> real.encode(clave));
        guardar(2, clave);
        assertTrue(real.matches(clave, usuario.getClaveHash()));
        verify(encoder).encode(clave);
        verify(usuarios).save(usuario);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "        ", "\t\t\t\t\t\t\t\t"})
    void nuevaCuentaRechazaClaveVaciaOBlancaSinEscribir(String clave) {
        assertThrows(IllegalArgumentException.class, () -> guardar(null, clave));
        verifyNoInteractions(encoder);
        verify(empleados, never()).save(any());
        verify(usuarios, never()).save(any());
    }

    @Test
    void cambioDeClaveRechazaEspaciosSinModificarHash() {
        Usuario usuario = prepararCuenta();
        assertThrows(IllegalArgumentException.class, () -> guardar(2, "        "));
        assertEquals("hash-anterior", usuario.getClaveHash());
        verifyNoInteractions(encoder);
        verify(empleados, never()).save(any());
        verify(usuarios, never()).save(any());
    }

    @Test
    void edicionSinClaveNuevaConservaHashExistente() {
        Usuario usuario = prepararCuenta();
        guardar(2, "");
        assertEquals("hash-anterior", usuario.getClaveHash());
        verifyNoInteractions(encoder);
        verify(usuarios).save(usuario);
    }

    private Usuario prepararCuenta() {
        Empleado empleado = Empleado.builder().idEmpleado(2).build();
        Usuario usuario = Usuario.builder().idUsuario(3).empleado(empleado).claveHash("hash-anterior").build();
        when(empleados.findById(2)).thenReturn(Optional.of(empleado));
        when(usuarios.findByEmpleado_IdEmpleado(2)).thenReturn(Optional.of(usuario));
        when(empleados.save(any())).thenReturn(empleado);
        return usuario;
    }

    private void guardar(Integer id, String clave) {
        service.guardarEmpleado(id, "12345678", "Ana", "Perez", Cargo.OPERARIO,
                true, true, "ana.perez", clave, true);
    }
}
