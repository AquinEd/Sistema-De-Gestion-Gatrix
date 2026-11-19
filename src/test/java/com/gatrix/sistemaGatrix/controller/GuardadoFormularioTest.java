package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.atencion.calculation.ModoEstimacion;
import com.gatrix.sistemaGatrix.config.ValidationConfig;
import com.gatrix.sistemaGatrix.controller.formularios.*;
import com.gatrix.sistemaGatrix.model.entity.*;
import com.gatrix.sistemaGatrix.model.service.*;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import com.gatrix.sistemaGatrix.util.dialog.*;
import com.gatrix.sistemaGatrix.util.validation.*;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.*;
import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** FXML real y fábrica Spring; escrituras simuladas, sin datasource. */
class GuardadoFormularioTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void autorizacionEnvueltaEnErrorDeServicioSeDelegaPrimero(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class);
                       var navegador = mockStatic(com.gatrix.sistemaGatrix.util.navigation.Navigator.class)) {
            f.confirmar(avisos);
            var fallo = new IllegalArgumentException("Envoltura sintética",
                    new com.gatrix.sistemaGatrix.security.SesionInvalidaException("Sesión sintética"));
            navegador.when(() -> com.gatrix.sistemaGatrix.util.navigation.Navigator.tratarAutorizacion(fallo)).thenReturn(true);
            f.configurar(() -> fail("No debe refrescar")); f.completar(); f.fallo(fallo);
            f.stage.show(); f.guardar(); f.unaEscritura();
            navegador.verify(() -> com.gatrix.sistemaGatrix.util.navigation.Navigator.tratarAutorizacion(fallo));
            verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
            verify(f.alertas, never()).error(any(), anyString(), anyString());
            avisos.verify(() -> AlmacenAvisos.advertencia(any(), anyString(), anyString()), never());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"a", "á"})
    void empleadoBloqueaClaveSobreLimiteRealDelEncoder(String caracter) throws Exception {
        fx(() -> { try (var f = new Fixture("empleado-form")) {
            f.configurar(null); f.completar();
            ((CheckBox) f.loader.getNamespace().get("asociarCuenta")).setSelected(true);
            f.texto("nombreUsuario", "ana.perez");
            f.texto("clave", caracter.repeat(caracter.equals("a") ? 73 : 37));
            f.stage.show(); f.guardar(); f.ceroEscrituras(); assertTrue(f.stage.isShowing());
            verify(f.alertas).advertencia(eq(f.stage), anyString(), contains("72 bytes"));
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"a", "á"})
    void empleadoAdmiteClaveEnLimiteDelEncoder(String caracter) throws Exception {
        fx(() -> { try (var f = new Fixture("empleado-form")) {
            f.configurar(null); f.completar();
            ((CheckBox) f.loader.getNamespace().get("asociarCuenta")).setSelected(true);
            f.texto("nombreUsuario", "ana.perez");
            f.texto("clave", caracter.repeat(caracter.equals("a") ? 72 : 36));
            f.stage.show(); f.guardar(); f.unaEscritura(); assertFalse(f.stage.isShowing());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void autorizacionEnCallbackSeDelegaSinFalsoErrorDeEscritura(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class);
                       var navegador = mockStatic(com.gatrix.sistemaGatrix.util.navigation.Navigator.class)) {
            f.confirmar(avisos);
            var fallo = new RuntimeException(new com.gatrix.sistemaGatrix.security.SesionInvalidaException("Sesión sintética"));
            navegador.when(() -> com.gatrix.sistemaGatrix.util.navigation.Navigator.tratarAutorizacion(fallo)).thenReturn(true);
            f.configurar(() -> { throw fallo; });
            f.completar(); f.stage.show(); f.guardar(); f.guardar();
            f.unaEscritura(); assertFalse(f.stage.isShowing());
            navegador.verify(() -> com.gatrix.sistemaGatrix.util.navigation.Navigator.tratarAutorizacion(fallo));
            verify(f.alertas, never()).advertencia(any(), anyString(), anyString());
            verify(f.alertas, never()).error(any(), anyString(), anyString());
            avisos.verify(() -> AlmacenAvisos.advertencia(any(), anyString(), anyString()), never());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    @EnabledIfSystemProperty(named = "gatrix.testJar", matches = ".+")
    void formulariosYCssAbrenDesdeJarConFabricaSpring(String formulario) throws Exception {
        String base = "jar:" + java.nio.file.Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath().toUri()
                + "!/BOOT-INF/classes/";
        fx(() -> { try (var f = new Fixture(formulario, java.net.URI.create(base + "views/formularios/" + formulario + ".fxml").toURL())) {
            f.configurar(null);
            f.stage.getScene().getStylesheets().setAll(base + "css/general.css", base + "css/modules.css", base + "css/forms.css");
            for (String css : f.stage.getScene().getStylesheets()) {
                try (var stream = java.net.URI.create(css).toURL().openStream()) { assertTrue(stream.read() >= 0); }
            }
            f.stage.show(); f.stage.getScene().getRoot().applyCss();
            f.stage.close(); f.ceroEscrituras();
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void avisoPostGuardadoPermiteCerrarSinDescarteNiReentrada(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos);
            f.configurar(() -> { throw new RuntimeException("Refresco sintético"); });
            var duranteAviso = (org.mockito.stubbing.Answer<Object>) inv -> {
                f.guardar();
                f.stage.fireEvent(new WindowEvent(f.stage, WindowEvent.WINDOW_CLOSE_REQUEST));
                return null;
            };
            doAnswer(duranteAviso).when(f.alertas).advertencia(any(), anyString(), anyString());
            avisos.when(() -> AlmacenAvisos.advertencia(any(), anyString(), anyString())).thenAnswer(duranteAviso);
            f.completar(); f.stage.show(); f.guardar();
            f.unaEscritura(); assertFalse(f.stage.isShowing());
            verify(f.alertas, never()).confirmar(any(), eq("Descartar cambios"), anyString());
            avisos.verify(() -> AlmacenAvisos.confirmar(any(), eq("Descartar cambios"), anyString()), never());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"cliente", "vehiculo", "correo", "modelo", "color", "tipoVehiculo", "observaciones"})
    void atencionRechazaLongitudLocalAntesDeInvocarServicio(String campo) throws Exception {
        fx(() -> { try (var f = new Fixture("atencion-form")) {
            f.configurar(null);
            int maximo = switch (campo) { case "cliente" -> 150; case "vehiculo", "modelo" -> 50;
                case "correo" -> 100; case "observaciones" -> 250; default -> 30; };
            // Simula un dato fuera de contrato, independiente de los filtros de edición nuevos.
            if (f.loader.getNamespace().get(campo) instanceof TextField texto) texto.setTextFormatter(null);
            f.texto(campo, "x".repeat(maximo + 1));
            f.stage.show(); f.guardar();
            f.ceroEscrituras(); assertTrue(f.stage.isShowing());
            assertFalse(f.error().isBlank());
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void atencionAdmiteLimitesLocalesYOpcionalesVacios(boolean vacios) throws Exception {
        fx(() -> { try (var f = new Fixture("atencion-form")) {
            f.configurar(null);
            f.texto("cliente", "x".repeat(150)); f.texto("vehiculo", "x".repeat(50));
            f.texto("correo", vacios ? null : "x".repeat(100));
            f.texto("modelo", vacios ? null : "x".repeat(50));
            f.texto("color", vacios ? null : "x".repeat(30));
            f.texto("tipoVehiculo", vacios ? null : "x".repeat(30));
            f.texto("observaciones", vacios ? null : "x".repeat(250));
            f.stage.show(); f.guardar(); f.unaEscritura(); assertFalse(f.stage.isShowing());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void refrescoFallidoNoEsFalloDeGuardadoNiPermiteSegundoRegistro(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos);
            AtomicInteger callbacks = new AtomicInteger();
            f.configurar(() -> { callbacks.incrementAndGet(); throw new IllegalArgumentException("Refresco sintético"); });
            f.completar(); f.stage.show();
            assertDoesNotThrow(f::guardar);
            assertFalse(f.stage.isShowing(), "Debe cerrar sin descarte después de comunicar el guardado");
            f.guardar();
            f.unaEscritura();
            assertEquals(1, callbacks.get());
            if (f.almacen()) avisos.verify(() -> AlmacenAvisos.advertencia(any(), anyString(), contains("se guard")));
            else verify(f.alertas).advertencia(any(), anyString(), contains("se registr"));
            verify(f.alertas, never()).error(any(), anyString(), anyString());
            verify(f.alertas, never()).confirmar(any(), eq("Descartar cambios"), anyString());
            assertFalse(f.stage.getProperties().containsKey(DescarteFormulario.class));
            if (!formulario.equals("pago-form")) assertThrows(IllegalStateException.class, f.sesion()::validateAll);
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void falloDeServicioConservaDatosYPermiteCorregirSinCallback(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos);
            AtomicInteger callbacks = new AtomicInteger();
            f.configurar(callbacks::incrementAndGet);
            f.completar(); f.stage.show();
            var antes = f.textos();
            f.fallo(new IllegalArgumentException("Rechazo sintético"));
            f.guardar();
            assertTrue(f.stage.isShowing()); assertEquals(antes, f.textos());
            assertEquals(0, callbacks.get());
            assertTrue(f.error().contains("Rechazo sintético"));
            f.fallo(null); f.guardar();
            assertEquals(1, callbacks.get()); assertFalse(f.stage.isShowing());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void reentradaDuranteCallbackNoRepiteEscritura(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos);
            AtomicInteger callbacks = new AtomicInteger();
            f.configurar(() -> { if (callbacks.incrementAndGet() == 1) f.guardar(); });
            f.completar(); f.stage.show(); f.guardar();
            f.unaEscritura(); assertEquals(1, callbacks.get());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void commitInciertoNoDeclaraExitoNiInvocaRefresco(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos);
            AtomicInteger callbacks = new AtomicInteger();
            f.configurar(callbacks::incrementAndGet);
            f.completar(); f.stage.show();
            f.fallo(new TransactionSystemException("Commit sintético"));
            f.guardar();
            assertTrue(f.stage.isShowing()); assertEquals(0, callbacks.get());
            assertTrue(f.error().contains("Verifica"), f.error());
        }});
    }

    @ParameterizedTest @ValueSource(strings = {"producto-form", "movimiento-inventario", "atencion-form", "empleado-form", "pago-form"})
    void transaccionExteriorSeRechazaAntesDeEscribir(String formulario) throws Exception {
        fx(() -> { try (var f = new Fixture(formulario); var avisos = mockStatic(AlmacenAvisos.class)) {
            f.confirmar(avisos); f.configurar(() -> fail("No hay commit confirmado"));
            f.completar(); f.stage.show();
            TransactionSynchronizationManager.setActualTransactionActive(true);
            try { f.guardar(); } finally { TransactionSynchronizationManager.clear(); }
            assertTrue(f.stage.isShowing()); f.ceroEscrituras();
        }});
    }

    static class Fixture implements AutoCloseable {
        final String formulario;
        final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        final ProductoService productos = mock(ProductoService.class);
        final AtencionService atenciones = mock(AtencionService.class);
        final EmpleadoGestionService empleados = mock(EmpleadoGestionService.class);
        final PagoService pagos = mock(PagoService.class);
        final AlertManager alertas = mock(AlertManager.class);
        final Stage stage = new Stage(StageStyle.TRANSPARENT);
        final FXMLLoader loader;
        final Object controller;
        final Producto producto = Producto.builder().idProducto(1).nombre("Producto").categoria("Químicos").stock(5).build();
        final Empleado operario = Empleado.builder().idEmpleado(1).nombres("Operario").apellidos("Prueba").build();
        final Servicio servicio = Servicio.builder().idServicio(1).nombre("Lavado").precioBase(BigDecimal.TEN)
                .activo(true).duracionEstimadaMinutos(10).build();
        final MetodoPago metodo = MetodoPago.builder().idMetodo(1).nombre("Efectivo").build();
        final OrdenAtencion orden = OrdenAtencion.builder().idOrden(1).estado(EstadoOrden.EN_PROCESO)
                .total(BigDecimal.TEN).operario(operario)
                .cliente(Cliente.builder().nombreRazon("Cliente").tipoDocumento(TipoDocumento.DNI)
                        .nroDocumento("00123456").telefono("999999999").build())
                .vehiculo(Vehiculo.builder().placa("ABC-123").marca("Toyota").build())
                .fechaHoraIngreso(LocalDateTime.of(2026, 11, 17, 10, 0))
                .fechaHoraEntregaEstimada(LocalDateTime.of(2026, 11, 17, 10, 10))
                .detalles(List.of(DetalleOrden.builder().servicio(servicio).build())).build();
        Fixture(String formulario) throws Exception {
            this(formulario, GuardadoFormularioTest.class.getResource("/views/formularios/" + formulario + ".fxml"));
        }
        Fixture(String formulario, java.net.URL recurso) throws Exception {
            this.formulario = formulario;
            when(productos.listarProductos()).thenReturn(List.of(producto));
            when(pagos.listarOrdenesPendientesPago()).thenReturn(List.of(orden));
            when(pagos.listarMetodosPago()).thenReturn(List.of(metodo));
            var catalogo = mock(ServicioService.class); var personal = mock(EmpleadoService.class);
            when(catalogo.listarServiciosActivos()).thenReturn(List.of(servicio));
            when(personal.listarOperariosActivos()).thenReturn(List.of(operario));
            when(alertas.confirmarAdvertencias(any(), any())).thenReturn(true);
            context.registerBean(ProductoService.class, () -> productos);
            context.registerBean(AtencionService.class, () -> atenciones);
            context.registerBean(EmpleadoGestionService.class, () -> empleados);
            context.registerBean(PagoService.class, () -> pagos);
            context.registerBean(ServicioService.class, () -> catalogo);
            context.registerBean(EmpleadoService.class, () -> personal);
            context.registerBean(AccesoService.class, () -> mock(AccesoService.class));
            context.registerBean(AlertManager.class, () -> alertas);
            context.registerBean(Clock.class, () -> Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Lima")));
            context.register(ValidationConfig.class, FormValidationSessionFactory.class, ProductoFormController.class,
                    MovimientoInventarioController.class, AtencionFormController.class, EmpleadoFormController.class, PagoFormController.class);
            FxTestSupport.register(context); context.refresh();
            loader = new FXMLLoader(recurso);
            loader.setControllerFactory(context::getBean);
            Parent root = loader.load(); FxTestSupport.await(loader.getController()); controller = loader.getController();
            stage.setScene(new Scene(root, 900, 600)); ((DialogController) controller).setDialogStage(stage);
        }
        void configurar(Runnable callback) {
            switch (controller) {
                case ProductoFormController c -> c.configure(null, callback);
                case MovimientoInventarioController c -> c.configure(callback);
                case AtencionFormController c -> c.configure(orden, callback);
                case EmpleadoFormController c -> c.configure(null, callback);
                case PagoFormController c -> c.configure(callback);
                default -> throw new AssertionError();
            }
        }
        @SuppressWarnings("unchecked") void completar() {
            switch (formulario) {
                case "producto-form" -> { texto("nombre", "Nuevo"); combo("categoria", "Químicos"); texto("stock", "0"); texto("minimo", "0"); texto("costo", "1"); }
                case "movimiento-inventario" -> { combo("tipo", TipoMovimiento.ENTRADA); combo("producto", producto); texto("cantidad", "1"); }
                case "empleado-form" -> { texto("dni", "00123456"); texto("nombres", "Ana"); texto("apellidos", "Perez"); combo("cargo", Cargo.OPERARIO); }
                case "pago-form" -> { combo("orden", orden); combo("metodo", metodo); texto("nroOperacion", "OP-1"); }
                default -> { }
            }
        }
        boolean almacen() { return controller instanceof ProductoFormController || controller instanceof MovimientoInventarioController; }
        void confirmar(org.mockito.MockedStatic<AlmacenAvisos> avisos) {
            avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
        }
        void texto(String campo, String valor) { ((TextInputControl) loader.getNamespace().get(campo)).setText(valor); }
        @SuppressWarnings("unchecked") void combo(String campo, Object valor) { ((ComboBox<Object>) loader.getNamespace().get(campo)).setValue(valor); }
        Map<String, String> textos() {
            Map<String, String> valores = new HashMap<>();
            loader.getNamespace().forEach((k, v) -> { if (v instanceof TextInputControl t) valores.put(k, t.getText()); });
            return valores;
        }
        String error() { return ((Label) loader.getNamespace().get("error")).getText(); }
        void guardar() {
            try { boolean pendiente = FxTestSupport.isBusy(controller); var m = controller.getClass().getDeclaredMethod("guardar"); m.setAccessible(true); m.invoke(controller);
                if (!pendiente) FxTestSupport.await(controller); }
            catch (InvocationTargetException e) { if (e.getCause() instanceof RuntimeException r) throw r; throw new AssertionError(e.getCause()); }
            catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        }
        FormValidationSession sesion() throws Exception {
            var campo = controller.getClass().getDeclaredField("validation"); campo.setAccessible(true);
            return (FormValidationSession) campo.get(controller);
        }
        void fallo(RuntimeException ex) {
            var respuesta = (org.mockito.stubbing.Answer<Object>) inv -> { if (ex != null) throw ex; return null; };
            switch (controller) {
                case ProductoFormController c -> doAnswer(respuesta).when(productos).guardarProducto(any());
                case MovimientoInventarioController c -> doAnswer(respuesta).when(productos).registrarMovimiento(any(), any(), anyInt(), any());
                case AtencionFormController c -> doAnswer(respuesta).when(atenciones).guardarOrden(any(), anyString(), any(), anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), any(), any(), any(), anyList(), anyString(), any(ModoEstimacion.class));
                case EmpleadoFormController c -> doAnswer(respuesta).when(empleados).guardarEmpleado(any(), anyString(), anyString(), anyString(), any(), anyBoolean(), anyBoolean(), anyString(), anyString(), anyBoolean());
                case PagoFormController c -> doAnswer(respuesta).when(pagos).registrarPago(any(), any(), any());
                default -> throw new AssertionError();
            }
        }
        long escrituras() {
            return List.of(productos, atenciones, empleados, pagos).stream().flatMap(s -> mockingDetails(s).getInvocations().stream())
                    .filter(i -> List.of("guardarProducto", "registrarMovimiento", "guardarOrden", "guardarEmpleado", "registrarPago").contains(i.getMethod().getName())).count();
        }
        void unaEscritura() { assertEquals(1, escrituras()); }
        void ceroEscrituras() { assertEquals(0, escrituras()); }
        public void close() { stage.close(); context.close(); }
    }
}
