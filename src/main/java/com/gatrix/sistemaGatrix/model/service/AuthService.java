package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public Usuario autenticar(String nombreUsuario, String clave) {
        Usuario usuario = usuarioRepository.findByNombreUsuario(nombreUsuario)
                .orElseThrow(() -> new RuntimeException("Usuario o contraseña incorrectos"));

        if (!Boolean.TRUE.equals(usuario.getActivo())
                || usuario.getEmpleado() == null
                || !Boolean.TRUE.equals(usuario.getEmpleado().getActivo())) {
            throw new IllegalStateException(
                    "La cuenta o el empleado está inactivo. Contacta al administrador."
            );
        }

        boolean passwordMatches = passwordEncoder.matches(clave, usuario.getClaveHash());
        if (!passwordMatches) {
            throw new RuntimeException("Usuario o contraseña incorrectos");
        }

        usuario.setUltimoAcceso(LocalDateTime.now());
        usuarioRepository.save(usuario);

        return usuario;
    }
}
