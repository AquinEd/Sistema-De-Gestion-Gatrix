
package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Empleado;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.EmpleadoRepository;
import com.gatrix.sistemaGatrix.model.repository.OrdenAtencionRepository;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.validation.LimitesDatos;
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
    private final AccesoService accesoService;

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

    public record AtencionVista(
            Integer idOrden,
            String cliente,
            LocalDateTime fecha,
            String estado
    ) {
    }

    @Transactional(readOnly = true)
    public List<EmpleadoVista> listarEmpleados() {
        verificarAdministrador();

        Map<Integer, Usuario> usuarios = usuarioRepository.findAll()
                .stream()
                .filter(u -> u.getEmpleado() != null)
                .collect(Collectors.toMap(
                        u -> u.getEmpleado().getIdEmpleado(),
                        Function.identity()
                ));

        return empleadoRepository
                .findAll(Sort.by("apellidos", "nombres"))
                .stream()
                .map(empleado -> {
                    Usuario usuario = usuarios.get(
                            empleado.getIdEmpleado()
                    );

                    return new EmpleadoVista(
                            empleado.getIdEmpleado(),
                            empleado.getDni(),
                            empleado.getNombres(),
                            empleado.getApellidos(),
                            empleado.getCargo(),
                            Boolean.TRUE.equals(empleado.getActivo()),
                            usuario == null
                                    ? null
                                    : usuario.getNombreUsuario(),
                            usuario != null
                                    && Boolean.TRUE.equals(usuario.getActivo()),
                            usuario == null
                                    ? null
                                    : usuario.getUltimoAcceso()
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

        return ordenAtencionRepository
                .findPorEmpleadoConCliente(idEmpleado)
                .stream()
                .limit(3)
                .map(orden -> new AtencionVista(
                        orden.getIdOrden(),
                        orden.getCliente().getNombreRazon(),
                        orden.getFechaHoraIngreso(),
                        orden.getEstado().name()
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
        String documento = limpiar(dni);
        String nombresLimpios = limpiar(nombres);
        String apellidosLimpios = limpiar(apellidos);

        // Validar datos del empleado.
        if (!documento.matches("\\d{8}")) {
            throw new IllegalArgumentException(
                    "El DNI debe contener exactamente 8 dígitos."
            );
        }

        if (nombresLimpios.isBlank()
                || apellidosLimpios.isBlank()
                || cargo == null) {
            throw new IllegalArgumentException(
                    "Completa nombres, apellidos y cargo."
            );
        }

        if (nombresLimpios.length() > 80
                || apellidosLimpios.length() > 80) {
            throw new IllegalArgumentException(
                    "Nombres y apellidos admiten hasta 80 caracteres."
            );
        }

        // Los errores de formulario NO deben disparar consultas JPA.
        String usuarioLimpio = limpiar(nombreUsuario);
        String clave = claveNueva == null ? "" : claveNueva;

        if (asociarCuenta) {
            if (!LimitesDatos.cabeEnBcrypt(clave)) {
                throw new IllegalArgumentException("La contraseña no debe superar 72 bytes en UTF-8.");
            }
            if (usuarioLimpio.length() < 4
                    || usuarioLimpio.length() > 30
                    || !usuarioLimpio.matches("[A-Za-z0-9._-]+")) {
                throw new IllegalArgumentException(
                        "El usuario debe tener entre 4 y 30 caracteres "
                                + "y utilizar letras, números, punto, guion o guion bajo."
                );
            }

            // Vacía en edición conserva el hash; una nueva clave no puede ser solo espacios.
            if (!clave.isEmpty() && (clave.isBlank() || clave.length() < 8)) {
                throw new IllegalArgumentException(
                        "La contraseña debe tener al menos 8 caracteres."
                );
            }

            // Al crear un empleado con cuenta, la contraseña es obligatoria.
            if (idEmpleado == null && (clave.isBlank() || clave.length() < 8)) {
                throw new IllegalArgumentException(
                        "La contraseña inicial debe tener al menos 8 caracteres."
                );
            }
        }


        verificarAdministrador();

        // Obtener el empleado actual o crear uno nuevo.
        Empleado empleado = idEmpleado == null
                ? new Empleado()
                : empleadoRepository.findById(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El empleado ya no existe."
                ));

        // Verificar que el DNI no pertenezca a otro empleado.
        boolean dniRepetido = empleadoRepository.findByDni(documento)
                .filter(e -> !e.getIdEmpleado().equals(idEmpleado))
                .isPresent();

        if (dniRepetido) {
            throw new IllegalArgumentException(
                    "Ya existe otro empleado con ese DNI."
            );
        }

        boolean empleadoActual = esEmpleadoActual(idEmpleado);

        // Impedir que el administrador se quite sus propios permisos.
        if (empleadoActual && !activo) {
            throw new IllegalArgumentException(
                    "No puedes desactivar tu propio empleado."
            );
        }

        if (empleadoActual && cargo != Cargo.ADMINISTRADOR) {
            throw new IllegalArgumentException(
                    "No puedes cambiar tu propio cargo de administrador."
            );
        }

        // Buscar directamente la cuenta asociada, sin recorrer todos los usuarios.
        Usuario cuentaExistente = idEmpleado == null
                ? null
                : usuarioRepository.findByEmpleado_IdEmpleado(idEmpleado)
                .orElse(null);

        if (cuentaExistente != null && !asociarCuenta) {
            throw new IllegalArgumentException(
                    "No se puede desvincular una cuenta existente desde este formulario."
            );
        }

        if (asociarCuenta) {
            // También cubre la creación de una cuenta para un empleado existente.
            if (cuentaExistente == null && (clave.isBlank() || clave.length() < 8)) {
                throw new IllegalArgumentException(
                        "La contraseña inicial debe tener al menos 8 caracteres."
                );
            }

            if (empleadoActual && !cuentaActiva) {
                throw new IllegalArgumentException(
                        "No puedes desactivar tu propia cuenta."
                );
            }

            Usuario usuarioRepetido = usuarioRepository.findByNombreUsuario(usuarioLimpio)
                    .orElse(null);
            if (usuarioRepetido != null
                    && (cuentaExistente == null
                    || !usuarioRepetido.getIdUsuario().equals(cuentaExistente.getIdUsuario()))) {
                throw new IllegalArgumentException("Ese nombre de usuario ya está registrado.");
            }
        }

        // Guardar datos del empleado.
        empleado.setDni(documento);
        empleado.setNombres(nombresLimpios);
        empleado.setApellidos(apellidosLimpios);
        empleado.setCargo(cargo);
        empleado.setActivo(activo);

        empleado = empleadoRepository.save(empleado);

        // Crear o actualizar la cuenta asociada.
        if (asociarCuenta) {
            Usuario usuario = cuentaExistente == null
                    ? new Usuario()
                    : cuentaExistente;

            usuario.setEmpleado(empleado);
            usuario.setNombreUsuario(usuarioLimpio);
            usuario.setActivo(activo && cuentaActiva);

            // Cifrar solo si es una cuenta nueva
            // o si se proporcionó una nueva contraseña.
            if (cuentaExistente == null || !clave.isEmpty()) {
                usuario.setClaveHash(passwordEncoder.encode(clave));
            }

            usuarioRepository.save(usuario);
        }
    }

    @Transactional
    public void cambiarEstado(Integer idEmpleado) {
        verificarAdministrador();

        if (idEmpleado == null) {
            throw new IllegalArgumentException(
                    "Selecciona un empleado válido."
            );
        }

        Empleado empleado = empleadoRepository.findById(idEmpleado)
                .orElseThrow(() -> new IllegalArgumentException(
                        "El empleado ya no existe."
                ));

        boolean nuevoEstado = !Boolean.TRUE.equals(
                empleado.getActivo()
        );

        if (esEmpleadoActual(idEmpleado) && !nuevoEstado) {
            throw new IllegalArgumentException(
                    "No puedes desactivar tu propio empleado."
            );
        }

        empleado.setActivo(nuevoEstado);
        empleadoRepository.save(empleado);

        // Al desactivar un empleado, bloquear también su cuenta.
        // Al reactivarlo, la cuenta permanece bloqueada hasta
        // que un administrador la habilite expresamente.
        if (!nuevoEstado) {
            usuarioRepository.findByEmpleado_IdEmpleado(idEmpleado)
                    .ifPresent(usuario -> {
                        usuario.setActivo(false);
                        usuarioRepository.save(usuario);
                    });
        }
    }

    private boolean esEmpleadoActual(Integer idEmpleado) {
        Usuario actual = sesionManager.getUsuarioActual();

        return idEmpleado != null
                && actual != null
                && actual.getEmpleado() != null
                && idEmpleado.equals(
                actual.getEmpleado().getIdEmpleado()
        );
    }

    private void verificarAdministrador() {
        accesoService.verificarAdministrador();
    }

    private String limpiar(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
