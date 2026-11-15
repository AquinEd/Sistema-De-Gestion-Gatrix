package com.gatrix.sistemaGatrix.security;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import lombok.Getter;
import lombok.Setter;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Component
@Scope("singleton")
@Getter
@Setter
public class SesionManager {
    private volatile Usuario usuarioActual;

    public boolean haySesionActiva() {
        return usuarioActual != null;
    }

    public void cerrarSesion() {
        this.usuarioActual = null;
    }
}
