package com.gatrix.sistemaGatrix;

import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;

import com.gatrix.sistemaGatrix.util.dialog.DialogManager;
import com.gatrix.sistemaGatrix.util.navigation.Navigator;
import com.gatrix.sistemaGatrix.util.navigation.AutorizacionUi;
import javafx.application.Application;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

public class JavaFxApplication extends Application {

    private ConfigurableApplicationContext applicationContext;

    @Override
    public void init() {
        this.applicationContext = new SpringApplicationBuilder()
                .sources(SistemaGatrixApplication.class)
                .run(getParameters().getRaw().toArray(new String[0]));
    }

    @Override
    public void start(Stage stage) throws Exception {
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle("Gatrix Desktop — Sistema de Gestión Interna");
        stage.setMinWidth(960);
        stage.setMinHeight(620);

        Navigator.init(stage);
        Navigator.setApplicationContext(applicationContext);
        DialogManager.setApplicationContext(applicationContext);
        applicationContext.getBean(AutorizacionUi.class).instalarEnHiloFx();

        Navigator.showLogin();

        stage.centerOnScreen();
        stage.show();
    }

    @Override
    public void stop() {
        if (applicationContext != null) {
            applicationContext.getBean(FxExecutor.class).close();
            this.applicationContext.close();
        }
    }
}
