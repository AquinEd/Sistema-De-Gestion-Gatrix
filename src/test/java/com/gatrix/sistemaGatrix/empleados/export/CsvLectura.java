package com.gatrix.sistemaGatrix.empleados.export;

import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Lector pequeño para comprobar la estructura lógica, sin dependencias nuevas. */
public final class CsvLectura {
    private CsvLectura() { }
    public static List<List<String>> leer(String csv) {
        assertTrue(csv.startsWith("\ufeff"));
        var filas = new ArrayList<List<String>>();
        for (String linea : csv.substring(1).split("\r\n", -1)) {
            assertFalse(linea.contains("\r") || linea.contains("\n"));
            var fila = new ArrayList<String>();
            int i = 0;
            while (true) {
                var valor = new StringBuilder();
                if (i < linea.length() && linea.charAt(i) == '"') {
                    i++;
                    boolean cerrada = false;
                    while (i < linea.length()) {
                        char c = linea.charAt(i++);
                        if (c == '"') {
                            if (i < linea.length() && linea.charAt(i) == '"') { valor.append('"'); i++; }
                            else { cerrada = true; break; }
                        } else valor.append(c);
                    }
                    assertTrue(cerrada, "Comillas sin cerrar");
                } else {
                    while (i < linea.length() && linea.charAt(i) != ';') {
                        char c = linea.charAt(i++);
                        assertNotEquals('"', c, "Comilla fuera de celda citada");
                        valor.append(c);
                    }
                }
                fila.add(valor.toString());
                if (i == linea.length()) break;
                assertEquals(';', linea.charAt(i++), "Solo separador tras cerrar comillas");
            }
            assertEquals(8, fila.size(), "Cada registro debe tener ocho columnas");
            filas.add(List.copyOf(fila));
        }
        return List.copyOf(filas);
    }
}
