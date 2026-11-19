package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.security.*;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.*;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Aceptación sobre los SQL académicos SIN modificar. Nunca usa configuración dev.
 * Preparación y apagado: docs/tdd/regresion-integral-7f1/Invoke-Regresion.ps1.
 * Caracterización/integración; no constituye un RED de producción. */
@EnabledIfEnvironmentVariable(named = "GATRIX_REGRESION_IT", matches = "efimero")
@SpringBootTest(properties = {
        "spring.profiles.active=regresion-7f1", "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false",
        "spring.jpa.open-in-view=false", "logging.level.com.gatrix=INFO",
        "logging.level.org.hibernate.orm.jdbc.error=OFF"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RegresionIntegralPostgresIT {
    static final String URL = "jdbc:postgresql://127.0.0.1:55491/gatrix_regresion_7f1";
    static final String USER = "regresion_7f1";
    static final List<String> TABLES = List.of("cliente", "vehiculo", "empleado", "usuario", "servicio",
            "metodo_pago", "orden_atencion", "detalle_orden", "pago", "comprobante", "producto", "movimiento_inventario");

    static Connection connection() throws Exception {
        var c = DriverManager.getConnection(URL, USER, "");
        try (var s = c.createStatement(); var r = s.executeQuery("""
                select host(inet_server_addr()),inet_server_port(),current_database(),current_user,
                       current_setting('data_directory'),shobj_description(oid,'pg_database')
                from pg_database where datname=current_database()
                """)) {
            assertTrue(r.next());
            assertEquals("127.0.0.1", r.getString(1)); assertEquals(55491, r.getInt(2));
            assertEquals("gatrix_regresion_7f1", r.getString(3)); assertEquals(USER, r.getString(4));
            String expected = Objects.requireNonNull(System.getenv("GATRIX_7F1_DATA"), "Falta directorio efímero");
            Path directory = Path.of(expected).toRealPath();
            assertTrue(directory.startsWith(Path.of("target").toRealPath()));
            assertTrue(directory.getParent().getFileName().toString().startsWith("7f1-pg-"));
            assertEquals(directory, Path.of(r.getString(5)).toRealPath());
            assertEquals("sistemaGatrix 7F.1 efimero", r.getString(6));
        } catch (Throwable failure) { c.close(); throw failure; }
        return c;
    }

    @DynamicPropertySource static void isolated(DynamicPropertyRegistry p) throws Exception {
        // Identidad real antes de que Hibernate reciba el datasource.
        try (var ignored = connection()) { }
        p.add("spring.datasource.url", () -> URL);
        p.add("spring.datasource.username", () -> USER);
        p.add("spring.datasource.password", () -> "");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManagerFactory emf;
    @PersistenceContext EntityManager entityManager;
    @Autowired AuthService auth;
    @Autowired SesionManager session;
    @Autowired AccesoService access;
    @Autowired AtencionService attention;
    @Autowired ProductoService products;
    @Autowired PagoService payments;
    @Autowired ComprobanteService receipts;
    @Autowired ComprobanteExportacionService export;
    @Autowired TransactionTemplate tx;
    @TempDir Path files;

    @BeforeEach void login() { session.setUsuarioActual(auth.autenticar("admin", "admin1234")); }
    @AfterEach void logout() { session.cerrarSesion(); }

    int count(String sql, Object... args) { return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, args)); }
    void amount(String expected, String sql, Object... args) {
        assertEquals(0, new java.math.BigDecimal(expected).compareTo(jdbc.queryForObject(sql, java.math.BigDecimal.class, args)));
    }

    @Test @Order(1) void instalacionCompletaYHibernateValidate() {
        assertTrue(emf.isOpen());
        assertEquals("validate", emf.getProperties().get("hibernate.hbm2ddl.auto"));
        assertEquals(new TreeSet<>(TABLES), new TreeSet<>(jdbc.queryForList(
                "select tablename from pg_tables where schemaname='public'", String.class)));
        assertEquals(12, count("select count(*) from pg_constraint where connamespace='public'::regnamespace and contype='p'"));
        assertEquals(12, count("select count(*) from pg_constraint where connamespace='public'::regnamespace and contype='f'"));
        assertEquals(10, count("select count(*) from pg_constraint where connamespace='public'::regnamespace and contype='u'"));
        assertEquals(24, count("select count(*) from pg_constraint where connamespace='public'::regnamespace and contype='c'"));
        assertEquals(33, count("select count(*) from pg_indexes where schemaname='public'"));
        assertEquals(0, count("select count(*) from pg_constraint where conrelid='public.detalle_orden'::regclass and contype='f' and confdeltype='c'"));
        assertEquals(4, count("select count(*) from pg_proc where pronamespace='public'::regnamespace"));
        assertEquals(4, count("select count(*) from pg_trigger where not tgisinternal and tgrelid in (select oid from pg_class where relnamespace='public'::regnamespace)"));
        assertEquals(0, count("select count(*) from pg_constraint where connamespace='public'::regnamespace and not convalidated"));
        // Cada restricción e índice nombrados en el instalador deben existir realmente.
        try {
            String sql = Files.readString(Path.of("scripts/01_instalacion_desde_cero.sql"));
            var names = java.util.regex.Pattern.compile("CONSTRAINT (\\w+)").matcher(sql);
            while (names.find()) assertEquals(1, count("select count(*) from pg_constraint where connamespace='public'::regnamespace and conname=?", names.group(1)), names.group(1));
            var indexes = java.util.regex.Pattern.compile("CREATE (?:UNIQUE )?INDEX (\\w+)").matcher(sql);
            while (indexes.find()) assertEquals(1, count("select count(*) from pg_indexes where schemaname='public' and indexname=?", indexes.group(1)), indexes.group(1));
        } catch (IOException e) { fail(e); }
        assertEquals(0, count("select count(*) from pg_index where indrelid in (select oid from pg_class where relnamespace='public'::regnamespace) and not indisvalid"));
        assertEquals(4, count("select count(*) from information_schema.columns where table_schema='public' and table_name='orden_atencion' and column_name in ('fecha_hora_ingreso','fecha_hora_entrega_estimada','fecha_hora_finalizacion','fecha_hora_entrega_real')"));
        assertEquals(0, count("select count(*) from information_schema.columns where table_schema='public' and table_name='orden_atencion' and column_name='fecha_hora_entrega'"));
        assertEquals("bytea", jdbc.queryForObject("select data_type from information_schema.columns where table_schema='public' and table_name='comprobante' and column_name='instantanea'", String.class));
        assertEquals(4, count("select count(*) from servicio where activo and duracion_estimada_minutos>0"));
        assertEquals(5, count("select count(*) from metodo_pago"));
        assertEquals(1, count("select count(*) from usuario u join empleado e using(id_empleado) where u.activo and e.activo and e.cargo='ADMINISTRADOR'"));
        assertEquals(0, count("select count(*) from comprobante"));
        System.out.println("7F1 esquema real: 12 tablas, 12 PK, 12 FK, 10 UNIQUE, 24 CHECK, 33 índices, 4 funciones, 4 triggers; Hibernate validate");
    }

    static Map<String, List<String>> rows() throws Exception {
        var result = new LinkedHashMap<String,List<String>>();
        try (var c = connection(); var s = c.createStatement()) {
            for (String table : TABLES) {
                var values = new ArrayList<String>();
                try (var r = s.executeQuery("select row_to_json(t)::text from public." + table + " t order by 1")) {
                    while (r.next()) values.add(r.getString(1));
                }
                result.put(table, values);
            }
        }
        return result; // Solo memoria: nunca imprimir las filas ni sus hashes/contraseñas.
    }
    static void script(String name, String expectedState) throws Exception {
        try (var c = connection(); var s = c.createStatement()) {
            try {
                s.execute(Files.readString(Path.of("scripts", name)));
                assertNull(expectedState, "Se esperaba rechazo del script repetido");
            } catch (SQLException e) {
                assertEquals(expectedState, e.getSQLState(), "SQLSTATE inesperado (detalle sensible suprimido)");
                s.execute("rollback");
            }
        }
    }
    static void sameRows(Map<String,List<String>> before) throws Exception {
        var after = rows();
        for (String table : TABLES) assertTrue(before.get(table).equals(after.get(table)), "Cambió una fila en " + table);
    }

    @Test @Order(2) void repeticionSeguraYDatosDemoConsistentes() throws Exception {
        var before = rows(); script("01_instalacion_desde_cero.sql", "42P07"); sameRows(before);
        script("02_datos_prueba.sql", null);
        assertEquals(5, count("select count(*) from orden_atencion"));
        assertEquals(5, count("select count(*) from usuario"));
        assertEquals(5, count("select count(*) from servicio"));
        assertEquals(5, count("select count(*) from producto"));
        assertEquals(2, count("select count(*) from pago where estado_pago='CONFIRMADO'"));
        assertEquals(0, count("select count(*) from comprobante"));
        assertEquals(0, count("select count(*) from orden_atencion o where total<>(select coalesce(sum(subtotal),0) from detalle_orden d where d.id_orden=o.id_orden)"));
        assertEquals(0, count("select count(*) from pago p join orden_atencion o using(id_orden) where monto<>total or o.estado not in ('PAGADA','ENTREGADA')"));
        assertEquals(0, count("select count(*) from orden_atencion where (estado in ('FINALIZADA','PAGADA','ENTREGADA'))<>(fecha_hora_finalizacion is not null) or (estado='ENTREGADA')<>(fecha_hora_entrega_real is not null)"));
        assertEquals(0, count("select count(*) from producto p where stock<>(select sum(cantidad) from movimiento_inventario m where m.id_producto=p.id_producto and tipo='ENTRADA')"));
        before = rows(); script("02_datos_prueba.sql", "23505"); sameRows(before);
        before = rows(); script("01_instalacion_desde_cero.sql", "42P07"); sameRows(before);
    }

    record InvalidSql(String state, String sql) { @Override public String toString() { return state + ": " + sql; } }
    static Stream<InvalidSql> restrictions() {
        return Stream.of(
            new InvalidSql("23503", "insert into movimiento_inventario(id_producto,tipo,cantidad) values(-1,'ENTRADA',1)"),
            new InvalidSql("23505", "insert into metodo_pago(nombre) values('EFECTIVO')"),
            new InvalidSql("23505", "insert into metodo_pago(id_metodo,nombre) overriding system value values(1,'QA repetida')"),
            new InvalidSql("23505", "insert into producto(nombre,categoria) values('  demo producto uno  ','QA')"),
            new InvalidSql("23514", "update producto set stock=-1 where id_producto=1"),
            new InvalidSql("23514", "update producto set costo=-1 where id_producto=1"),
            new InvalidSql("23514", "update producto set minimo=-1 where id_producto=1"),
            new InvalidSql("23514", "update servicio set duracion_estimada_minutos=0 where id_servicio=1"),
            new InvalidSql("23514", "update detalle_orden set cantidad=0 where id_orden=1"),
            new InvalidSql("23514", "update orden_atencion set fecha_hora_entrega_estimada=fecha_hora_ingreso-interval '1 second' where id_orden=1"),
            new InvalidSql("23514", "update orden_atencion set fecha_hora_finalizacion=fecha_hora_ingreso-interval '1 second' where id_orden=1"),
            new InvalidSql("23514", "update orden_atencion set fecha_hora_entrega_real=fecha_hora_ingreso where id_orden=1"),
            new InvalidSql("23503", "delete from orden_atencion where id_orden=1"),
            new InvalidSql("P0001", "update orden_atencion set id_operario=1 where id_orden=1"),
            new InvalidSql("P0001", "update orden_atencion set id_recepcionista=4 where id_orden=1"),
            new InvalidSql("P0001", "insert into orden_atencion(id_cliente,id_vehiculo,id_recepcionista,id_operario,fecha_hora_ingreso) values(1,1,2,4,current_timestamp-interval '2 minutes')"),
            new InvalidSql("P0001", "insert into comprobante(id_pago,tipo,serie,numero,monto_total) select id_pago,'BOLETA','BI01',id_pago,monto+1 from pago limit 1"),
            new InvalidSql("P0001", "insert into comprobante(id_pago,tipo,serie,numero,monto_total) select p.id_pago,'FACTURA','FI01',p.id_pago,p.monto from pago p join orden_atencion o using(id_orden) join cliente c using(id_cliente) where c.tipo_documento='CE' limit 1")
        );
    }
    @ParameterizedTest(name="{index}: {0}") @MethodSource("restrictions") @Order(3)
    void restriccionesRealesRechazanSinCambiarFilas(InvalidSql invalid) throws Exception {
        var before = rows();
        try (var c = connection(); var s = c.createStatement()) {
            c.setAutoCommit(false);
            try {
                var e = assertThrows(SQLException.class, () -> s.execute(invalid.sql()));
                assertEquals(invalid.state(), e.getSQLState(), "SQLSTATE inesperado");
            } finally { c.rollback(); }
        }
        sameRows(before);
    }

    OrdenAtencion order(LocalDateTime entry) {
        return attention.guardarOrden(null, "QA Integral", TipoDocumento.DNI, "98000111", "999123456", null,
                "QAF-111", "Prueba", null, null, null, entry, null,
                Empleado.builder().idEmpleado(4).build(), List.of(Servicio.builder().idServicio(1).build()),
                "7F.1 sintética", ModoEstimacion.AUTOMATICA);
    }
    Pago paid() {
        var order = order(null); attention.finalizarOrden(order);
        return payments.registrarPago(order, MetodoPago.builder().idMetodo(1).build(), "QA-7F1");
    }

    @Test @Order(4) void cicloCompletoFechasEstimacionPagoYEntrega() {
        var future = order(LocalDateTime.now().plusDays(1).withNano(123456000));
        assertEquals(EstadoOrden.REGISTRADA, future.getEstado());
        assertEquals(future.getFechaHoraIngreso().plusMinutes(30), future.getFechaHoraEntregaEstimada());
        assertThrows(IllegalArgumentException.class, () -> attention.finalizarOrden(future));
        var order = order(null);
        assertEquals(EstadoOrden.EN_PROCESO, order.getEstado());
        attention.finalizarOrden(order);
        assertTrue(payments.listarOrdenesPendientesPago().stream().anyMatch(o -> o.getIdOrden().equals(order.getIdOrden())));
        var paid = payments.registrarPago(order, MetodoPago.builder().idMetodo(1).build(), null);
        assertEquals(0, paid.getMonto().compareTo(new java.math.BigDecimal("20.000")));
        assertTrue(payments.listarOrdenesPendientesPago().stream().noneMatch(o -> o.getIdOrden().equals(order.getIdOrden())));
        attention.entregarOrden(order);
        assertEquals("ENTREGADA", jdbc.queryForObject("select estado from orden_atencion where id_orden=?", String.class, order.getIdOrden()));
        assertEquals(1, count("select count(*) from orden_atencion where id_orden=? and fecha_hora_finalizacion>=fecha_hora_ingreso and fecha_hora_entrega_real>=fecha_hora_finalizacion", order.getIdOrden()));
        assertThrows(IllegalArgumentException.class, () -> attention.entregarOrden(order));
    }

    @Test @Order(4) void movimientosAperturaSaldoYCatalogoObsoleto() {
        var p = products.guardarProducto(Producto.builder().nombre("QA Stock").categoria("QA").stock(10).minimo(1).costo(java.math.BigDecimal.ONE).build());
        assertEquals(1, count("select count(*) from movimiento_inventario where id_producto=? and tipo='ENTRADA' and cantidad=10", p.getIdProducto()));
        products.registrarMovimiento(p, TipoMovimiento.SALIDA, 7, "QA");
        p.setNombre("QA Stock Editado"); products.guardarProducto(p);
        assertEquals(3, count("select stock from producto where id_producto=?", p.getIdProducto()));
        assertThrows(IllegalArgumentException.class, () -> products.registrarMovimiento(p, TipoMovimiento.SALIDA, 4, null));
        products.registrarMovimiento(p, TipoMovimiento.AJUSTE, 9, null);
        products.registrarMovimiento(p, TipoMovimiento.ENTRADA, 2, null);
        assertEquals(11, count("select stock from producto where id_producto=?", p.getIdProducto()));
        assertEquals(4, count("select count(*) from movimiento_inventario where id_producto=?", p.getIdProducto()));
    }

    @Test @Order(4) void pagoYEstadoReviertenTrasFlush() {
        var order = order(null); attention.finalizarOrden(order);
        var failure = new IllegalStateException("Fallo sintético tras flush");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            payments.registrarPago(order, MetodoPago.builder().idMetodo(1).build(), null);
            entityManager.flush(); // La comprobación JDBC comparte la transacción Spring.
            assertEquals(1, count("select count(*) from pago where id_orden=?", order.getIdOrden()));
            throw failure;
        })));
        assertEquals(0, count("select count(*) from pago where id_orden=?", order.getIdOrden()));
        assertEquals("FINALIZADA", jdbc.queryForObject("select estado from orden_atencion where id_orden=?", String.class, order.getIdOrden()));
        payments.registrarPago(order, MetodoPago.builder().idMetodo(1).build(), null);
    }

    @Test @Order(4) void byteaHistoricaWordYFalloPosteriorAlCommit() throws Exception {
        var p = paid();
        var preview = receipts.vistaPrevia(p.getIdPago(), TipoComprobante.BOLETA);
        assertFalse(preview.emitido()); assertEquals(0, count("select count(*) from comprobante where id_pago=?", p.getIdPago()));
        assertThrows(IOException.class, () -> export.exportar(p.getIdPago(), TipoComprobante.BOLETA, files.resolve("ausente/recibo.docx")));
        assertEquals(1, count("select count(*) from comprobante where id_pago=? and octet_length(instantanea)>0 and numero=id_pago", p.getIdPago()));
        var historical = receipts.emitirOConsultar(p.getIdPago(), TipoComprobante.BOLETA);
        jdbc.update("update cliente set nombre_razon='QA nombre posterior' where nro_documento='98000111'");
        assertEquals(historical, receipts.vistaPrevia(p.getIdPago(), TipoComprobante.BOLETA));
        var target = files.resolve("recibo.docx");
        assertEquals(historical, export.exportar(p.getIdPago(), TipoComprobante.BOLETA, target));
        try (var input = Files.newInputStream(target); var word = new XWPFDocument(input)) {
            assertTrue(word.getParagraphs().stream().anyMatch(par -> par.getText().contains(historical.serieNumero())));
            assertFalse(word.getAllPictures().isEmpty());
        }
        assertEquals(1, count("select count(*) from comprobante where id_pago=?", p.getIdPago()));
        assertThrows(IllegalArgumentException.class, () -> receipts.emitirOConsultar(p.getIdPago(), TipoComprobante.FACTURA));
    }

    @Test @Order(4) void autenticacionPermisosYRevocacionPersistida() {
        assertThrows(CredencialesInvalidasException.class, () -> auth.autenticar("admin", "incorrecta"));
        for (String name : List.of("admin", "demo.recepcion1", "demo.operario1")) {
            session.setUsuarioActual(auth.autenticar(name, name.equals("admin") ? "admin1234" : "demo1234"));
            var role = access.cargoVigente();
            assertDoesNotThrow(() -> attention.contarServiciosHoy());
            assertDoesNotThrow(() -> products.contarProductosBajoStock());
            if (role == Cargo.OPERARIO) assertThrows(AccesoDenegadoException.class, () -> payments.listarPagos());
            else assertDoesNotThrow(() -> payments.listarPagos());
            if (role == Cargo.RECEPCIONISTA) assertThrows(AccesoDenegadoException.class, () -> products.listarProductos());
            else assertDoesNotThrow(() -> products.listarProductos());
        }
        int id = session.getUsuarioActual().getIdUsuario();
        jdbc.update("update usuario set activo=false where id_usuario=?", id);
        try {
            assertThrows(SesionInvalidaException.class, () -> products.listarProductos());
            assertThrows(CuentaDeshabilitadaException.class, () -> auth.autenticar("demo.operario1", "demo1234"));
        } finally { jdbc.update("update usuario set activo=true where id_usuario=?", id); }
        session.cerrarSesion(); assertThrows(SesionInvalidaException.class, () -> access.cargoVigente());
    }

    @Test @Order(4) void dosEntregasSerializadasPorBloqueoReal() throws Exception {
        var p = paid(); var order = OrdenAtencion.builder().idOrden(p.getOrdenAtencion().getIdOrden()).build();
        var pid = new CompletableFuture<Integer>(); var result = new CompletableFuture<Throwable>();
        try (var pool = Executors.newSingleThreadExecutor()) {
            tx.executeWithoutResult(status -> {
                int holder = count("select pg_backend_pid()");
                attention.entregarOrden(order);
                pool.submit(() -> {
                    try {
                        tx.executeWithoutResult(other -> {
                            jdbc.execute("set local statement_timeout='12s'");
                            pid.complete(count("select pg_backend_pid()")); attention.entregarOrden(order);
                        }); result.complete(null);
                    } catch (Throwable e) { result.complete(e); }
                });
                int rival = pid.orTimeout(5, TimeUnit.SECONDS).join(); assertNotEquals(holder, rival);
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (!Boolean.TRUE.equals(jdbc.queryForObject("select ?=any(pg_blocking_pids(?))", Boolean.class, holder, rival))) {
                    assertTrue(System.nanoTime()<deadline, "No se observó bloqueo PostgreSQL");
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
                }
            });
            assertInstanceOf(IllegalArgumentException.class, result.get(15, TimeUnit.SECONDS));
        }
        assertEquals(1, count("select count(*) from orden_atencion where id_orden=? and estado='ENTREGADA' and fecha_hora_entrega_real>=fecha_hora_finalizacion", order.getIdOrden()));
    }

    @Test @Order(4) void triggerTotalInsertaActualizaMueveYBorraDetalles() {
        var a = order(null); var b = order(null);
        tx.executeWithoutResult(status -> {
            jdbc.update("insert into detalle_orden(id_orden,id_servicio,cantidad,precio_aplicado) values(?,2,2,5)", a.getIdOrden());
            amount("30", "select total from orden_atencion where id_orden=?", a.getIdOrden());
            jdbc.update("update detalle_orden set cantidad=3 where id_orden=? and id_servicio=2", a.getIdOrden());
            amount("35", "select total from orden_atencion where id_orden=?", a.getIdOrden());
            jdbc.update("update detalle_orden set id_orden=? where id_orden=? and id_servicio=2", b.getIdOrden(), a.getIdOrden());
            amount("20", "select total from orden_atencion where id_orden=?", a.getIdOrden());
            amount("35", "select total from orden_atencion where id_orden=?", b.getIdOrden());
            jdbc.update("delete from detalle_orden where id_orden=? and id_servicio=2", b.getIdOrden());
            amount("20", "select total from orden_atencion where id_orden=?", b.getIdOrden());
        });
    }

    /** El segundo backend debe esperar de verdad; la mera salida de dos hilos no basta. */
    Throwable concurrentWrite(Runnable first, Runnable second) throws Exception {
        var pid = new CompletableFuture<Integer>(); var result = new CompletableFuture<Throwable>();
        try (var pool = Executors.newSingleThreadExecutor()) {
            tx.executeWithoutResult(status -> {
                int holder = count("select pg_backend_pid()");
                first.run(); entityManager.flush();
                pool.submit(() -> {
                    try {
                        tx.executeWithoutResult(other -> {
                            jdbc.execute("set local statement_timeout='12s'");
                            pid.complete(count("select pg_backend_pid()")); second.run();
                        }); result.complete(null);
                    } catch (Throwable e) { result.complete(e); }
                });
                int rival = pid.orTimeout(5, TimeUnit.SECONDS).join(); assertNotEquals(holder, rival);
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (!Boolean.TRUE.equals(jdbc.queryForObject("select ?=any(pg_blocking_pids(?))", Boolean.class, holder, rival))) {
                    assertTrue(System.nanoTime()<deadline, "No se observó bloqueo PostgreSQL");
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
                }
            });
            return result.get(15, TimeUnit.SECONDS);
        }
    }

    @ParameterizedTest @ValueSource(strings={"pago", "comprobante"}) @Order(4)
    void unicidadConcurrenteDePagoYComprobante(String operation) throws Exception {
        if (operation.equals("pago")) {
            var order = order(null); attention.finalizarOrden(order);
            Runnable pay = () -> payments.registrarPago(order, MetodoPago.builder().idMetodo(1).build(), null);
            assertInstanceOf(org.springframework.dao.DataIntegrityViolationException.class, concurrentWrite(pay, pay));
            assertEquals(1, count("select count(*) from pago where id_orden=?", order.getIdOrden()));
            assertEquals("PAGADA", jdbc.queryForObject("select estado from orden_atencion where id_orden=?", String.class, order.getIdOrden()));
        } else {
            var p = paid();
            Runnable issue = () -> receipts.emitirOConsultar(p.getIdPago(), TipoComprobante.BOLETA);
            assertInstanceOf(org.springframework.dao.DataIntegrityViolationException.class, concurrentWrite(issue, issue));
            assertEquals(1, count("select count(*) from comprobante where id_pago=? and numero=id_pago and octet_length(instantanea)>0", p.getIdPago()));
            assertTrue(receipts.emitirOConsultar(p.getIdPago(), TipoComprobante.BOLETA).emitido());
        }
    }

    @Test @Order(4) void triggerTotalConcurrenteNoPierdeLaSumaConfirmada() throws Exception {
        var order = order(null);
        assertNull(concurrentWrite(
                () -> jdbc.update("insert into detalle_orden(id_orden,id_servicio,cantidad,precio_aplicado) values(?,2,1,5)", order.getIdOrden()),
                () -> jdbc.update("insert into detalle_orden(id_orden,id_servicio,cantidad,precio_aplicado) values(?,3,1,7)", order.getIdOrden())));
        amount("32", "select total from orden_atencion where id_orden=?", order.getIdOrden());
        amount("32", "select sum(subtotal) from detalle_orden where id_orden=?", order.getIdOrden());
    }
}
