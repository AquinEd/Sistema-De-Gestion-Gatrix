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
    private Throwable falloInicio;

    @Override
    public void init() {
        try {
            this.applicationContext = new SpringApplicationBuilder()
                    .sources(SistemaGatrixApplication.class)
                    .run(getParameters().getRaw().toArray(new String[0]));
        } catch (RuntimeException e) {
            falloInicio = e;
            com.gatrix.sistemaGatrix.util.alert.ErroresSeguros.registrar("iniciar-aplicacion", e);
        }
    }

    @Override
    public void start(Stage stage) throws Exception {
        stage.initStyle(StageStyle.UNDECORATED);
        stage.setTitle("Gatrix Desktop — Sistema de Gestión Interna");
        stage.setMinWidth(960);
        stage.setMinHeight(620);

        if (informarFalloInicio(stage)) {
            javafx.application.Platform.exit();
            return;
        }

        Navigator.init(stage);
        Navigator.setApplicationContext(applicationContext);
        DialogManager.setApplicationContext(applicationContext);
        applicationContext.getBean(AutorizacionUi.class).instalarEnHiloFx();

        Navigator.showLogin();

        stage.centerOnScreen();
        stage.show();
    }

    private boolean informarFalloInicio(Stage stage) {
        if (falloInicio == null) return false;
        // Antes de Login la ventana puede no tener Scene; JavaFX no admite ese owner.
        new com.gatrix.sistemaGatrix.util.alert.AlertManager().error(stage.getScene() == null ? null : stage, "No se pudo iniciar Gatrix",
                com.gatrix.sistemaGatrix.util.alert.ErroresSeguros.mensaje(falloInicio,
                        "No se pudo iniciar Gatrix. Consulta al administrador para revisar la configuración."));
        falloInicio = null;
        return true;
    }

    @Override
    public void stop() {
        if (applicationContext != null) {
            applicationContext.getBean(FxExecutor.class).close();
            this.applicationContext.close();
        }
    }
}
