package com.gatrix.sistemaGatrix.empleados.export;

import com.gatrix.sistemaGatrix.model.service.EmpleadoGestionService.EmpleadoVista;
import java.util.List;

/** Codificación exclusivamente de salida; no modifica las vistas ni las entidades. */
public final class EmpleadosCsv {
    private EmpleadosCsv() { }

    public static String serializar(List<EmpleadoVista> empleados) {
        var csv = new StringBuilder("\uFEFFCódigo;DNI;Nombres;Apellidos;Cargo;Estado;Usuario;Estado cuenta");
        for (var e : empleados) {
            String cargo = switch (e.cargo()) {
                case ADMINISTRADOR -> "Administración";
                case RECEPCIONISTA -> "Recepción";
                case OPERARIO -> "Operaciones";
            };
            csv.append("\r\n").append(String.join(";", celda(e.codigo()), celda(e.dni()),
                    celda(e.nombres()), celda(e.apellidos()), celda(cargo),
                    celda(e.activo() ? "Activo" : "Inactivo"), celda(e.nombreUsuario()),
                    celda(!e.tieneCuenta() ? "Sin cuenta" : e.usuarioActivo() ? "Habilitada" : "Deshabilitada")));
        }
        return csv.toString();
    }

    /** ASVS 5.0 V1.2.10. El apóstrofo no garantiza seguridad tras reexportar desde Excel. */
    static String celda(String valor) {
        if (valor == null || valor.isEmpty()) return "\"\"";
        boolean peligroso = false;
        for (int i = 0; i < valor.length();) {
            int cp = valor.codePointAt(i);
            int tipo = Character.getType(cp);
            boolean control = Character.isISOControl(cp) || tipo == Character.FORMAT;
            peligroso |= control;
            if (!control && !Character.isWhitespace(cp) && !Character.isSpaceChar(cp)) {
                peligroso |= "=+-@＝＋－＠".indexOf(cp) >= 0;
                break;
            }
            i += Character.charCount(cp);
        }
        // Representación visible: cada registro ocupa una sola línea física, incluso en visores simples.
        String texto = valor.replace("\r", "\\r").replace("\n", "\\n")
                .replace("\u0085", "\\u0085").replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        if (peligroso) texto = "'" + texto;
        return "\"" + texto.replace("\"", "\"\"") + "\"";
    }
}
