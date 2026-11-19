package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.config.ValidationConfig;
import com.gatrix.sistemaGatrix.controller.formularios.ProductoFormController;
import com.gatrix.sistemaGatrix.model.entity.Producto;
import com.gatrix.sistemaGatrix.model.repository.*;
import com.gatrix.sistemaGatrix.model.service.ProductoService;
import com.gatrix.sistemaGatrix.security.AccesoService;
import com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.*;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.*;
import java.math.BigDecimal;
import java.util.*;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Botón FXML, controlador y servicio/proxy reales. Solo repositorios, autorización y commit son sintéticos. */
class ProductoFlujoLimitesTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }
    @Configuration @EnableTransactionManagement(proxyTargetClass = true) static class Config { }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    @EnabledIfSystemProperty(named = "gatrix.testJar", matches = ".+")
    void artefactoEmpaquetadoCoincideConCodigoProbadoYBloqueaExceso(boolean editar) throws Exception {
        var archivo = java.nio.file.Path.of(System.getProperty("gatrix.testJar")).toAbsolutePath();
        try (var jar = new java.util.jar.JarFile(archivo.toFile())) {
            for (Class<?> tipo : List.of(ProductoService.class, ProductoFormController.class,
                    com.gatrix.sistemaGatrix.util.validation.ValidationUtils.class,
                    com.gatrix.sistemaGatrix.util.validation.LimitesDatos.class)) {
                String recurso = tipo.getName().replace('.', '/') + ".class";
                try (var empaquetado = jar.getInputStream(jar.getJarEntry("BOOT-INF/classes/" + recurso));
                     var ejecutado = tipo.getResourceAsStream("/" + recurso)) {
                    assertArrayEquals(ejecutado.readAllBytes(), empaquetado.readAllBytes(), recurso);
                }
            }
        }
        var recurso = java.net.URI.create("jar:" + archivo.toUri() + "!/BOOT-INF/classes/views/formularios/producto-form.fxml").toURL();
        fx(() -> { try (var f = new Vista(editar, recurso); var avisos = mockStatic(AlmacenAvisos.class)) {
            avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
            f.nombre().setTextFormatter(null); f.nombre().setText("asdjkadjka".repeat(13)); f.guardar().fire(); FxTestSupport.awaitAll();
            verifyNoInteractions(f.productos);
            assertThrows(IllegalArgumentException.class, () -> f.servicio.guardarProducto(f.producto("asdjkadjka".repeat(13))));
            verifyNoInteractions(f.productos);
            f.nombre().setText("asdjkadjka".repeat(12)); f.guardar().fire(); FxTestSupport.awaitAll();
            verify(f.productos).saveAndFlush(argThat(p -> p.getNombre().length() == 120));
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void caracterizacionFlujoRealGuarda120UnaVezEnAltaYEdicion(boolean editar) throws Exception {
        fx(() -> { try (var f = new Vista(editar); var avisos = mockStatic(AlmacenAvisos.class)) {
            avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
            String nombre = "asdjkadjka".repeat(12); assertEquals(120, nombre.length());
            f.nombre().setText(nombre); f.guardar().fire(); FxTestSupport.awaitAll(); f.guardar().fire(); FxTestSupport.awaitAll();
            verify(f.productos).saveAndFlush(argThat(p -> p.getNombre().equals(nombre)));
            assertEquals(1, f.tx.commits); assertFalse(f.stage.isShowing());
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void caracterizacion121YRepeticionManual130NoLleganAlRepositorio(boolean editar) throws Exception {
        fx(() -> { try (var f = new Vista(editar); var avisos = mockStatic(AlmacenAvisos.class)) {
            avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
            // Omite deliberadamente el filtro para probar las defensas independientes de guardar.
            f.nombre().setTextFormatter(null);
            for (String nombre : List.of("n".repeat(121), "asdjkadjka".repeat(13))) {
                f.nombre().setText(nombre); f.guardar().fire(); FxTestSupport.awaitAll();
                verifyNoInteractions(f.productos); assertTrue(f.stage.isShowing()); assertEquals(0, f.tx.commits);
                Producto entrada = f.producto(nombre);
                assertThrows(IllegalArgumentException.class, () -> f.servicio.guardarProducto(entrada));
                verifyNoInteractions(f.productos);
                System.out.printf(Locale.ROOT, "PRODUCTO editar=%s longitud=%d trim=%d strip=%d llamadasRepositorio=0 servicioReal=%s%n",
                        editar, nombre.length(), nombre.trim().length(), nombre.strip().length(), ProductoService.class.getProtectionDomain().getCodeSource().getLocation());
            }
        }});
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void caracterizacionEspaciosExtremosNoEquivalenANombrePersistidoExcesivo(boolean editar) throws Exception {
        fx(() -> { try (var f = new Vista(editar); var avisos = mockStatic(AlmacenAvisos.class)) {
            avisos.when(() -> AlmacenAvisos.confirmar(any(), anyString(), anyString())).thenReturn(true);
            f.nombre().setTextFormatter(null); // Caracteriza la limpieza de dominio ya existente.
            String entrada = " " + "n".repeat(120) + " "; assertEquals(122, entrada.length());
            f.nombre().setText(entrada); f.guardar().fire(); FxTestSupport.awaitAll();
            verify(f.productos).saveAndFlush(argThat(p -> p.getNombre().length() == 120));
        }});
    }

    static class Vista implements AutoCloseable {
        final AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext();
        final ProductoRepository productos = mock(ProductoRepository.class);
        final Gestor tx = new Gestor();
        final Stage stage = new Stage(); final FXMLLoader loader;
        final ProductoService servicio; final boolean editar;
        Vista(boolean editar) throws Exception {
            this(editar, ProductoFlujoLimitesTest.class.getResource("/views/formularios/producto-form.fxml"));
        }
        Vista(boolean editar, java.net.URL recurso) throws Exception {
            this.editar = editar;
            when(productos.findAllByOrderByNombreAsc()).thenReturn(List.of());
            when(productos.findByIdParaMovimiento(1)).thenAnswer(i -> Optional.of(producto("Anterior")));
            when(productos.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
            contexto.register(Config.class, ValidationConfig.class, FormValidationSessionFactory.class,
                    ProductoFormController.class, ProductoService.class);
            contexto.registerBean(ProductoRepository.class, () -> productos);
            contexto.registerBean(MovimientoInventarioRepository.class, () -> mock(MovimientoInventarioRepository.class));
            contexto.registerBean(AccesoService.class, () -> mock(AccesoService.class));
            contexto.registerBean(PlatformTransactionManager.class, () -> tx); FxTestSupport.register(contexto); contexto.refresh();
            servicio = contexto.getBean(ProductoService.class); assertTrue(AopUtils.isAopProxy(servicio));
            loader = new FXMLLoader(recurso);
            loader.setControllerFactory(contexto::getBean); Parent root = loader.load(); FxTestSupport.await(loader.getController());
            var controlador = (ProductoFormController) loader.getController();
            stage.setScene(new Scene(root)); controlador.setDialogStage(stage); controlador.configure(editar ? producto("Anterior") : null, null);
            if (!editar) {
                ((ComboBox<String>) loader.getNamespace().get("categoria")).setValue("Químicos");
                for (String id : List.of("stock", "minimo")) ((TextField) loader.getNamespace().get(id)).setText("0");
                ((TextField) loader.getNamespace().get("costo")).setText("1");
            }
            stage.show(); clearInvocations(productos);
        }
        Producto producto(String nombre) { return Producto.builder().idProducto(editar ? 1 : null).nombre(nombre)
                .categoria("Químicos").stock(0).minimo(0).costo(BigDecimal.ONE).build(); }
        TextField nombre() { return (TextField) loader.getNamespace().get("nombre"); }
        Button guardar() { return (Button) loader.getNamespace().get("btnGuardar"); }
        public void close() { stage.close(); contexto.close(); }
    }
    static class Gestor extends AbstractPlatformTransactionManager {
        int commits;
        protected Object doGetTransaction() { return new Object(); }
        protected void doBegin(Object t, TransactionDefinition d) { }
        protected void doCommit(DefaultTransactionStatus s) { commits++; }
        protected void doRollback(DefaultTransactionStatus s) { }
    }
}
