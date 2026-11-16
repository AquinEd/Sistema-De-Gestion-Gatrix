package com.gatrix.sistemaGatrix.model.service;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.security.SesionManager;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named = "GATRIX_REGISTRO_IT", matches = "aislado")
@SpringBootTest(properties = {
        "spring.profiles.active=registro-it",
        "spring.datasource.url=" + RegistroAtencionPostgresIT.URL,
        "spring.datasource.username=registro_it",
        "spring.datasource.password=${GATRIX_REGISTRO_IT_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.mode=never",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=" +
                "com.gatrix.sistemaGatrix.model.service.RegistroAtencionPostgresIT$FalloDetalle"
})
public class RegistroAtencionPostgresIT {
    static final String URL = "jdbc:postgresql://127.0.0.1:55473/registro_7a3_it";

    // Solo el hilo del intento fallido altera el INSERT real. Conserva sus parámetros JDBC.
    public static class FalloDetalle implements StatementInspector {
        static final ThreadLocal<Runnable> antesDelInsert = new ThreadLocal<>();

        @Override public String inspect(String sql) {
            var comprobar = antesDelInsert.get();
            if (comprobar != null && sql.startsWith("insert into detalle_orden ")) {
                comprobar.run();
                return sql.replaceFirst("\\?", "(cast(? as numeric) / 0)");
            }
            return sql;
        }
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired AtencionService atencion;
    @MockitoBean SesionManager sesion;

    final String documento = Integer.toString(ThreadLocalRandom.current().nextInt(10000000, 100000000));
    final String placa = "ITR-" + ThreadLocalRandom.current().nextInt(100, 1000);
    final String marcaOrden = UUID.randomUUID().toString();
    final Set<Integer> ordenes = new HashSet<>();
    Integer cliente, vehiculo;
    int operario, servicio, intento;

    @BeforeEach void preparar() {
        jdbc.execute((ConnectionCallback<Void>) c -> {
            assertEquals(URL, c.getMetaData().getURL());
            return null;
        });
        assertEquals("registro_7a3_it", jdbc.queryForObject("select current_database()", String.class));
        assertEquals("registro_it", jdbc.queryForObject("select current_user", String.class));
        assertEquals(0, numero("select count(*) from cliente where nro_documento=?", documento));
        assertEquals(0, numero("select count(*) from vehiculo where upper(replace(placa,'-',''))=?", placa.replace("-", "")));
        var actor = jdbc.queryForMap("""
                select u.id_usuario, e.id_empleado from usuario u join empleado e using(id_empleado)
                where u.activo and e.activo and e.cargo='RECEPCIONISTA' order by u.id_usuario limit 1
                """);
        when(sesion.getUsuarioActual()).thenReturn(Usuario.builder().idUsuario((Integer) actor.get("id_usuario"))
                .empleado(Empleado.builder().idEmpleado((Integer) actor.get("id_empleado")).build()).build());
        operario = numero("select min(id_empleado) from empleado where activo and cargo='OPERARIO'");
        servicio = numero("select min(id_servicio) from servicio where activo and precio_base>0 and duracion_estimada_minutos>0");
    }

    int numero(String sql, Object... params) {
        return Objects.requireNonNull(jdbc.queryForObject(sql, Integer.class, params));
    }

    int guardar(Integer editar, String nombre) {
        var orden = atencion.guardarOrden(editar == null ? null : OrdenAtencion.builder().idOrden(editar).build(),
                nombre, TipoDocumento.DNI, documento, "999123456", null, placa, "Sintético", null, null, null,
                LocalDateTime.now().plusHours(1), null, Empleado.builder().idEmpleado(operario).build(),
                List.of(Servicio.builder().idServicio(servicio).build()), marcaOrden + nombre, ModoEstimacion.AUTOMATICA);
        recordar(orden.getIdOrden(), orden.getCliente().getIdCliente(), orden.getVehiculo().getIdVehiculo());
        return orden.getIdOrden();
    }

    void recordar(int id, int idCliente, int idVehiculo) {
        ordenes.add(id);
        cliente = idCliente;
        vehiculo = idVehiculo;
    }

