package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.gatrix.sistemaGatrix.security.CredencialesInvalidasException;
import com.gatrix.sistemaGatrix.security.CuentaDeshabilitadaException;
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
        when(encoder.matches("clave", "hash")).thenReturn(true);

        assertThrows(CuentaDeshabilitadaException.class, () -> servicio.autenticar("operario", "clave"));

        verify(encoder).matches("clave", "hash");
        verify(usuarios, never()).save(any());
    }

    @ParameterizedTest @ValueSource(strings = {"usuario", "empleado", "sinEmpleado"})
    void estadoSoloSeRevelaConContrasenaCorrecta(String estado) {
        var usuarios = mock(UsuarioRepository.class); var encoder = mock(PasswordEncoder.class);
        var empleado = Empleado.builder().activo(!estado.equals("empleado")).build();
        var usuario = Usuario.builder().activo(!estado.equals("usuario"))
                .empleado(estado.equals("sinEmpleado") ? null : empleado).claveHash("hash-de-prueba").build();
        when(usuarios.findByNombreUsuario("prueba")).thenReturn(Optional.of(usuario));
        when(encoder.matches("correcta", "hash-de-prueba")).thenReturn(true);
        var servicio = new AuthService(usuarios, encoder);

        assertThrows(CredencialesInvalidasException.class, () -> servicio.autenticar("prueba", "incorrecta"));
        assertThrows(CuentaDeshabilitadaException.class, () -> servicio.autenticar("prueba", "correcta"));
        assertNull(usuario.getUltimoAcceso()); verify(usuarios, never()).save(any());
    }

    @Test void usuarioInexistenteTieneElMismoRechazoDeCredenciales() {
        var usuarios = mock(UsuarioRepository.class); var encoder = mock(PasswordEncoder.class);
        when(usuarios.findByNombreUsuario(anyString())).thenReturn(Optional.empty());
        assertThrows(CredencialesInvalidasException.class, () -> new AuthService(usuarios, encoder).autenticar("ausente", "incorrecta"));
        verifyNoInteractions(encoder); verify(usuarios, never()).save(any());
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
