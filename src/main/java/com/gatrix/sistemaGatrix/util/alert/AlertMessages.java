package com.gatrix.sistemaGatrix.util.alert;

import java.util.ArrayList;
import java.util.List;

public final class AlertMessages {
    private AlertMessages() {}

    public static String agrupar(List<String> errores, List<String> advertencias) {
        List<String> partes = new ArrayList<>();
        agregarSeccion(partes, "Errores", errores);
        agregarSeccion(partes, "Advertencias", advertencias);
        return partes.isEmpty() ? "Sin mensajes." : String.join("\n\n", partes);
    }

    private static void agregarSeccion(List<String> partes, String titulo, List<String> mensajes) {
        if (mensajes == null || mensajes.isEmpty()) return;
        List<String> lineas = mensajes.stream()
                .filter(m -> m != null && !m.isBlank())
                .map(m -> "• " + m.trim())
                .toList();
        if (!lineas.isEmpty()) partes.add(titulo + ":\n" + String.join("\n", lineas));
    }
}
