package com.gatrix.sistemaGatrix.security;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccesoService {

    private final SesionManager sesionManager;
    private final UsuarioRepository usuarioRepository;

    // La sesión de memoria solo identifica al usuario; los privilegios se vuelven
    // a comprobar en BD para que una cuenta desactivada pierda acceso inmediatamente.
    @Transactional(readOnly = true)
    public Cargo cargoVigente() {
        Usuario sesion = sesionManager.getUsuarioActual();
        if (sesion == null || sesion.getIdUsuario() == null) {
            throw new IllegalStateException("Debes iniciar sesión.");
        }
        Usuario actual = usuarioRepository.findActualConEmpleado(sesion.getIdUsuario())
                .orElseThrow(() -> new IllegalStateException("La cuenta ya no existe."));
        if (!Boolean.TRUE.equals(actual.getActivo())
                || actual.getEmpleado() == null
                || !Boolean.TRUE.equals(actual.getEmpleado().getActivo())) {
            throw new IllegalStateException("La cuenta o el empleado ya no está activo.");
        }
        return actual.getEmpleado().getCargo();
    }

    public void verificarAdministrador() {
        if (cargoVigente() != Cargo.ADMINISTRADOR) {
            throw new IllegalStateException("Solo los administradores pueden gestionar empleados.");
        }
    }

    public void verificarAccesoModulo(String recurso) {
        Cargo cargo = cargoVigente();
        boolean dashboard = recurso.endsWith("/dashboard.fxml");
        boolean atencion = recurso.endsWith("/atencion.fxml");
        boolean finanzas = recurso.endsWith("/finanzas.fxml");
        boolean almacen = recurso.endsWith("/almacen.fxml");
        boolean empleados = recurso.endsWith("/empleados.fxml");

        boolean permitido = switch (cargo) {
            case ADMINISTRADOR -> dashboard || atencion || finanzas || almacen || empleados;
            case RECEPCIONISTA -> dashboard || atencion || finanzas;
            case OPERARIO -> dashboard || almacen;
        };
        if (!permitido) {
            throw new IllegalStateException("No tienes permisos para abrir este módulo.");
        }
    }
}
