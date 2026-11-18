package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.security.SecurityConfig;
import org.junit.jupiter.api.Test;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

import static org.junit.jupiter.api.Assertions.*;

/** Contrato académico de archivos y credenciales; no ejecuta SQL ni abre conexiones. */
class InstalacionAcademicaTest {
    private static final Path BASE = Path.of("scripts/01_instalacion_desde_cero.sql");
    private static final Path DEMO = Path.of("scripts/02_datos_prueba.sql");

    private static String base() throws Exception { return Files.readString(BASE); }
    private static String demo() throws Exception {
        assertTrue(Files.isRegularFile(DEMO), "Falta el segundo script opcional");
        return Files.readString(DEMO);
    }

    @Test void pgAdminEjecutaSinEditarParametros() throws Exception {
        assertFalse(Pattern.compile("CAMBIAR_|base_objetivo|servidor_objetivo|puerto_objetivo|usuario_objetivo|autorizacion|ON_ERROR_STOP|psql", Pattern.CASE_INSENSITIVE)
                .matcher(base()).find(), "La instalación aún requiere configuración SQL manual");
    }

    @Test void scriptsContieneExactamenteDosArchivosSinSubdirectorios() throws Exception {
        try (var paths = Files.walk(Path.of("scripts"))) {
            assertEquals(Set.of(BASE, DEMO), new HashSet<>(paths.filter(p -> !p.equals(Path.of("scripts"))).toList()));
        }
    }

    @Test void creaSoloUnAdministradorConFkObtenidaPorReturning() throws Exception {
        String sql = base();
        assertTrue(sql.contains("WITH alta_admin AS ("), "Falta administrador inicial");
        assertTrue(sql.contains("'99000000', 'Administrador', 'Academico', 'ADMINISTRADOR', true"));
        assertTrue(sql.contains("RETURNING id_empleado"));
        assertTrue(sql.contains("FROM alta_admin"));
        assertFalse(Pattern.compile("VALUES\\s*\\(\\s*1\\s*,\\s*'admin'").matcher(sql).find());
        assertEquals(List.of("servicio", "metodo_pago", "empleado", "usuario"),
                Pattern.compile("INSERT INTO public\\.(\\w+)").matcher(sql).results().map(m -> m.group(1)).toList());
    }

    @Test void hashDeAdminCoincideConPasswordEncoderReal() throws Exception {
        var hash = Pattern.compile("SELECT id_empleado, 'admin', '(\\$2[aby]\\$[^']+)', true FROM alta_admin").matcher(base());
        assertTrue(hash.find(), "Falta BCrypt del administrador");
        var encoder = new SecurityConfig().passwordEncoder();
        assertTrue(encoder.matches("admin1234", hash.group(1)));
        assertFalse(encoder.matches("incorrecta", hash.group(1)));
        assertNotEquals("admin1234", hash.group(1));
    }

    @Test void datosOpcionalesTienenHashesValidosSinComprobantesFabricados() throws Exception {
        String sql = demo();
        var hashes = Pattern.compile(", '(\\$2[aby]\\$[^']+)'\\)").matcher(sql)
                .results().map(m -> m.group(1)).toList();
        assertEquals(4, hashes.size(), "Cuatro cuentas adicionales a admin");
        var encoder = new SecurityConfig().passwordEncoder();
        for (String hash : hashes) assertTrue(encoder.matches("demo1234", hash));
        assertFalse(Pattern.compile("INSERT INTO public\\.comprobante", Pattern.CASE_INSENSITIVE).matcher(sql).find());
        assertTrue(sql.contains("RETURNING id_cliente INTO id_cliente_nuevo"));
        assertTrue(sql.contains("RETURNING id_orden INTO id_orden_nueva"));
        assertTrue(sql.contains("'CONFIRMADO'"));
    }

    @Test void noQuedanVerificadoresSqlAdicionales() {
        assertFalse(Files.exists(Path.of("docs/tdd/instalacion-unica-7d2/02_verificacion_instalacion.sql")));
    }

    @Test void conservaCatalogosOperativosExactos() throws Exception {
        String sql = base();
        for (String fila : List.of(
                "('Lavado basico','Lavado exterior del vehiculo',20.00,30,true)",
                "('Lavado completo','Lavado exterior e interior',35.00,60,true)",
                "('Limpieza interior','Limpieza completa del interior',30.00,45,true)",
                "('Encerado','Aplicacion de cera protectora',25.00,40,true)",
                "('EFECTIVO'),('TARJETA'),('YAPE'),('PLIN'),('TRANSFERENCIA')")) assertTrue(sql.contains(fila));
    }

    @Test void ambosArchivosSonAtomicosYNoDestructivos() throws Exception {
        for (String sql : List.of(base(), demo())) {
            String codigo = sql.replaceAll("(?m)--.*$", "").strip();
            assertTrue(codigo.startsWith("BEGIN;"));
            assertTrue(codigo.endsWith("COMMIT;"));
            assertFalse(Pattern.compile("\\b(DROP|TRUNCATE|CASCADE)\\b|IF NOT EXISTS", Pattern.CASE_INSENSITIVE).matcher(codigo).find());
        }
    }
}
