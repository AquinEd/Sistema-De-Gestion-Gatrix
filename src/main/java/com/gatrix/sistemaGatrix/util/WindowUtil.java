package com.gatrix.sistemaGatrix.util;

import javafx.scene.Node;
import javafx.stage.Stage;

public final class WindowUtil {
    private WindowUtil() {}

    public static void makeDraggable(Node bar, Stage stage){
        final double[] offset=new double[2];
        bar.setOnMousePressed(e->{
            offset[0]=e.getSceneX();
            offset[1]=e.getSceneY();
        });

        bar.setOnMouseDragged(e->{
            if(!stage.isMaximized()) {
                stage.setX(e.getScreenX()-offset[0]);
                stage.setY(e.getScreenY()-offset[1]);
            }});

        bar.setOnMouseClicked(e->{
            if(e.getClickCount()==2) stage.setMaximized(!stage.isMaximized());
        });
    }
}
