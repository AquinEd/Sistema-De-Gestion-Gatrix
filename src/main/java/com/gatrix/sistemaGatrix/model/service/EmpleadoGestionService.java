package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.EmpleadoRepository;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import com.gatrix.sistemaGatrix.security.SesionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmpleadoGestionService {

    private final EmpleadoRepository empleadoRepository;
    private final UsuarioRepository usuarioRepository;
    private final OrdenAtencionRepository ordenAtencionRepository;
    private final PasswordEncoder passwordEncoder;
    private final SesionManager sesionManager;

    public record EmpleadoVista(
            Integer idEmpleado,
            String dni,
            String nombres,
            String apellidos,
            Cargo cargo,
            boolean activo,
            String nombreUsuario,
            boolean usuarioActivo,
            LocalDateTime ultimoAcceso
    ) {
        public String nombreCompleto() {
            return nombres + " " + apellidos;
        }

        public boolean tieneCuenta() {
            return nombreUsuario != null;
        }

        public String codigo() {
            return String.format("EMP-%04d", idEmpleado);
        }
    }

    public record AtencionVista(Integer idOrden, String cliente, LocalDateTime fecha, String estado) {
    }

    @Transactional(readOnly = true)
    public List<EmpleadoVista> listarEmpleados() {
        verificarAdministrador();
        Map<Integer, Usuario> usuarios = usuarioRepository.findAll().stream()
                .collect(Collectors.toMap(u -> u.getEmpleado().getIdEmpleado(), Function.identity()));

        return empleadoRepository.findAll(Sort.by("apellidos", "nombres")).stream()
                .map(e -> {
                    Usuario u = usuarios.get(e.getIdEmpleado());
                    return new EmpleadoVista(
                            e.getIdEmpleado(), e.getDni(), e.getNombres(), e.getApellidos(),
                            e.getCargo(), Boolean.TRUE.equals(e.getActivo()),
                            u == null ? null : u.getNombreUsuario(),
                            u != null && Boolean.TRUE.equals(u.getActivo()),
                            u == null ? null : u.getUltimoAcceso()
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AtencionVista> ultimasAtenciones(Integer idEmpleado) {
        verificarAdministrador();
        if (idEmpleado == null) {
            return List.of();
        }
        return ordenAtencionRepository.findPorEmpleadoConCliente(idEmpleado).stream()
                .limit(3)
                .map(o -> new AtencionVista(
                        o.getIdOrden(), o.getCliente().getNombreRazon(), o.getFechaHoraIngreso(),
                        o.getEstado().name()
                ))
                .toList();
    }

    @Transactional
    public void guardarEmpleado(
            Integer idEmpleado,
            String dni,
            String nombres,
            String apellidos,
            Cargo cargo,
            boolean activo,
            boolean asociarCuenta,
            String nombreUsuario,
            String claveNueva,
            boolean cuentaActiva
    ) {
        verificarAdministrador();
        String documento = limpiar(dni);
        String nombresLimpios = limpiar(nombres);
        String apellidosLimpios = limpiar(apellidos);

        if (!documento.matches("\\d{8}")) {
            throw new IllegalArgumentException("El DNI debe contener exactamente 8 dígitos.");
        }
        if (nombresLimpios.isBlank() || apellidosLimpios.isBlank() || cargo == null) {
            throw new IllegalArgumentException("Completa nombres, apellidos y cargo.");
        }
        if (nombresLimpios.length() > 80 || apellidosLimpios.length() > 80) {
            throw new IllegalArgumentException("Nombres y apellidos admiten hasta 80 caracteres.");
        }

        Empleado empleado = idEmpleado == null ? new Empleado() : empleadoRepository.findById(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException("El empleado ya no existe."));

        boolean dniRepetido = empleadoRepository.findAll().stream()
                .anyMatch(e -> e.getDni().equals(documento)
                        && !e.getIdEmpleado().equals(idEmpleado));
        if (dniRepetido) {
            throw new IllegalArgumentException("Ya existe otro empleado con ese DNI.");
        }

        if (esEmpleadoActual(idEmpleado) && !activo) {
            throw new IllegalArgumentException("No puedes desactivar tu propio empleado.");
        }
        if (esEmpleadoActual(idEmpleado) && cargo != Cargo.ADMINISTRADOR) {
            throw new IllegalArgumentException("No puedes cambiar tu propio cargo de administrador.");
        }

        Usuario cuentaExistente = idEmpleado == null ? null : usuarioRepository.findAll().stream()
                .filter(u -> idEmpleado.equals(u.getEmpleado().getIdEmpleado()))
                .findFirst().orElse(null);

        if (cuentaExistente != null && !asociarCuenta) {
            throw new IllegalArgumentException("No se puede desvincular una cuenta existente desde este formulario.");
        }

        String usuarioLimpio = limpiar(nombreUsuario);
        String clave = claveNueva == null ? "" : claveNueva;

        if (asociarCuenta) {
            if (usuarioLimpio.length() < 4 || usuarioLimpio.length() > 30) {
                throw new IllegalArgumentException("El usuario debe tener entre 4 y 30 caracteres.");
            }
            if (!usuarioLimpio.matches("[A-Za-z0-9._-]+")) {
                throw new IllegalArgumentException("El usuario solo admite letras, números, punto, guion y guion bajo.");
            }
            Usuario usuarioRepetido = usuarioRepository.findByNombreUsuario(usuarioLimpio).orElse(null);
            if (usuarioRepetido != null && (cuentaExistente == null
                    || !usuarioRepetido.getIdUsuario().equals(cuentaExistente.getIdUsuario()))) {
                throw new IllegalArgumentException("Ese nombre de usuario ya está registrado.");
            }
            if (cuentaExistente == null && clave.length() < 8) {
                throw new IllegalArgumentException("La contraseña inicial debe tener al menos 8 caracteres.");
            }
            if (!clave.isBlank() && clave.length() < 8) {
                throw new IllegalArgumentException("La nueva contraseña debe tener al menos 8 caracteres.");
            }
            if (esEmpleadoActual(idEmpleado) && !cuentaActiva) {
                throw new IllegalArgumentException("No puedes desactivar tu propia cuenta.");
            }
        }

        empleado.setDni(documento);
        empleado.setNombres(nombresLimpios);
        empleado.setApellidos(apellidosLimpios);
        empleado.setCargo(cargo);
        empleado.setActivo(activo);
        empleado = empleadoRepository.save(empleado);

        if (asociarCuenta) {
            Usuario usuario = cuentaExistente == null ? new Usuario() : cuentaExistente;
            usuario.setEmpleado(empleado);
            usuario.setNombreUsuario(usuarioLimpio);
            usuario.setActivo(activo && cuentaActiva);
            if (cuentaExistente == null || !clave.isBlank()) {
                usuario.setClaveHash(passwordEncoder.encode(clave));
            }
            usuarioRepository.save(usuario);
        } else if (cuentaExistente != null && !activo) {
            cuentaExistente.setActivo(false);
            usuarioRepository.save(cuentaExistente);
        }
    }

    @Transactional
    public void cambiarEstado(Integer idEmpleado) {
        verificarAdministrador();
        Empleado empleado = empleadoRepository.findById(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException("El empleado ya no existe."));
        boolean nuevoEstado = !Boolean.TRUE.equals(empleado.getActivo());
        if (esEmpleadoActual(idEmpleado) && !nuevoEstado) {
            throw new IllegalArgumentException("No puedes desactivar tu propio empleado.");
        }
        empleado.setActivo(nuevoEstado);
        empleadoRepository.save(empleado);

        // Si se desactiva al empleado, se bloquea también su acceso.
        // Al reactivarlo, el acceso permanece bloqueado hasta habilitarlo expresamente.
        if (!nuevoEstado) {
            usuarioRepository.findAll().stream()
                    .filter(u -> idEmpleado.equals(u.getEmpleado().getIdEmpleado()))
                    .findFirst().ifPresent(u -> {
                        u.setActivo(false);
                        usuarioRepository.save(u);
                    });
        }
    }

    private boolean esEmpleadoActual(Integer idEmpleado) {
        Usuario actual = sesionManager.getUsuarioActual();
        return idEmpleado != null && actual != null && actual.getEmpleado() != null
                && idEmpleado.equals(actual.getEmpleado().getIdEmpleado());
    }

    private void verificarAdministrador() {
        Usuario actual = sesionManager.getUsuarioActual();
        if (actual == null || actual.getEmpleado() == null
                || actual.getEmpleado().getCargo() != Cargo.ADMINISTRADOR) {
            throw new IllegalStateException("Solo un administrador puede gestionar empleados.");
        }
    }

    private String limpiar(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
