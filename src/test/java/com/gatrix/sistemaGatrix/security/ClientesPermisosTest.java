package com.gatrix.sistemaGatrix.security;

import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.UsuarioRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClientesPermisosTest {
    @ParameterizedTest @EnumSource(Cargo.class)
    void protegeRutaDirectaConCargoVigente(Cargo cargo) {
        var sesion = new SesionManager();
        var usuario = Usuario.builder().idUsuario(1).activo(true)
                .empleado(Empleado.builder().activo(true).cargo(cargo).build()).build();
        sesion.setUsuarioActual(usuario);
        var usuarios = mock(UsuarioRepository.class);
        when(usuarios.findActualConEmpleado(1)).thenReturn(Optional.of(usuario));
        var acceso = new AccesoService(sesion, usuarios);
        var ruta = "/views/modulos/clientes-vehiculos.fxml";
        if (cargo == Cargo.OPERARIO) assertThrows(AccesoDenegadoException.class, () -> acceso.verificarAccesoModulo(ruta));
        else assertDoesNotThrow(() -> acceso.verificarAccesoModulo(ruta));
        usuario.setActivo(false);
        assertThrows(SesionInvalidaException.class, () -> acceso.verificarAccesoModulo(ruta));
    }
}
