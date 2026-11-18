package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.OrdenAtencion;
import jakarta.persistence.Column;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Caracterización JPA/SQL y controles estáticos de entrega; no ejecuta SQL ni conecta a una BD. */
class EsquemaFechaEntregaTest {
    private static final Path SCRIPTS = Path.of("scripts");
    private static final Set<String> FECHAS = Set.of("fecha_hora_ingreso",
            "fecha_hora_entrega_estimada", "fecha_hora_finalizacion", "fecha_hora_entrega_real");

    @Test void caracterizacionJpaMantieneLasCuatroFechasSeparadas() {
        var fechas = Arrays.stream(OrdenAtencion.class.getDeclaredFields())
                .filter(f -> f.getType() == LocalDateTime.class)
                .collect(Collectors.toMap(f -> f.getAnnotation(Column.class).name(), f -> f.getName()));
        assertEquals(Map.of("fecha_hora_ingreso", "fechaHoraIngreso",
                "fecha_hora_entrega_estimada", "fechaHoraEntregaEstimada",
                "fecha_hora_finalizacion", "fechaHoraFinalizacion",
                "fecha_hora_entrega_real", "fechaHoraEntregaReal"), fechas);
    }

    @Test void instaladorActualConservaElContratoTemporal() throws Exception {
        String sql = Files.readString(SCRIPTS.resolve("01_instalacion_desde_cero.sql"));
        var tabla = Pattern.compile("CREATE TABLE public\\.orden_atencion \\((.*?)\\n\\);", Pattern.DOTALL)
                .matcher(sql);
        assertTrue(tabla.find());
        var columnas = Pattern.compile("(?m)^\\s+(fecha_\\w+) TIMESTAMP\\b").matcher(tabla.group(1));
        var fechas = columnas.results().map(m -> m.group(1)).collect(Collectors.toSet());
        assertEquals(FECHAS, fechas);
        assertFalse(Pattern.compile("\\bfecha_hora_entrega\\b").matcher(sql).find());
        for (String regla : Set.of(
                "fecha_hora_entrega_estimada IS NULL OR fecha_hora_entrega_estimada >= fecha_hora_ingreso",
                "fecha_hora_finalizacion IS NULL OR fecha_hora_finalizacion >= fecha_hora_ingreso",
                "fecha_hora_entrega_real IS NULL OR (fecha_hora_finalizacion IS NOT NULL AND fecha_hora_entrega_real >= fecha_hora_finalizacion)")) {
            assertTrue(sql.contains(regla), regla);
        }
    }

    @Test void caracterizacionCodigoEjecutableNoUsaLaFechaAntigua() throws Exception {
        var antigua = Pattern.compile("\\bfecha_hora_entrega\\b|\\b(?:get|set)?[Ff]echaHoraEntrega\\b");
        try (var archivos = Files.walk(Path.of("src/main"))) {
            for (Path archivo : archivos.filter(Files::isRegularFile)
                    .filter(p -> p.toString().matches(".*\\.(java|fxml|sql)$")).toList()) {
                assertFalse(antigua.matcher(Files.readString(archivo)).find(), archivo.toString());
            }
        }
    }

    @Test void datosDePruebaUsanLasCuatroFechasSinCrearOtraEstructura() throws Exception {
        String sql = Files.readString(SCRIPTS.resolve("02_datos_prueba.sql"));
        for (String fecha : FECHAS) assertTrue(sql.contains(fecha), fecha);
        assertFalse(Pattern.compile("\\bfecha_hora_entrega\\b").matcher(sql).find());
        assertFalse(sql.contains("CREATE TABLE"));
    }
}
