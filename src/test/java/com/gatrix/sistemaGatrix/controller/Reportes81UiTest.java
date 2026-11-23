package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.controller.dialogos.ReporteIngresosController;
import com.gatrix.sistemaGatrix.finanzas.reportes.PeriodoReporte;
import com.gatrix.sistemaGatrix.model.service.ReporteExportacionService;
import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.model.entity.Usuario;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.alert.AlertManager;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.stage.*;
import javafx.application.Platform;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.support.GenericApplicationContext;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.BooleanSupplier;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class Reportes81UiTest {
    @TempDir Path dir;
    @BeforeAll static void iniciarFx()throws Exception{iniciar();}

    @Test void fxmlValidaPeriodosSinConsultarYCancelacionNoInvocaServicio()throws Exception {
        fx(()->{try(var v=new Vista(getClass().getResource("/views/dialogos/reporte-ingresos.fxml"));
                var selectores=mockConstruction(FileChooser.class,(s,c)->when(s.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList()))){
            v.tipo().setValue(ReporteIngresosController.Periodo.Semanal);
            v.desde().setValue(java.time.LocalDate.of(2027,1,3));
            assertTrue(v.label("periodoAplicado").getText().contains("28/12/2026 al 03/01/2027"));
            v.tipo().setValue(ReporteIngresosController.Periodo.Personalizado);
            v.hasta().setValue(java.time.LocalDate.of(2027,1,2));assertTrue(v.boton().isDisabled());
            v.hasta().setValue(java.time.LocalDate.of(2027,1,3));assertFalse(v.boton().isDisabled());
            v.stage.show();v.root.applyCss();v.root.layout();
            var card=(javafx.scene.Node)v.loader.getNamespace().get("reporte");
            var limites=card.localToScene(card.getLayoutBounds());
            var imagen=v.root.snapshot(null,null);
            var png=new java.awt.image.BufferedImage((int)imagen.getWidth(),(int)imagen.getHeight(),java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for(int y=0;y<png.getHeight();y++)for(int x=0;x<png.getWidth();x++)png.setRGB(x,y,imagen.getPixelReader().getArgb(x,y));
            Files.createDirectories(Path.of("target/8-1/documentos"));
            javax.imageio.ImageIO.write(png,"png",Path.of("target/8-1/documentos/dialogo-reportes.png").toFile());
            assertTrue(limites.getMinY()>=0&&limites.getMaxY()<=v.stage.getScene().getHeight()+1,
                    "El diálogo cabe: limites="+limites+"; escena="+v.stage.getScene().getWidth()+"x"+v.stage.getScene().getHeight());
            v.boton().fire();verifyNoInteractions(v.service,v.alerts);
        }});
    }
    @Test void generaFueraDeFxEvitaDobleSolicitudYDescartaResultadoAlCerrarOCambiarSesion()throws Exception {
        var entro=new CountDownLatch(1);var liberar=new CountDownLatch(1);var termino=new CountDownLatch(1);
        var vista=new AtomicReference<Vista>();var vigente=new AtomicReference<BooleanSupplier>();
        fx(()->{var v=new Vista(getClass().getResource("/views/dialogos/reporte-ingresos.fxml"));vista.set(v);v.stage.show();
        });
        fx(()->{var v=vista.get();
            doAnswer(inv->{assertFalse(Platform.isFxApplicationThread());vigente.set(inv.getArgument(5));entro.countDown();
                assertTrue(liberar.await(10,TimeUnit.SECONDS));termino.countDown();return null;}).when(v.service).exportar(any(),any(),any(),anyBoolean(),any(),any());
            try(var selectores=mockConstruction(FileChooser.class,(s,c)->{
                when(s.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList());
                when(s.showSaveDialog(any())).thenReturn(dir.resolve("reporte.pdf").toFile());
            })){v.boton().fire();v.boton().fire();assertTrue(v.boton().isDisabled());}
        });
        try {
            assertTrue(entro.await(10,TimeUnit.SECONDS));
            fx(()->{var v=vista.get();v.stage.close();v.sesion.cerrarSesion();assertFalse(vigente.get().getAsBoolean());});
        }finally{liberar.countDown();assertTrue(termino.await(10,TimeUnit.SECONDS));fx(()->vista.get().close());}
        verify(vista.get().service,times(1)).exportar(any(),any(),any(),anyBoolean(),any(),any());
        verifyNoInteractions(vista.get().alerts);
    }
    @Test void empleadosEnviaListaFiltradaAlServicioFueraDeFxYConservaCsv()throws Exception {
        fx(()->{try(var v=new EmpleadosFiltrosTest.Vista();
                var selectores=mockConstruction(FileChooser.class,(s,c)->{
                    when(s.getExtensionFilters()).thenReturn(javafx.collections.FXCollections.observableArrayList());
                    when(s.showSaveDialog(any())).thenReturn(dir.resolve("empleados.xlsx").toFile());
                })){
            v.estado().setValue("Inactivos");
            doAnswer(inv->{assertFalse(Platform.isFxApplicationThread());
                java.util.List<?> recibidos=inv.getArgument(0);
                assertEquals(v.datos.stream().filter(e->!e.activo()).toList(),recibidos);return null;
            }).when(v.service).exportarXlsx(anyList(),any(),anyBoolean(),any(),any());
            ((Button)v.loader.getNamespace().get("btnExcel")).fire();FxTestSupport.await(v.controller);
            verify(v.service).exportarXlsx(anyList(),any(),eq(false),any(),any());
        }});
    }
    @Test @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="gatrix.resourceJar",matches=".+")
    void dialogoDesdeJarConFabricaSpring()throws Exception {
        var url=java.net.URI.create("jar:"+Path.of(System.getProperty("gatrix.resourceJar")).toAbsolutePath().toUri()+"!/BOOT-INF/classes/views/dialogos/reporte-ingresos.fxml").toURL();
        fx(()->{try(var v=new Vista(url)){assertFalse(v.boton().isDisabled());v.stage.show();v.root.applyCss();}});
    }
    static class Vista implements AutoCloseable {
        final SesionManager sesion=new SesionManager();final FxExecutor executor=new FxExecutor(sesion);
        final ReporteExportacionService service=mock(ReporteExportacionService.class);final AlertManager alerts=mock(AlertManager.class);
        final GenericApplicationContext context=new GenericApplicationContext();final FXMLLoader loader;final Stage stage=new Stage();final Parent root;
        Vista(java.net.URL url)throws Exception {
            sesion.setUsuarioActual(Usuario.builder().idUsuario(1).build());
            context.registerBean("formValidationSession", com.gatrix.sistemaGatrix.util.validation.FormValidationSession.class,
                    com.gatrix.sistemaGatrix.util.validation.FormValidationSession::new, b -> b.setScope("prototype"));
            context.registerBean(com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory.class,
                    () -> new com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory(
                            context.getBeanProvider(com.gatrix.sistemaGatrix.util.validation.FormValidationSession.class)));
            context.registerBean(ReporteIngresosController.class,()->new ReporteIngresosController(service,executor,sesion,CLOCK,alerts,
                    context.getBean(com.gatrix.sistemaGatrix.util.validation.FormValidationSessionFactory.class)));context.refresh();
            loader=new FXMLLoader(url);loader.setControllerFactory(context::getBean);root=loader.load();
            stage.setScene(new Scene(root,900,600));((ReporteIngresosController)loader.getController()).setDialogStage(stage);
            com.gatrix.sistemaGatrix.util.style.StyleManager.applyForms(stage.getScene());
        }
        @SuppressWarnings("unchecked") ComboBox<ReporteIngresosController.Periodo> tipo(){return (ComboBox<ReporteIngresosController.Periodo>)loader.getNamespace().get("tipo");}
        DatePicker desde(){return (DatePicker)loader.getNamespace().get("desde");}
        DatePicker hasta(){return (DatePicker)loader.getNamespace().get("hasta");}
        Button boton(){return (Button)loader.getNamespace().get("generar");}
        Label label(String id){return (Label)loader.getNamespace().get(id);}
        public void close(){stage.close();executor.close();context.close();}
    }
}
