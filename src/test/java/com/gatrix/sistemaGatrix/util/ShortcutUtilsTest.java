package com.gatrix.sistemaGatrix.util;

import com.gatrix.sistemaGatrix.util.shortcuts.ShortcutUtils;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ComboBox;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Modality;
import javafx.stage.WindowEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ShortcutUtilsTest {
    @BeforeAll
    static void iniciarFx() throws Exception {
        var listo = new CountDownLatch(1);
        Runnable inicio = () -> { Platform.setImplicitExit(false); listo.countDown(); };
        try { Platform.startup(inicio); }
        catch (IllegalStateException ex) { Platform.runLater(inicio); }
        assertTrue(listo.await(20, TimeUnit.SECONDS));
    }

    @Test
    void caracterizacionEnterConfirmaEscapeCancelaYTextAreaConservaEnter() throws Exception {
        enFx(() -> {
            var area = new TextArea();
            var scene = new Scene(new VBox(area));
            var stage = new Stage();
            var confirmar = new AtomicInteger();
            var cancelar = new AtomicInteger();
            stage.setScene(scene);
            ShortcutUtils.configurarAtajosDialogo(stage, confirmar::incrementAndGet, cancelar::incrementAndGet);
            try {
                stage.show();
                tecla(scene, KeyCode.ENTER);
                tecla(area, KeyCode.ENTER);
                tecla(scene, KeyCode.ESCAPE);
                assertEquals(1, confirmar.get());
                assertEquals(1, cancelar.get());
            } finally { stage.close(); }
            tecla(scene, KeyCode.ENTER);
            assertEquals(1, confirmar.get());
        });
    }

    @Test
    void caracterizacionOnEnterNoCapturaOtrasTeclasNiArea() throws Exception {
        enFx(() -> {
            var area = new TextArea();
            var scene = new Scene(new VBox(area));
            var veces = new AtomicInteger();
            ShortcutUtils.onEnter(scene, veces::incrementAndGet);
            tecla(scene, KeyCode.ENTER);
            tecla(scene, KeyCode.ESCAPE);
            tecla(area, KeyCode.ENTER);
            assertEquals(1, veces.get());
        });
    }

    @Test
    void cierreExplicitoEsIdempotenteYConservaRegistrosAjenos() throws Exception {
        enFx(() -> {
            var scene = new Scene(new VBox());
            var stage = new Stage();
            stage.setScene(scene);
            var veces = new AtomicInteger();
            var ajenos = new AtomicInteger();
            Runnable accionAjena = ajenos::incrementAndGet;
            var combinacion = new KeyCodeCombination(KeyCode.K, KeyCombination.CONTROL_DOWN);
            scene.getAccelerators().put(combinacion, accionAjena);
            stage.addEventHandler(WindowEvent.WINDOW_HIDDEN, e -> ajenos.incrementAndGet());
            var anterior = ShortcutUtils.configurarAtajosDialogo(stage, () -> fail("Registro anterior"), null);
            var vigente = ShortcutUtils.configurarAtajosDialogo(stage, veces::incrementAndGet, null);
            anterior.close();
            try {
                stage.show();
                tecla(scene, KeyCode.ENTER);
                assertEquals(1, veces.get());
                vigente.close();
                vigente.close();
                tecla(scene, KeyCode.ENTER);
                assertEquals(1, veces.get());
                assertSame(accionAjena, scene.getAccelerators().get(combinacion));
            } finally { stage.close(); }
            assertEquals(1, ajenos.get());
        });
    }

    @Test
    void instalacionSinSceneYCincoReaperturasNoAcumulanRegistros() throws Exception {
        enFx(() -> {
            var stage = new Stage();
            var veces = new AtomicInteger();
            ShortcutUtils.configurarAtajosDialogo(stage, veces::incrementAndGet, null);
            var scene = new Scene(new VBox());
            stage.setScene(scene);
            try {
                for (int i = 0; i < 5; i++) {
                    stage.show();
                    tecla(scene, KeyCode.ENTER);
                    assertEquals(i + 1, veces.get());
                    stage.close();
                    tecla(scene, KeyCode.ENTER);
                    assertEquals(i + 1, veces.get());
                    stage.show();
                    tecla(scene, KeyCode.ENTER);
                    assertEquals(i + 1, veces.get(), "Ocultar debe desinstalar, incluso al reabrir");
                    stage.close();
                    if (i < 4) ShortcutUtils.configurarAtajosDialogo(stage, veces::incrementAndGet, null);
                }
            } finally { stage.close(); }
        });
    }

    @Test
    void cancelarInstalacionPendienteNoInstalaEnEscenasFuturas() throws Exception {
        enFx(() -> {
            var stage = new Stage();
            var registro = ShortcutUtils.configurarAtajosDialogo(stage, () -> fail("Registro cerrado"), null);
            registro.close();
            stage.setScene(new Scene(new VBox()));
            try {
                stage.show();
                tecla(stage.getScene(), KeyCode.ENTER);
            } finally { stage.close(); }
        });
    }

    @Test
    void onEnterReemplazaYLiberaAlOcultarODesconectarLaEscena() throws Exception {
        enFx(() -> {
            var stage = new Stage();
            var scene = new Scene(new VBox());
            var veces = new AtomicInteger();
            var anterior = ShortcutUtils.onEnter(scene, () -> fail("Registro anterior"));
            var vigente = ShortcutUtils.onEnter(scene, veces::incrementAndGet);
            anterior.close();
            stage.setScene(scene);
            try {
                stage.show();
                tecla(scene, KeyCode.ENTER);
                stage.close();
                stage.show();
                tecla(scene, KeyCode.ENTER);
                assertEquals(1, veces.get());
                vigente.close();
                ShortcutUtils.onEnter(scene, veces::incrementAndGet);
                stage.setScene(new Scene(new VBox()));
                tecla(scene, KeyCode.ENTER);
                assertEquals(1, veces.get());
            } finally { stage.close(); }
        });
    }

    @Test
    void ventanaModalSoloEjecutaSuPropioComando() throws Exception {
        enFx(() -> {
            var owner = new Stage();
            var dialog = new Stage();
            var principal = new AtomicInteger();
            var modal = new AtomicInteger();
            owner.setScene(new Scene(new VBox()));
            dialog.setScene(new Scene(new VBox()));
            dialog.initOwner(owner);
            dialog.initModality(Modality.WINDOW_MODAL);
            ShortcutUtils.configurarAtajosDialogo(owner, principal::incrementAndGet, null);
            ShortcutUtils.configurarAtajosDialogo(dialog, modal::incrementAndGet, dialog::close);
            try {
                owner.show();
                dialog.show();
                tecla(dialog.getScene(), KeyCode.ENTER);
                assertEquals(1, modal.get());
                assertEquals(0, principal.get());
                tecla(dialog.getScene(), KeyCode.ESCAPE);
                tecla(dialog.getScene(), KeyCode.ENTER);
                assertEquals(1, modal.get());
                tecla(owner.getScene(), KeyCode.ENTER);
                assertEquals(1, principal.get());
            } finally { dialog.close(); owner.close(); }
        });
    }

    @Test
    void escrituraEdicionYTabConservanComportamientoDeControles() throws Exception {
        enFx(() -> {
            var texto = new TextField();
            var password = new PasswordField();
            var area = new TextArea();
            var combo = new ComboBox<String>();
            combo.setEditable(true);
            var root = new VBox(texto, password, area, combo);
            var scene = new Scene(root);
            var stage = new Stage();
            stage.setScene(scene);
            ShortcutUtils.configurarAtajosDialogo(stage, () -> fail("No debe confirmar al editar"), null);
            try {
                stage.show();
                root.applyCss();
                for (var campo : java.util.List.of(texto, password, area, combo.getEditor())) {
                    Event.fireEvent(campo, new KeyEvent(KeyEvent.KEY_TYPED, "a", "a", KeyCode.UNDEFINED,
                            false, false, false, false));
                    assertEquals("a", campo.getText());
                }
                // Los eventos que alcanzan Scene no deben ser consumidos por la utilidad.
                var recibidos = new AtomicInteger();
                scene.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
                    assertFalse(e.isConsumed());
                    recibidos.incrementAndGet();
                });
                for (var code : java.util.List.of(KeyCode.C, KeyCode.V, KeyCode.X, KeyCode.A, KeyCode.Z)) {
                    Event.fireEvent(scene, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code,
                            false, true, false, false));
                }
                assertEquals(5, recibidos.get());
                texto.requestFocus();
                tecla(texto, KeyCode.TAB);
                assertSame(password, scene.getFocusOwner());
                Event.fireEvent(password, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.TAB,
                        true, false, false, false));
                assertSame(texto, scene.getFocusOwner());
                var desconectado = new TextField();
                tecla(desconectado, KeyCode.ENTER);
            } finally { stage.close(); }
        });
    }

    @Test
    void reinstalarEnMismaVentanaEjecutaSoloLaAccionVigente() throws Exception {
        enFx(() -> {
            var stage = new Stage();
            var scene = new Scene(new VBox());
            stage.setScene(scene);
            var anterior = new AtomicInteger();
            var vigente = new AtomicInteger();
            ShortcutUtils.configurarAtajosDialogo(stage, anterior::incrementAndGet, null);
            ShortcutUtils.configurarAtajosDialogo(stage, vigente::incrementAndGet, null);
            try {
                stage.show();
                tecla(scene, KeyCode.ENTER);
                assertEquals(0, anterior.get(), "Registro reemplazado todavía activo");
                assertEquals(1, vigente.get());
            } finally { stage.close(); }
        });
    }

    @Test
    void cambiarEscenaDesinstalaLaAnteriorYTrasladaElAtajo() throws Exception {
        enFx(() -> {
            var stage = new Stage();
            var anterior = new Scene(new VBox());
            var siguiente = new Scene(new VBox());
            var veces = new AtomicInteger();
            stage.setScene(anterior);
            ShortcutUtils.configurarAtajosDialogo(stage, veces::incrementAndGet, null);
            try {
                stage.show();
                stage.setScene(siguiente);
                tecla(anterior, KeyCode.ENTER);
                assertEquals(0, veces.get(), "La escena abandonada todavía ejecuta acciones");
                tecla(siguiente, KeyCode.ENTER);
                assertEquals(1, veces.get());
            } finally { stage.close(); }
            tecla(anterior, KeyCode.ENTER);
            tecla(siguiente, KeyCode.ENTER);
            assertEquals(1, veces.get());
        });
    }

    private static void tecla(javafx.event.EventTarget target, KeyCode code) {
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void enFx(Runnable comprobacion) throws Exception {
        var tarea = new FutureTask<Void>(() -> { comprobacion.run(); return null; });
        Platform.runLater(tarea);
        tarea.get(20, TimeUnit.SECONDS);
    }
}
