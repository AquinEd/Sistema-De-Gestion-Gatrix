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
    private static final Path RETIRADA = SCRIPTS.resolve("db/7d1");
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

    @Test void caracterizacionInstaladorV46YaCumpleElContratoTemporal() throws Exception {
        String sql = Files.readString(SCRIPTS.resolve("db/v4.6/01_creacion_desde_cero.sql"));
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

    @Test void preflightSeEntregaConTransaccionSoloLecturaYDiagnosticoDeDatosYDependencias() throws Exception {
        assertTrue(Files.isRegularFile(RETIRADA.resolve("00_preflight.sql")), "Falta el preflight de solo lectura");
        String sql = sinComentarios(Files.readString(RETIRADA.resolve("00_preflight.sql")));
        assertTrue(sql.startsWith("BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;"));
        assertTrue(sql.endsWith("COMMIT;"));
        assertFalse(Pattern.compile("(?i)\\b(ALTER|DROP|DELETE|INSERT|UPDATE|CREATE|CALL|DO|COPY)\\b")
                .matcher(sql.replaceAll("'[^']*'", "''")).find());
        for (String diagnostico : Set.of("current_database()", "inet_server_addr()", "pg_attribute",
                "pg_depend", "pg_get_functiondef", "pg_get_triggerdef", "pg_get_viewdef",
                "pg_get_constraintdef", "pg_get_indexdef", "valores_no_nulos", "fecha_hora_entrega")) {
            assertTrue(sql.contains(diagnostico), diagnostico);
        }
    }

    @Test void retiradaSeEntregaCerradaPorDefectoYConControlesAntesDelUnicoDrop() throws Exception {
        assertTrue(Files.isRegularFile(RETIRADA.resolve("01_retirar_fecha_hora_entrega.sql")),
                "Falta la propuesta de retirada protegida");
        String sql = sinComentarios(Files.readString(RETIRADA.resolve("01_retirar_fecha_hora_entrega.sql")));
        String drop = "ALTER TABLE public.orden_atencion DROP COLUMN fecha_hora_entrega RESTRICT;";
        int posicion = sql.indexOf(drop);
        assertTrue(posicion > 0);
        assertTrue(sql.startsWith("BEGIN;"));
        assertTrue(sql.endsWith("COMMIT;"));
        assertTrue(sql.contains("SET LOCAL lock_timeout = '5s'"));
        assertTrue(sql.contains("SET LOCAL statement_timeout = '60s'"));
        for (String control : Set.of("CAMBIAR_BASE_OBJETIVO", "CONFIRMAR_RESPALDO_RESTAURADO",
                "CONFIRMAR_REVISION_DEPENDENCIAS", "current_database() <> base_objetivo",
                "LOCK TABLE public.orden_atencion IN ACCESS EXCLUSIVE MODE", "pg_inherits",
                "relrowsecurity", "pg_attribute", "pg_depend", "pg_get_functiondef",
                "fecha_hora_entrega IS NOT NULL", "RAISE EXCEPTION")) {
            assertTrue(sql.substring(0, posicion).contains(control), control);
        }
        String restante = sql.replace(drop, "");
        assertFalse(Pattern.compile("(?i)\\b(ALTER|DROP|DELETE|INSERT|UPDATE|CASCADE)\\b")
                .matcher(restante.replaceAll("'[^']*'", "''")).find());
        assertTrue(sql.substring(posicion + drop.length()).contains("attname = 'fecha_hora_entrega'"));
        for (String fecha : FECHAS) assertTrue(restante.contains(fecha), fecha);
    }

    private static String sinComentarios(String sql) {
        return sql.replaceAll("(?m)--.*$", "").strip();
    }
}
