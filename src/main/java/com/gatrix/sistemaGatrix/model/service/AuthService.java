package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import com.gatrix.sistemaGatrix.security.CredencialesInvalidasException;
import com.gatrix.sistemaGatrix.security.CuentaDeshabilitadaException;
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
                .orElseThrow(CredencialesInvalidasException::new);

        // Verificar la contraseña antes de informar del estado de la cuenta.
        if (!passwordEncoder.matches(clave, usuario.getClaveHash())) {
            throw new CredencialesInvalidasException();
        }

        if (!Boolean.TRUE.equals(usuario.getActivo())
                || usuario.getEmpleado() == null
                || !Boolean.TRUE.equals(usuario.getEmpleado().getActivo())) {
            throw new CuentaDeshabilitadaException();
        }

        usuario.setUltimoAcceso(LocalDateTime.now());
        usuarioRepository.save(usuario);

        return usuario;
    }
}