    void fallar(Integer editar) {
        FalloDetalle.antesDelInsert.set(() -> {
            var cabecera = jdbc.queryForMap("""
                    select o.id_orden, c.id_cliente, v.id_vehiculo from orden_atencion o
                    join vehiculo v using(id_vehiculo) join cliente c on c.id_cliente=v.id_cliente
                    where o.id_cliente=c.id_cliente and c.nombre_razon='Cambio' and c.nro_documento=?
                    and v.placa=? and o.observaciones=?
                    """, documento, placa, marcaOrden + "Cambio");
            intento = (int) cabecera.get("id_orden");
            recordar(intento, (int) cabecera.get("id_cliente"), (int) cabecera.get("id_vehiculo"));
            assertEquals(0, numero("select count(*) from detalle_orden where id_orden=?", intento));
        });
        try {
            var error = assertThrows(RuntimeException.class, () -> guardar(editar, "Cambio"));
            Throwable causa = error;
            while (causa != null && !(causa instanceof SQLException)) causa = causa.getCause();
            assertEquals("22012", assertInstanceOf(SQLException.class, causa, error::toString).getSQLState());
        } finally {
            FalloDetalle.antesDelInsert.remove();
        }
    }

    @Test void altaCompletaRevierteYAdmiteReintento() {
        fallar(null);
        tx.executeWithoutResult(s -> {
            assertEquals(0, numero("select count(*) from cliente where nro_documento=?", documento));
            assertEquals(0, numero("select count(*) from vehiculo where placa=?", placa));
            comprobarAusencia(intento);
        });
        int id = guardar(null, "Reintento");
        tx.executeWithoutResult(s -> assertEquals(1, numero("""
                select count(*) from orden_atencion o join cliente c using(id_cliente)
                join vehiculo v on v.id_vehiculo=o.id_vehiculo and v.id_cliente=c.id_cliente
                join detalle_orden d using(id_orden) join servicio s using(id_servicio)
                where o.id_orden=? and c.nro_documento=? and v.placa=? and d.id_servicio=?
                and d.cantidad=1 and d.precio_aplicado=s.precio_base and o.total=d.precio_aplicado
                """, id, documento, placa, servicio)));
    }

    void comprobarAusencia(int id) {
        assertEquals(0, numero("select count(*) from orden_atencion where id_orden=?", id));
        assertEquals(0, numero("select count(*) from detalle_orden where id_orden=?", id));
    }

    List<?> ficha(int id) {
        return List.of(jdbc.queryForMap("select * from cliente where id_cliente=?", cliente),
                jdbc.queryForMap("select * from vehiculo where id_vehiculo=?", vehiculo),
                jdbc.queryForMap("select * from orden_atencion where id_orden=?", id),
                jdbc.queryForMap("select * from detalle_orden where id_orden=?", id));
    }

    @Test void nuevaOrdenFallidaConservaFichasYOrdenPrevia() {
        int previa = guardar(null, "Original");
        var original = tx.execute(s -> ficha(previa));
        fallar(null);
        tx.executeWithoutResult(s -> {
            comprobarAusencia(intento);
            assertEquals(original, ficha(previa));
        });
    }

    @Test void edicionFallidaRecuperaCabeceraYDetalleEliminado() {
        int previa = guardar(null, "Original");
        var original = tx.execute(s -> ficha(previa));
        fallar(previa);
        assertEquals(previa, intento);
        assertEquals(original, tx.execute(s -> ficha(previa)));
    }

    @AfterEach void limpiar() {
        if (cliente == null) return;
        tx.executeWithoutResult(s -> {
            for (int id : ordenes) {
                jdbc.update("delete from detalle_orden where id_orden=?", id);
                jdbc.update("delete from orden_atencion where id_orden=?", id);
            }
            jdbc.update("delete from vehiculo where id_vehiculo=? and placa=?", vehiculo, placa);
            jdbc.update("delete from cliente where id_cliente=? and nro_documento=?", cliente, documento);
        });
    }
}
