package com.gatrix.sistemaGatrix.security;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Caracterización de los permisos incorporados desde Finanzas. */
class AccesoServiceTest {
    @ParameterizedTest @EnumSource(Cargo.class)
    void modulosSeAutorizanSegunCargoPersistido(Cargo cargo) {
        var sesion = new SesionManager();
        sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
        var repositorio = mock(UsuarioRepository.class);
        var empleado = Empleado.builder().cargo(cargo).activo(true).build();
        when(repositorio.findActualConEmpleado(1)).thenReturn(Optional.of(
                Usuario.builder().idUsuario(1).activo(true).empleado(empleado).build()));
        var servicio = new AccesoService(sesion, repositorio);
        for (String modulo : new String[]{"dashboard", "atencion", "finanzas", "almacen", "empleados"}) {
            boolean permitido = cargo == Cargo.ADMINISTRADOR || modulo.equals("dashboard")
                    || cargo == Cargo.RECEPCIONISTA && (modulo.equals("atencion") || modulo.equals("finanzas"))
                    || cargo == Cargo.OPERARIO && modulo.equals("almacen");
            if (permitido) assertDoesNotThrow(() -> servicio.verificarAccesoModulo("/views/modulos/" + modulo + ".fxml"));
            else assertThrows(IllegalStateException.class,
                    () -> servicio.verificarAccesoModulo("/views/modulos/" + modulo + ".fxml"));
        }
        if (cargo == Cargo.OPERARIO) assertDoesNotThrow(() -> servicio.verificarAccesoModulo("/views/modulos/mis-atenciones.fxml"));
        else assertThrows(AccesoDenegadoException.class, () -> servicio.verificarAccesoModulo("/views/modulos/mis-atenciones.fxml"));
        empleado.setActivo(false);
        assertThrows(IllegalStateException.class, () -> servicio.verificarAccesoModulo("/views/modulos/dashboard.fxml"));
    }

    @Test void sinSesionNoPermiteGestionarEmpleados() {
        var servicio = new AccesoService(new SesionManager(), mock(UsuarioRepository.class));
        assertThrows(IllegalStateException.class, servicio::verificarAdministrador);
    }
}
