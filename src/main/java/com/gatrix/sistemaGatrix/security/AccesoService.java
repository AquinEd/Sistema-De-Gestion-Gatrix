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
            throw new AccesoDenegadoException("Debes iniciar sesión.");
        }
        Usuario actual = usuarioRepository.findActualConEmpleado(sesion.getIdUsuario())
                .orElseThrow(() -> new AccesoDenegadoException("La cuenta ya no existe."));
        if (!Boolean.TRUE.equals(actual.getActivo())
                || actual.getEmpleado() == null
                || !Boolean.TRUE.equals(actual.getEmpleado().getActivo())) {
            throw new AccesoDenegadoException("La cuenta o el empleado ya no está activo.");
        }
        return actual.getEmpleado().getCargo();
    }

    public void verificarAdministrador() {
        if (cargoVigente() != Cargo.ADMINISTRADOR) {
            throw new AccesoDenegadoException("Solo los administradores pueden gestionar empleados.");
        }
    }

    public enum Modulo {
        DASHBOARD("dashboard", Cargo.values()),
        ATENCION("atencion", Cargo.ADMINISTRADOR, Cargo.RECEPCIONISTA),
        FINANZAS("finanzas", Cargo.ADMINISTRADOR, Cargo.RECEPCIONISTA),
        ALMACEN("almacen", Cargo.ADMINISTRADOR, Cargo.OPERARIO),
        EMPLEADOS("empleados", Cargo.ADMINISTRADOR);

        private final String recurso;
        private final java.util.Set<Cargo> cargos;

        Modulo(String vista, Cargo... cargos) {
            this.recurso = "/" + vista + ".fxml";
            this.cargos = java.util.Set.of(cargos);
        }
    }

    public void verificarAcceso(Modulo modulo) {
        Cargo cargo = cargoVigente();
        if (cargo == null || !modulo.cargos.contains(cargo)) {
            throw new AccesoDenegadoException("No tienes permisos para acceder a este módulo.");
        }
    }

    public void verificarAccesoModulo(String recurso) {
        for (Modulo modulo : Modulo.values()) {
            if (recurso != null && recurso.endsWith(modulo.recurso)) {
                verificarAcceso(modulo);
                return;
            }
        }
        throw new AccesoDenegadoException("No tienes permisos para abrir este módulo.");
    }
}
