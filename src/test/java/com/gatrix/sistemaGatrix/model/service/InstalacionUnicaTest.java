package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.model.entity.*;
import jakarta.persistence.*;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Primera barrera estática independiente de JPA. No demuestra equivalencia PostgreSQL. */
class InstalacionUnicaTest {
    private static final Path CANONICO = Path.of("scripts/01_instalacion_desde_cero.sql");
    private static final List<Class<?>> ENTIDADES = List.of(Cliente.class, Vehiculo.class, Empleado.class,
            Usuario.class, Servicio.class, MetodoPago.class, OrdenAtencion.class, DetalleOrden.class,
            Pago.class, Comprobante.class, Producto.class, MovimientoInventario.class);

    private static String canonico() throws Exception {
        assertTrue(Files.isRegularFile(CANONICO), "Falta el instalador canónico 7D.2");
        return Files.readString(CANONICO);
    }

    private static Map<String, Map<String, String>> tablas(String sql) {
        var tablas = new LinkedHashMap<String, Map<String, String>>();
        var matcher = Pattern.compile("CREATE TABLE (?:public\\.)?(\\w+) \\((.*?)\\n\\);", Pattern.DOTALL).matcher(sql);
        while (matcher.find()) {
            var columnas = new LinkedHashMap<String, String>();
            var campos = Pattern.compile("(?m)^    (\\w+) ((?:INTEGER|SMALLINT|TIMESTAMP|BOOLEAN|BYTEA|VARCHAR\\(\\d+\\)|NUMERIC\\(\\d+,\\d+\\))[^\\n]*)").matcher(matcher.group(2));
            while (campos.find()) assertNull(columnas.put(campos.group(1), campos.group(2).strip()), "Columna duplicada");
            assertNull(tablas.put(matcher.group(1), columnas), "Tabla duplicada");
        }
        return tablas;
    }

    @Test void columnasContrastadasConAnotacionesJpaReales() throws Exception {
        var actual = tablas(canonico());
        assertEquals(ENTIDADES.stream().map(e -> e.getAnnotation(Table.class).name()).collect(Collectors.toSet()), actual.keySet());
        int cantidad = 0;
        for (var entidad : ENTIDADES) {
            String tabla = entidad.getAnnotation(Table.class).name();
            Set<String> mapeadas = new HashSet<>();
            for (Field campo : entidad.getDeclaredFields()) {
                var columna = campo.getAnnotation(Column.class);
                var union = campo.getAnnotation(JoinColumn.class);
                if (columna == null && union == null) continue;
                String nombre = union != null ? union.name() : columna.name().isEmpty() ? snake(campo.getName()) : columna.name();
                mapeadas.add(nombre);
                String definicion = actual.get(tabla).get(nombre);
                assertNotNull(definicion, tabla + "." + nombre);
                String tipo = union != null ? "INTEGER" : tipo(campo, columna);
                assertTrue(definicion.startsWith(tipo), tabla + "." + nombre + ": " + definicion + " / " + tipo);
                boolean requerida = union != null ? !union.nullable() : !columna.nullable();
                if (requerida || campo.isAnnotationPresent(Id.class))
                    assertTrue(definicion.contains("NOT NULL") || definicion.contains("PRIMARY KEY"), tabla + "." + nombre);
                else assertFalse(definicion.contains("NOT NULL"), tabla + "." + nombre);
            }
            assertEquals(mapeadas, actual.get(tabla).keySet(), tabla);
            cantidad += mapeadas.size();
        }
        assertEquals(79, cantidad);
    }

    @Test void conservaContratoV46ConDeltasExplicitos() throws Exception {
        String sql = canonico().replace("    instantanea BYTEA,", "");
        var esperado = new Properties();
        try (var in = getClass().getResourceAsStream("/schema/contrato-v46.properties")) {
            assertNotNull(in);
            esperado.load(in);
        }
        Map<String, String> actual = new TreeMap<>();
        var tablas = Pattern.compile("CREATE TABLE public\\.(\\w+) \\((.*?)\\n\\);", Pattern.DOTALL).matcher(sql);
        while (tablas.find()) actual.put("table." + tablas.group(1), huella(tablas.group(2)));
        var checks = Pattern.compile("ALTER TABLE public\\.(\\w+) ADD CONSTRAINT (\\w+) CHECK \\(([^\\n]*)\\);").matcher(sql);
        while (checks.find()) actual.put("check." + checks.group(2), huella(checks.group(1) + "|" + checks.group(3)));
        var indices = Pattern.compile("CREATE (UNIQUE )?INDEX (\\w+) ON public\\.(\\w+) \\(([^\\n]*)\\);").matcher(sql);
        while (indices.find()) actual.put("index." + indices.group(2), huella((indices.group(1) == null ? "" : indices.group(1)) + "|" + indices.group(3) + "|" + indices.group(4)));
        var funciones = Pattern.compile("CREATE FUNCTION public\\.(\\w+)\\(\\)(.*?)\\$\\$;", Pattern.DOTALL).matcher(sql);
        while (funciones.find()) actual.put("function." + funciones.group(1), huella(funciones.group(2)));
        var triggers = Pattern.compile("CREATE TRIGGER (\\w+)(.*?);", Pattern.DOTALL).matcher(sql);
        while (triggers.find()) actual.put("trigger." + triggers.group(1), huella(triggers.group(2)));
        assertEquals(55, actual.size());
        assertEquals(esperado.stringPropertyNames(), actual.keySet());
        for (String key : actual.keySet()) assertEquals(esperado.getProperty(key), actual.get(key), key);
        assertFalse(Pattern.compile("\\bfecha_hora_entrega\\b").matcher(sql).find());
        assertFalse(sql.contains("ck_orden_fechas"));
        assertFalse(sql.contains("CASCADE"));
    }

