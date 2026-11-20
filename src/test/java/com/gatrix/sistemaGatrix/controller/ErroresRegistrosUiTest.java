package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import javafx.scene.control.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionSystemException;

import java.sql.SQLException;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.fx;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FXML real, servicios simulados: no provoca desconexiones ni escribe en PostgreSQL. */
class ErroresRegistrosUiTest {
    @BeforeAll static void iniciar() throws Exception { FinanzasFiltrosTest.iniciar(); }

    @Test void abrirComprobanteNoExponeRutaNiMensajeInterno() throws Exception {
        fx(() -> { try (var v = new FinanzasFiltrosTest.Vista(); var dialogos = mockStatic(DialogManager.class)) {
            new javafx.scene.Scene(v.root);
            v.tabla().getSelectionModel().select(v.tabla().getItems().stream()
                    .filter(p -> p.getEstadoPago() == com.gatrix.sistemaGatrix.model.entity.EstadoPago.CONFIRMADO).findFirst().orElseThrow());
            dialogos.when(() -> DialogManager.show(anyString(), any())).thenThrow(
                    new RuntimeException("No se pudo abrir /views/dialogos/boleta-interna.fxml jdbc:postgresql://privado"));
            var controller = v.context.getBean(com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.class);
            var campo = controller.getClass().getDeclaredField("alertManager"); campo.setAccessible(true);
            FxWriteAuditTest.invocar(controller, "generarBoleta");
            verify((com.gatrix.sistemaGatrix.util.alert.AlertManager) campo.get(controller)).error(any(), eq("No se pudo abrir el comprobante"), argThat(m ->
                    !m.contains("/views/") && !m.contains("jdbc:") && !m.contains("Detalle:")));
        }});
    }

    @Test void cambiarEstadoNoExponeJdbcNiStackTrace() throws Exception {
        fx(() -> { try (var v = new EmpleadosFiltrosTest.Vista()) {
            when(v.alerts.confirmar(any(), anyString(), anyString())).thenReturn(true);
            doThrow(new DataIntegrityViolationException("ERROR tabla usuario clave_hash=secreto\n at org.postgresql.Driver",
                    new SQLException("valor privado", "23505"))).when(v.service).cambiarEstado(anyInt());
            var metodo = v.controller.getClass().getDeclaredMethod("cambiarEstado", v.datos.getFirst().getClass());
            metodo.setAccessible(true); metodo.invoke(v.controller, v.datos.getFirst());
            verify(v.alerts).error(any(), anyString(), argThat(m -> m.contains("Ya existe")
                    && !m.contains("usuario") && !m.contains("secreto") && !m.contains("postgresql")));
        }});
    }

    @Test void cambiarEstadoInciertoNoSeRepiteHastaUnaLecturaConfirmada() throws Exception {
        fx(() -> { try (var v = new EmpleadosFiltrosTest.Vista()) {
            when(v.alerts.confirmar(any(), anyString(), anyString())).thenReturn(true);
            doThrow(new TransactionSystemException("commit incierto sintético")).when(v.service).cambiarEstado(anyInt());
            var metodo = v.controller.getClass().getDeclaredMethod("cambiarEstado", v.datos.getFirst().getClass());
            metodo.setAccessible(true);
            metodo.invoke(v.controller, v.datos.getFirst()); metodo.invoke(v.controller, v.datos.getFirst());
            verify(v.service, times(1)).cambiarEstado(anyInt());
            when(v.service.listarEmpleados()).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("fallo de lectura sintético"));
            v.controller.actualizar(); FxTestSupport.await(v.controller);
            metodo.invoke(v.controller, v.datos.getFirst()); verify(v.service, times(1)).cambiarEstado(anyInt());
            doReturn(v.datos).when(v.service).listarEmpleados();
            v.controller.actualizar(); FxTestSupport.await(v.controller);
            doNothing().when(v.service).cambiarEstado(anyInt());
            metodo.invoke(v.controller, v.datos.getFirst());
            verify(v.service, times(2)).cambiarEstado(anyInt());
        }});
    }

    @ParameterizedTest @ValueSource(strings={"producto-form","movimiento-inventario","atencion-form","empleado-form","pago-form"})
    void resultadoInciertoImpideSegundoEnvio(String formulario) throws Exception {
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos); f.configurar(null); f.completar(); f.stage.show();
            f.fallo(new TransactionSystemException("Desconexión durante commit sintético"));
            f.guardar(); assertTrue(f.error().contains("Verifica"));
            f.guardar(); f.unaEscritura(); assertTrue(f.stage.isShowing());
        }});
    }

    @ParameterizedTest @ValueSource(strings={"producto-form","movimiento-inventario","atencion-form","empleado-form","pago-form"})
    void uniqueConservaDatosYPermiteCorreccionExplicita(String formulario) throws Exception {
        fx(() -> { try (var f = new GuardadoFormularioTest.Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos); f.configurar(null); f.completar(); f.stage.show(); var antes = f.textos();
            f.fallo(new DataIntegrityViolationException("tabla privada valor privado", new SQLException("SQL privado", "23505")));
            f.guardar(); assertTrue(f.stage.isShowing()); assertEquals(antes, f.textos());
            assertFalse(f.error().contains("privad"));
            f.fallo(null); f.guardar(); assertEquals(2, f.escrituras()); assertFalse(f.stage.isShowing());
        }});
    }

    @Test void conexionDeLecturaTieneMensajeDistintoDeValidacion() throws Exception {
        fx(() -> { try (var v = new FinanzasFiltrosTest.Vista()) {
            var controller = v.context.getBean(com.gatrix.sistemaGatrix.controller.modulos.FinanzasController.class);
            var campo = controller.getClass().getDeclaredField("alertManager"); campo.setAccessible(true);
            doThrow(new org.springframework.dao.DataAccessResourceFailureException("jdbc:postgresql://privado",
                    new SQLException("password=privada", "08006"))).when(v.service).listarPagos();
            controller.actualizar(); FxTestSupport.await(controller);
            verify((com.gatrix.sistemaGatrix.util.alert.AlertManager)campo.get(controller)).error(any(), anyString(),
                    argThat(m -> m.contains("base de datos") && !m.contains("jdbc:") && !m.contains("privada")));
        }});
    }

    @Test void representacionDeUsuarioNoIncluyeHash() {
        String hash = "$2a$10$hashSinteticoParaPrueba";
        assertFalse(Usuario.builder().nombreUsuario("prueba").claveHash(hash).build().toString().contains(hash));
    }
}
