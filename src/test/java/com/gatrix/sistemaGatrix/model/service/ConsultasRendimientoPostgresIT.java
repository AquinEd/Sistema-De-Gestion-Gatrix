package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.presentation.AtencionPresentacion.*;
import com.gatrix.sistemaGatrix.config.ValidationConfig;
import com.gatrix.sistemaGatrix.controller.AlmacenAvisos;
import com.gatrix.sistemaGatrix.controller.formularios.ProductoFormController;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.repository.ProductoRepository;
import com.gatrix.sistemaGatrix.security.*;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import jakarta.persistence.EntityManagerFactory;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.*;
import java.sql.DriverManager;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mockStatic;

/** SQL REAL y entidades reales. Solo se simula la confirmación modal JavaFX.
 * Nunca lee DB_URL ni application-dev.properties. Ver README de 7E.1 antes de habilitar. */
@EnabledIfEnvironmentVariable(named = "GATRIX_CONSULTAS_IT", matches = "efimero")
@SpringBootTest(classes = ConsultasRendimientoPostgresIT.Config.class, properties = {
        "spring.profiles.active=consultas-7e1", "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.open-in-view=false",
        "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.properties.hibernate.cache.use_second_level_cache=false",
        "spring.jpa.properties.hibernate.cache.use_query_cache=false",
        "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true",
        "logging.level.org.hibernate.stat=OFF", "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=OFF"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConsultasRendimientoPostgresIT {
    private static final String URL = "jdbc:postgresql://127.0.0.1:55481/gatrix_consultas_7e1";
    private static final String ESQUEMA = "medicion_" + UUID.randomUUID().toString().replace("-", "");
    private static final List<String> SQL = Collections.synchronizedList(new ArrayList<>());

    public static class Captura implements StatementInspector {
        @Override public String inspect(String sql) { SQL.add(sql); return sql; }
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("consultas-7e1")
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = Producto.class)
    @EnableJpaRepositories(basePackageClasses = ProductoRepository.class)
    @Import({ProductoService.class, PagoService.class, EmpleadoGestionService.class, AtencionService.class,
            AccesoService.class, SesionManager.class, NotificacionesService.class, ValidationConfig.class,
            FormValidationSessionFactory.class, ProductoFormController.class,
            com.gatrix.sistemaGatrix.util.concurrent.FxExecutor.class})
    static class Config {
        @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
        @Bean java.time.Clock clock() { return java.time.Clock.fixed(java.time.Instant.parse("2026-11-18T15:00:00Z"), java.time.ZoneId.of("America/Lima")); }
    }

    @DynamicPropertySource
    static void entorno(DynamicPropertyRegistry propiedades) throws Exception {
        // La comprobación se ejecuta ANTES de entregar un datasource a Hibernate.
        try (var conexion = DriverManager.getConnection(URL, "consultas_7e1", "");
             var sentencia = conexion.createStatement();
             var rs = sentencia.executeQuery("select current_database(), current_user, "
                     + "shobj_description(oid, 'pg_database') from pg_database where datname=current_database()")) {
            assertTrue(rs.next());
            assertEquals("gatrix_consultas_7e1", rs.getString(1));
            assertEquals("consultas_7e1", rs.getString(2));
            assertEquals("sistemaGatrix 7E.1 efimero", rs.getString(3), "Falta marcador del clúster de pruebas");
            try (var ddl = conexion.createStatement()) { ddl.execute("create schema " + ESQUEMA); }
        }
        propiedades.add("spring.datasource.url", () -> URL + "?currentSchema=" + ESQUEMA);
        propiedades.add("spring.datasource.username", () -> "consultas_7e1");
        propiedades.add("spring.datasource.password", () -> "");
        propiedades.add("spring.jpa.properties.hibernate.default_schema", () -> ESQUEMA);
        propiedades.add("spring.jpa.properties.hibernate.session_factory.statement_inspector", () -> Captura.class.getName());
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManagerFactory emf;
    @Autowired ProductoService productos;
    @Autowired ProductoRepository productoRepo;
    @Autowired PagoService pagos;
    @Autowired EmpleadoGestionService empleados;
    @Autowired AtencionService atencion;
    @Autowired NotificacionesService notificaciones;
    @Autowired SesionManager sesion;
    @Autowired ApplicationContext contexto;

    @BeforeAll void iniciarFx() throws Exception {
        var inicio = new CountDownLatch(1);
        Runnable arrancar = () -> { Platform.setImplicitExit(false); inicio.countDown(); };
        try { Platform.startup(arrancar); } catch (IllegalStateException e) { Platform.runLater(arrancar); }
        assertTrue(inicio.await(20, TimeUnit.SECONDS));
    }

    private void datos(int n) {
        // Solo tablas del esquema aleatorio recién creado por esta clase, jamás public.
        jdbc.execute("truncate table " + ESQUEMA + ".empleado, " + ESQUEMA + ".producto, "
                + ESQUEMA + ".cliente, " + ESQUEMA + ".servicio, " + ESQUEMA + ".metodo_pago restart identity cascade");
        jdbc.update("insert into empleado(dni,nombres,apellidos,cargo,activo) "
                + "select lpad(i::text,8,'0'),'Nombre '||i,lpad(i::text,6,'0'),"
                + "case when i=1 then 'ADMINISTRADOR' else 'OPERARIO' end,true from generate_series(1,?) i", n);
        jdbc.update("insert into usuario(id_empleado,nombre_usuario,clave_hash,activo,fecha_creacion) "
                + "select i,'usuario'||i,'hash-sintetico',true,timestamp '2026-11-18 08:00:00' from generate_series(1,?) i", n / 2);
        jdbc.update("insert into producto(nombre,categoria,stock,minimo,costo,proveedor) "
                + "select 'Producto '||lpad(i::text,6,'0'),'Categoria '||(i%4),10,1,5,'Proveedor' from generate_series(1,?) i", n);
        // Cubre normalización Java de espacios ASCII y strip Unicode en el formulario.
        jdbc.update("update producto set nombre=? where id_producto=1", "\u2003Producto  000001\u2003");
        jdbc.update("insert into cliente(nombre_razon,tipo_documento,nro_documento,telefono) "
                + "select 'Cliente '||i,'DNI',lpad(i::text,8,'0'),'999999999' from generate_series(1,?) i", n);
        jdbc.update("insert into vehiculo(id_cliente,placa,marca) select i,'P'||i,'Marca' from generate_series(1,?) i", n);
        jdbc.update("insert into servicio(nombre,precio_base,duracion_estimada_minutos,activo) "
                + "select 'Servicio '||i,10,15,true from generate_series(1,3) i");
        jdbc.execute("insert into metodo_pago(nombre) values ('Efectivo')");
        jdbc.update("insert into orden_atencion(id_cliente,id_vehiculo,id_recepcionista,id_operario,fecha_hora_ingreso,estado,total) "
                + "select i,i,1,2,timestamp '2026-11-18 08:00:00'+i*interval '1 minute',"
                + "case when i%2=0 then 'FINALIZADA' else 'REGISTRADA' end,30 from generate_series(1,?) i", n);
        jdbc.update("insert into detalle_orden(id_orden,id_servicio,cantidad,precio_aplicado) "
                + "select i,s,1,10 from generate_series(1,?) i cross join generate_series(1,3) s", n);
        jdbc.update("insert into pago(id_orden,id_metodo,fecha_hora,monto,estado_pago) "
                + "select i,1,timestamp '2026-11-18 10:00:00',30,case when i%8=0 then 'CONFIRMADO' else 'PENDIENTE' end "
                + "from generate_series(4,?,4) i", n);
        sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
    }

    record Medida<T>(T valor, long consultas, long entidades, long nanos, List<String> sql) {}

    private <T> Medida<T> medir(String nombre, int n, Supplier<T> operacion) throws Exception {
        var estadisticas = emf.unwrap(SessionFactoryImplementor.class).getStatistics();
        estadisticas.clear(); SQL.clear();
        long inicio = System.nanoTime();
        T valor = operacion.get();
        var medida = new Medida<>(valor, estadisticas.getPrepareStatementCount(),
                estadisticas.getEntityLoadCount(), System.nanoTime() - inicio, List.copyOf(SQL));
        Path directorio = Path.of(System.getProperty("gatrix.medicion.directorio", "target/consultas-7e1"));
        Files.createDirectories(directorio);
        var repeticiones = medida.sql().stream().collect(Collectors.groupingBy(s -> s, LinkedHashMap::new, Collectors.counting()));
        String tiempos = Arrays.stream(estadisticas.getQueries()).sorted().map(consulta -> {
            var datos = estadisticas.getQueryStatistics(consulta);
            return "ejecuciones=" + datos.getExecutionCount() + "; totalMs=" + datos.getExecutionTotalTime()
                    + "; minMs=" + datos.getExecutionMinTime() + "; maxMs=" + datos.getExecutionMaxTime()
                    + "; consulta=" + consulta;
        }).collect(Collectors.joining("\n"));
        String detalle = "operacion=" + nombre + "\nvolumen=" + n + "\nconsultas=" + medida.consultas()
                + "\nentidades=" + medida.entidades() + "\ntiempoOperacionNs=" + medida.nanos()
                + "\nSQL (multiplicidad; parámetros no registrados):\n"
                + repeticiones.entrySet().stream().map(e -> e.getValue() + " x " + e.getKey()).collect(Collectors.joining("\n"))
                + "\nTiempos Hibernate QueryStatistics (ms; incluyen materialización ORM, no tiempo exclusivo del servidor):\n" + tiempos + "\n";
        Files.writeString(directorio.resolve(n + "-" + nombre + ".txt"), detalle);
        System.out.printf("7E1 %-22s N=%d SQL=%d entidades=%d%n", nombre, n, medida.consultas(), medida.entidades());
        return medida;
    }

    @ParameterizedTest @ValueSource(ints = {20, 200})
    void presupuestosSqlYResultadosConVolumenCreciente(int n) throws Exception {
        datos(n);
        var pendientes = medir("pendientes-pago", n, pagos::listarOrdenesPendientesPago);
        var personal = medir("empleados", n, empleados::listarEmpleados);
        var ultimas = medir("ultimas-atenciones", n, () -> empleados.ultimasAtenciones(2));
        var ingresos = medir("total-ingresos", n, pagos::totalIngresos);
        var nombre = medir("duplicado-repositorio", n, () -> productoRepo.existeNombreNormalizado("producto 000002"));
        var excluido = medir("duplicado-excluyendo", n, () -> productoRepo.existeNombreNormalizadoExcluyendo("producto 000002", 2));
        var listado = medir("productos", n, productos::listarProductos);
        var pagina = medir("atencion-pagina", n, () -> atencion.consultar(new Filtro(Periodo.HOY,"",null,null), false,0,10));
        var siguiente = medir("atencion-siguiente", n, () -> atencion.consultar(new Filtro(Periodo.HOY,"",null,null), false,1,10));
        var filtro = medir("atencion-filtros", n, () -> atencion.consultar(new Filtro(Periodo.HOY,"Cliente",EstadoOrden.FINALIZADA,1), false,0,10));
        var listaPagos = medir("pagos", n, pagos::listarPagos);
        var avisos = medir("notificaciones", n, notificaciones::consultar);
        var dashboard = medir("dashboard", n, () -> List.of(atencion.contarServiciosHoy(), atencion.contarOrdenesProgramadasHoy(),
                productos.contarProductosBajoStock(), pagos.totalIngresosHoy()));
        // Mismo formulario FXML, confirmación modal simulada; repositorios, autorización y SQL reales.
        var vista = medir("abrir-producto", n, () -> fx(() -> {
            var loader = new FXMLLoader(getClass().getResource("/views/formularios/producto-form.fxml"));
            loader.setControllerFactory(contexto::getBean); loader.load();
            com.gatrix.sistemaGatrix.controller.FxTestSupport.await(loader.getController()); return loader;
        }));
        var duplicado = medir("duplicado-formulario", n, () -> fx(() -> {
            var loader = vista.valor();
            var controller = (ProductoFormController) loader.getController();
            var stage = new Stage(); controller.setDialogStage(stage); controller.configure(null, null);
            ((TextField)loader.getNamespace().get("nombre")).setText(" producto   000001 ");
            ((ComboBox<String>)loader.getNamespace().get("categoria")).setValue("Químicos");
            for (var campo : List.of("stock", "minimo", "costo")) ((TextField)loader.getNamespace().get(campo)).setText("0");
            try (var modales = mockStatic(AlmacenAvisos.class)) {
                modales.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
                var guardar = ProductoFormController.class.getDeclaredMethod("guardar"); guardar.setAccessible(true); guardar.invoke(controller);
                com.gatrix.sistemaGatrix.controller.FxTestSupport.await(controller);
                String error = ((Label)loader.getNamespace().get("error")).getText();
                // Cerrar también una ventana nunca mostrada libera la sesión de validación explícitamente.
                stage.fireEvent(new javafx.stage.WindowEvent(stage, javafx.stage.WindowEvent.WINDOW_HIDDEN));
                return error;
            } finally { stage.close(); }
        }));
        assertAll(
                () -> assertEquals(java.util.stream.IntStream.rangeClosed(1,n).filter(i -> i%2==0 && i%4!=0)
                        .boxed().sorted(Comparator.reverseOrder()).toList(), pendientes.valor().stream().map(OrdenAtencion::getIdOrden).toList()),
                () -> assertTrue(pendientes.valor().stream().allMatch(o -> o.getDetalles().size()==3 && o.getCliente().getNombreRazon()!=null)),
                () -> assertEquals(n, personal.valor().size()),
                () -> assertEquals(n/2, personal.valor().stream().filter(EmpleadoGestionService.EmpleadoVista::tieneCuenta).count()),
                () -> assertEquals(java.util.stream.IntStream.rangeClosed(1,n).boxed().toList(),
                        personal.valor().stream().map(EmpleadoGestionService.EmpleadoVista::idEmpleado).toList()),
                () -> assertEquals("usuario1", personal.valor().getFirst().nombreUsuario()),
                () -> assertFalse(personal.valor().getLast().usuarioActivo()),
                () -> assertNull(personal.valor().getLast().ultimoAcceso()),
                () -> assertEquals(List.of(n,n-1,n-2), ultimas.valor().stream().map(EmpleadoGestionService.AtencionVista::idOrden).toList()),
                () -> assertEquals(0, ingresos.valor().compareTo(java.math.BigDecimal.valueOf((n/8)*30L))),
                () -> assertTrue(nombre.valor()), () -> assertFalse(excluido.valor()),
                () -> assertEquals(n, listado.valor().size()),
                () -> assertEquals(5, pagina.consultas()), () -> assertEquals(5, siguiente.consultas()),
                () -> assertEquals(5, filtro.consultas()),
                () -> assertEquals(n, pagina.valor().pagina().total()),
                () -> assertEquals(List.of(n,n-1,n-2,n-3,n-4,n-5,n-6,n-7,n-8,n-9), pagina.valor().pagina().filas().stream().map(OrdenAtencion::getIdOrden).toList()),
                () -> assertEquals(n-10, siguiente.valor().pagina().filas().getFirst().getIdOrden()),
                () -> assertEquals(n/2, filtro.valor().pagina().total()),
                () -> assertEquals(3, pagina.valor().pagina().filas().getFirst().getDetalles().size()),
                () -> assertEquals(2, listaPagos.consultas()), () -> assertEquals(n/4, listaPagos.valor().size()),
                () -> assertEquals(3, avisos.consultas()), () -> assertEquals(2, avisos.entidades()),
                () -> assertEquals(8, dashboard.consultas()), () -> assertEquals(8, dashboard.entidades()),
                () -> assertEquals("Ya existe un producto con ese nombre.", duplicado.valor()),
                () -> assertEquals(2, pendientes.consultas(), "Una autorización + una selección, sin consulta por orden"),
                () -> assertEquals(2, personal.consultas(), "Una autorización + una proyección, sin N+1 EAGER"),
                () -> assertEquals(2, personal.entidades(), "Solo usuario y empleado de autorización"),
                () -> assertEquals(2, ultimas.consultas()),
                () -> assertTrue(ultimas.entidades() <= 8, "Como máximo tres órdenes y tres clientes más autorización"),
                () -> assertEquals(2, ingresos.consultas()), () -> assertEquals(2, ingresos.entidades()),
                () -> assertEquals(2, vista.entidades(), "Categorías sin hidratar productos"),
                () -> assertEquals(2, duplicado.entidades(), "Nombres sin hidratar productos")
        );
    }

    @Test void vaciosExclusionYPermisosVigentes() throws Exception {
        datos(20);
        assertTrue(productos.existeNombreParaFormulario(" producto 000001 ", null));
        assertFalse(productos.existeNombreParaFormulario(" producto 000001 ", 1));
        assertFalse(productos.existeNombreParaFormulario("nombre inexistente", null));
        assertTrue(empleados.ultimasAtenciones(null).isEmpty());
        assertTrue(empleados.ultimasAtenciones(9999).isEmpty());
        jdbc.update("update usuario set activo=false where id_usuario=2");
        jdbc.update("update empleado set activo=false where id_empleado=2");
        var inactivo = empleados.listarEmpleados().get(1);
        assertFalse(inactivo.activo()); assertFalse(inactivo.usuarioActivo());
        assertEquals("usuario2", inactivo.nombreUsuario());
        jdbc.execute("delete from pago");
        assertEquals(0, pagos.totalIngresos().signum());
        jdbc.execute("update orden_atencion set estado='REGISTRADA'");
        assertTrue(pagos.listarOrdenesPendientesPago().isEmpty());
        jdbc.execute("update empleado set cargo='RECEPCIONISTA' where id_empleado=1");
        var sinAlmacen = medir("recepcionista-sin-almacen",20,
                () -> assertThrows(AccesoDenegadoException.class, () -> productos.existeNombreParaFormulario("Producto",null)));
        assertEquals(1,sinAlmacen.consultas()); assertEquals(2,sinAlmacen.entidades());
        assertThrows(AccesoDenegadoException.class, productos::listarCategoriasParaFormulario);
        assertThrows(AccesoDenegadoException.class, empleados::listarEmpleados);
        assertThrows(AccesoDenegadoException.class, () -> empleados.ultimasAtenciones(2));
        jdbc.execute("update empleado set cargo='OPERARIO' where id_empleado=1");
        var sinFinanzas = medir("operario-sin-finanzas",20,
                () -> assertThrows(AccesoDenegadoException.class, pagos::listarOrdenesPendientesPago));
        assertEquals(1,sinFinanzas.consultas()); assertEquals(2,sinFinanzas.entidades());
        assertThrows(AccesoDenegadoException.class, pagos::totalIngresos);
        jdbc.execute("update usuario set activo=false where id_usuario=1");
        assertThrows(SesionInvalidaException.class, productos::listarCategoriasParaFormulario);
    }

    private static <T> T fx(Callable<T> operacion) {
        var tarea = new FutureTask<>(operacion); Platform.runLater(tarea);
        try { return tarea.get(30, TimeUnit.SECONDS); } catch (Exception e) { throw new AssertionError(e); }
    }
}