    private static String huella(String sql) throws Exception {
        String normalizado = sql.replaceAll("(?m)--.*$", "").replaceAll("\\s+", "");
        return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(normalizado.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test void clavesYRelacionesContrastadasConJpaReal() throws Exception {
        String sql = canonico();
        int relaciones = 0;
        int unicas = 0;
        for (Class<?> entidad : ENTIDADES) {
            Table tabla = entidad.getAnnotation(Table.class);
            var bloque = Pattern.compile("CREATE TABLE public\\." + tabla.name() + " \\((.*?)\\n\\);", Pattern.DOTALL).matcher(sql);
            assertTrue(bloque.find(), tabla.name());
            String compacto = bloque.group(1).replaceAll("\\s+", "");
            for (Field campo : entidad.getDeclaredFields()) {
                if (campo.isAnnotationPresent(Id.class)) {
                    String nombre = campo.getAnnotation(Column.class).name();
                    assertTrue(compacto.contains(nombre + "INTEGERGENERATED"), tabla.name());
                    assertTrue(compacto.contains("ASIDENTITYPRIMARYKEY"), tabla.name());
                }
                if (campo.isAnnotationPresent(EmbeddedId.class)) {
                    var pk = Pattern.compile("PRIMARY KEY \\(([^)]+)\\)").matcher(bloque.group(1));
                    assertTrue(pk.find());
                    Set<String> esperadas = Arrays.stream(campo.getType().getDeclaredFields())
                            .filter(f -> f.isAnnotationPresent(Column.class))
                            .map(f -> f.getAnnotation(Column.class).name()).collect(Collectors.toSet());
                    assertEquals(esperadas, Set.of(pk.group(1).replace(" ", "").split(",")));
                }
                JoinColumn union = campo.getAnnotation(JoinColumn.class);
                if (union == null) continue;
                String destino = campo.getType().getAnnotation(Table.class).name();
                String pk = Arrays.stream(campo.getType().getDeclaredFields()).filter(f -> f.isAnnotationPresent(Id.class))
                        .findFirst().orElseThrow().getAnnotation(Column.class).name();
                String referencia = "REFERENCESpublic." + destino + "(" + pk + ")";
                assertTrue(compacto.contains("FOREIGNKEY(" + union.name() + ")" + referencia)
                        || compacto.contains(union.name() + "INTEGERNOTNULL" + referencia), tabla.name() + "." + union.name());
                relaciones++;
            }
            for (UniqueConstraint unica : tabla.uniqueConstraints()) {
                assertTrue(compacto.contains("CONSTRAINT" + unica.name() + "UNIQUE(" + String.join(",", unica.columnNames()) + ")"), unica.name());
                unicas++;
            }
        }
        assertEquals(12, relaciones);
        assertEquals(10, unicas);
        assertEquals(12, Pattern.compile("REFERENCES public\\.").matcher(sql).results().count());
    }

    @Test void objetosEnOrdenSinReemplazoNiDdlDestructivo() throws Exception {
        String sql = canonico();
        var creadas = new HashSet<String>();
        var relaciones = Pattern.compile("CREATE TABLE public\\.(\\w+)|REFERENCES public\\.(\\w+)").matcher(sql);
        while (relaciones.find()) {
            if (relaciones.group(1) != null) assertTrue(creadas.add(relaciones.group(1)));
            else assertTrue(creadas.contains(relaciones.group(2)), "FK antes de tabla destino");
        }
        assertEquals(12, creadas.size());
        assertEquals(4, Pattern.compile("(?m)^CREATE FUNCTION public\\.").matcher(sql).results().count());
        assertEquals(4, Pattern.compile("(?m)^CREATE TRIGGER ").matcher(sql).results().count());
        assertFalse(Pattern.compile("(?im)^\\s*(DROP|TRUNCATE|CREATE OR REPLACE|ALTER.*DROP)\\b").matcher(sql).find());
        assertFalse(sql.contains("IF NOT EXISTS"));
        assertTrue(sql.lastIndexOf("CREATE TABLE") < sql.indexOf("CREATE FUNCTION"));
        assertTrue(sql.lastIndexOf("CREATE FUNCTION") < sql.indexOf("CREATE TRIGGER"));
    }

    private static String snake(String s) { return s.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT); }
    private static String tipo(Field f, Column c) {
        if (f.getType() == Integer.class) return "INTEGER";
        if (f.getType() == Short.class) return "SMALLINT";
        if (f.getType() == Boolean.class) return "BOOLEAN";
        if (f.getType() == LocalDateTime.class) return "TIMESTAMP";
        if (f.getType() == byte[].class) return "BYTEA";
        if (f.getType() == BigDecimal.class) return "NUMERIC(" + c.precision() + "," + c.scale() + ")";
        return "VARCHAR(" + c.length() + ")";
    }
}
