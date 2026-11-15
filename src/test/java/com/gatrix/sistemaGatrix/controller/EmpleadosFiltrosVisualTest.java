package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.util.style.StyleManager;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static com.gatrix.sistemaGatrix.controller.FinanzasFiltrosTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Regresión visual con viewport que reserva los 220 px de la barra lateral de Shell. */
class EmpleadosFiltrosVisualTest {
    @BeforeAll static void iniciarFx() throws Exception { iniciar(); }

    @Test void minimoNormalMaximizadoYRestauracionRepetida() throws Exception {
        var v = fxValor(EmpleadosFiltrosTest.Vista::new);
        var stage = fxValor(Stage::new);
        try {
            fx(() -> {
                stage.initStyle(StageStyle.UNDECORATED);
                var sidebar = new Region(); sidebar.setMinWidth(220); sidebar.setPrefWidth(220);
                var cabecera = new Region(); cabecera.setMinHeight(90);
                var marco = new BorderPane(v.root, cabecera, null, null, sidebar);
                var scene = new Scene(marco, 960, 620); StyleManager.applyModules(scene);
                stage.setScene(scene); stage.setMinWidth(960); stage.setMinHeight(620); stage.show();
            });
            for (int ancho : new int[]{960,1080,1280,0,960,0,1280}) {
                fx(() -> {
                    stage.setMaximized(ancho==0);
                    if (ancho!=0) { stage.setWidth(ancho); stage.setHeight(ancho==960 ? 620 : 900); }
                });
                Thread.sleep(250); // Esperar los eventos nativos de restauración de Windows.
                fx(() -> {
                    v.root.applyCss(); v.root.layout(); v.root.applyCss(); v.root.layout();
                    if (ancho==0) assertTrue(stage.isMaximized());
                    else assertEquals(ancho,stage.getScene().getWidth(),2);
                    var panel = v.root.lookup(".fin-filter-card");
                    var panelBounds = panel.localToScene(panel.getBoundsInLocal());
                    double previo = panelBounds.getMinX();
                    double base = -1;
                    for (String id : List.of("buscar","filtroEstado","btnLimpiar","btnRefrescar")) {
                        Node n = (Node)v.loader.getNamespace().get(id);
                        // La búsqueda es un control compuesto: icono y TextField dentro del borde.
                        if (id.equals("buscar")) n=n.getParent();
                        var b = n.localToScene(n.getBoundsInLocal());
                        assertTrue(b.getMinX() >= previo, id + " sin superposición");
                        assertTrue(b.getMaxX() <= panelBounds.getMaxX(), id + " dentro del panel");
                        assertTrue(b.getMinY() >= panelBounds.getMinY() && b.getMaxY() <= panelBounds.getMaxY(),id);
                        assertTrue(b.getHeight() >= 34,id + " altura legible");
                        if (base<0) base=b.getMaxY();
                        else assertEquals(base,b.getMaxY(),1,id + " alineado a la base");
                        previo=b.getMaxX();
                    }
                    assertEquals(36,v.estado().getHeight(),1);
                    assertEquals(36,v.limpiar().getHeight(),1);
                    var tablaBounds=v.tabla().localToScene(v.tabla().getBoundsInLocal());
                    var detalle=v.root.lookup(".emp-detail-card");
                    var detalleBounds=detalle.localToScene(detalle.getBoundsInLocal());
                    if (((Region)v.loader.getNamespace().get("empMain")).getWidth()<900)
                        assertTrue(tablaBounds.getMaxY() <= detalleBounds.getMinY(),"Ficha debajo cuando falta ancho");
                    else assertTrue(tablaBounds.getMaxX() <= detalleBounds.getMinX(),"Tabla y ficha separadas");
                    assertTrue(detalleBounds.getMaxX() <= stage.getScene().getWidth(),"Ficha dentro del viewport");
                    assertTrue(v.tabla().getColumns().stream().mapToDouble(TableColumn::getWidth).sum() <= v.tabla().getWidth(),"Columnas completas dentro de la tabla");
                    for (var n : v.root.lookupAll("ImageView")) {
                        var img=((ImageView)n).getImage(); assertNotNull(img); assertFalse(img.isError(),img.getUrl());
                    }
                    assertEquals(javafx.scene.paint.Color.web("#52657d"),((Label)v.root.lookup(".fin-field-label")).getTextFill());
                    guardar(v.root,"empleados-" + (ancho==0 ? "maximizada" : ancho));
                });
            }
        } finally { fx(() -> { stage.close(); v.close(); }); }
    }

    private static void guardar(javafx.scene.Parent root,String nombre) throws Exception {
        var img=root.snapshot(null,null);
        var png=new java.awt.image.BufferedImage((int)img.getWidth(),(int)img.getHeight(),java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<png.getHeight();y++) for(int x=0;x<png.getWidth();x++) png.setRGB(x,y,img.getPixelReader().getArgb(x,y));
        var path=Path.of("target/empleados-filtros-5g2",nombre+".png"); Files.createDirectories(path.getParent());
        javax.imageio.ImageIO.write(png,"png",path.toFile());
    }
}
