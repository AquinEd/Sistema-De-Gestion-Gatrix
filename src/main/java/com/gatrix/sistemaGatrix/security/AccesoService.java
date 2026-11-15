package com.gatrix.sistemaGatrix.security;

import com.gatrix.sistemaGatrix.model.entity.Cargo;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccesoService {

    private final SesionManager sesionManager;
    private final UsuarioRepository usuarioRepository;

    // La sesión de memoria solo identifica al usuario; los privilegios se vuelven
    // a comprobar en BD para que una cuenta desactivada pierda acceso inmediatamente.
    @Transactional(readOnly = true)
    public Cargo cargoVigente() {
        return usuarioVigente(sesionManager.getUsuarioActual()).getEmpleado().getCargo();
    }

    @Transactional(readOnly = true)
    public Integer operarioVigente() {
        return operarioVigente(sesionManager.getUsuarioActual());
    }

    /** Una acción confirmada en otra sesión debe caducar antes de entrar al dominio. */
    @Transactional(readOnly = true)
    public Integer operarioVigente(Usuario sesionEsperada) {
        Usuario sesion = sesionManager.getUsuarioActual();
        if (sesion != sesionEsperada) throw new AccesoDenegadoException("La sesión de la confirmación cambió.");
        var empleado = usuarioVigente(sesion).getEmpleado();
        if (empleado.getCargo() != Cargo.OPERARIO)
            throw new AccesoDenegadoException("Solo el operario puede consultar sus atenciones.");
        if (empleado.getIdEmpleado() == null)
            throw new SesionInvalidaException("Falta la identidad del empleado.");
        return empleado.getIdEmpleado();
    }

    private Usuario usuarioVigente(Usuario sesion) {
        if (sesion == null || sesion.getIdUsuario() == null) {
            throw new SesionInvalidaException("Debes iniciar sesión.");
        }
        Usuario actual = usuarioRepository.findActualConEmpleado(sesion.getIdUsuario())
                .orElseThrow(() -> new SesionInvalidaException("La cuenta ya no existe."));
        if (!Boolean.TRUE.equals(actual.getActivo())
                || actual.getEmpleado() == null
                || !Boolean.TRUE.equals(actual.getEmpleado().getActivo())) {
            throw new SesionInvalidaException("La cuenta o el empleado ya no está activo.");
        }
        return actual;
    }

    public void verificarAdministrador() {
        if (cargoVigente() != Cargo.ADMINISTRADOR) {
            throw new AccesoDenegadoException("Solo los administradores pueden gestionar empleados.");
        }
    }

    public enum Modulo {
        DASHBOARD("dashboard", Cargo.values()),
        MIS_ATENCIONES("mis-atenciones", Cargo.OPERARIO),
        ATENCION("atencion", Cargo.ADMINISTRADOR, Cargo.RECEPCIONISTA),
        CLIENTES_VEHICULOS("clientes-vehiculos", Cargo.ADMINISTRADOR, Cargo.RECEPCIONISTA),
        FINANZAS("finanzas", Cargo.ADMINISTRADOR, Cargo.RECEPCIONISTA),
        ALMACEN("almacen", Cargo.ADMINISTRADOR, Cargo.OPERARIO),
        EMPLEADOS("empleados", Cargo.ADMINISTRADOR);

        private final String recurso;
        private final Set<Cargo> cargos;

        Modulo(String vista, Cargo... cargos) {
            this.recurso = "/" + vista + ".fxml";
            this.cargos = Set.of(cargos);
        }

        private boolean permite(Cargo cargo) {
            return cargo != null && cargos.contains(cargo);
        }
    }

    public void verificarAcceso(Modulo modulo) {
        Cargo cargo = cargoVigente();
        if (!modulo.permite(cargo)) {
            throw new AccesoDenegadoException("No tienes permisos para acceder a este módulo.");
        }
    }

    /** Instantánea para una operación de lectura; nunca se conserva entre operaciones. */
    public Set<Modulo> modulosPermitidos() {
        Cargo cargo = cargoVigente();
        if (cargo == null) {
            throw new SesionInvalidaException("La cuenta no tiene un cargo válido.");
        }
        return Arrays.stream(Modulo.values())
                .filter(modulo -> modulo.permite(cargo))
                .collect(Collectors.toUnmodifiableSet());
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
