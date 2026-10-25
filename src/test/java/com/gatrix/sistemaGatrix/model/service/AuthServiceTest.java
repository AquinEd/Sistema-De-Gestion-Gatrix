package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    @Test
    void rechazaCuentaDeEmpleadoInactivoAunqueUsuarioEsteActivo() {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        AuthService servicio = new AuthService(usuarios, encoder);
        Empleado empleado = Empleado.builder().activo(false).build();
        Usuario usuario = Usuario.builder().nombreUsuario("operario")
                .activo(true).empleado(empleado).claveHash("hash").build();
        when(usuarios.findByNombreUsuario("operario")).thenReturn(Optional.of(usuario));

        assertThrows(IllegalStateException.class, () -> servicio.autenticar("operario", "clave"));

        verify(encoder, never()).matches(any(), any());
        verify(usuarios, never()).save(any());
    }

    @Test
    void aceptaContrasenaConEspaciosCuandoCoincideConHash() {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        AuthService servicio = new AuthService(usuarios, encoder);
        Usuario usuario = Usuario.builder().nombreUsuario("operario")
                .activo(true).empleado(Empleado.builder().activo(true).build()).claveHash("hash").build();
        when(usuarios.findByNombreUsuario("operario")).thenReturn(Optional.of(usuario));
        when(encoder.matches(" clave ", "hash")).thenReturn(true);

        assertSame(usuario, servicio.autenticar("operario", " clave "));
        verify(usuarios).save(usuario);
        assertNotNull(usuario.getUltimoAcceso());
    }
}
