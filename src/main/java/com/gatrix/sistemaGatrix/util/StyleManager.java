package com.gatrix.sistemaGatrix.util;

import javafx.scene.Scene;

public final class StyleManager {

    private static final String GENERAL = "/css/nuevo/general.css";
    private static final String LOGIN = "/css/nuevo/login.css";
    private static final String MODULES = "/css/nuevo/modules.css";
    private static final String FORMS = "/css/nuevo/forms.css";

    private StyleManager() {}

    public static void applyLogin(Scene scene) {
        add(scene, GENERAL);
        add(scene, LOGIN);
        add(scene, FORMS);
    }

    public static void applySplash(Scene scene) {
        add(scene, GENERAL);
        add(scene, LOGIN);
    }

    public static void applyModules(Scene scene) {
        add(scene, GENERAL);
        add(scene, MODULES);
    }

    public static void applyForms(Scene scene) {
        add(scene, GENERAL);
        add(scene, MODULES);
        add(scene, FORMS);
    }

    private static void add(Scene scene, String resource) {
        scene.getStylesheets().add(
                StyleManager.class.getResource(resource).toExternalForm()
        );
    }
}
