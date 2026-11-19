package com.gatrix.sistemaGatrix.controller;

import com.gatrix.sistemaGatrix.security.SesionManager;
import com.gatrix.sistemaGatrix.util.concurrent.FxExecutor;
import com.gatrix.sistemaGatrix.util.concurrent.FxRequest;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.util.Duration;
import org.springframework.context.support.GenericApplicationContext;

import java.util.ArrayList;
import java.util.List;

/** Espera de pruebas con bombeo de eventos real; nunca ejecuta I/O en FX. */
public final class FxTestSupport {
    private static final java.util.Map<Object, Boolean> CONTROLLERS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final FxExecutor EXECUTOR = new FxExecutor(new SesionManager());
    static { Runtime.getRuntime().addShutdownHook(new Thread(EXECUTOR::close, "test-fx-executor-close")); }
    private FxTestSupport() {}
    public static FxExecutor executor() { return EXECUTOR; }
    public static void register(GenericApplicationContext context) {
        if (!context.getBeanFactory().containsSingleton("fxExecutor"))
            context.getBeanFactory().registerSingleton("fxExecutor", EXECUTOR);
        if (context.getBeanFactory().getBeanNamesForType(com.gatrix.sistemaGatrix.util.alert.AlertManager.class, true, false).length == 0)
            context.getBeanFactory().registerSingleton("alertManager", org.mockito.Mockito.mock(com.gatrix.sistemaGatrix.util.alert.AlertManager.class));
        for (String nombre : context.getBeanFactory().getSingletonNames()) observe(context.getBeanFactory().getSingleton(nombre));
        context.getBeanFactory().addBeanPostProcessor(new org.springframework.beans.factory.config.BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean, String name) { observe(bean); return bean; }
        });
    }

    private static void observe(Object bean) {
        if (bean != null && bean.getClass().getPackageName().startsWith("com.gatrix.sistemaGatrix.controller"))
            CONTROLLERS.put(bean, true);
    }

    private static List<FxRequest> requests(Object controller) {
        if (controller == null) return List.of();
        List<FxRequest> requests = new ArrayList<>();
        for (var campo : controller.getClass().getDeclaredFields()) {
            if (campo.getType() != FxRequest.class) continue;
            try { campo.setAccessible(true); var valor = (FxRequest) campo.get(controller); if (valor != null) requests.add(valor); }
            catch (IllegalAccessException e) { throw new AssertionError(e); }
        }
        return requests;
    }

    public static boolean isBusy(Object controller) { return requests(controller).stream().anyMatch(FxRequest::isBusy); }

    public static void await(Object controller) {
        if (controller == null) return;
        CONTROLLERS.put(controller, true);
        List<FxRequest> requests = requests(controller);
        if (requests.stream().noneMatch(FxRequest::isBusy)) return;
        Object key = new Object();
        boolean[] saliendo = {false};
        long limite = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        var timeline = new Timeline(new KeyFrame(Duration.millis(5), e -> {
            if (!saliendo[0] && (requests.stream().noneMatch(FxRequest::isBusy) || System.nanoTime() > limite)) {
                saliendo[0] = true;
                Platform.runLater(() -> Platform.exitNestedEventLoop(key, null));
            }
        }));
        timeline.setCycleCount(Timeline.INDEFINITE);
        timeline.play();
        try { Platform.enterNestedEventLoop(key); }
        finally { timeline.stop(); }
        if (requests.stream().anyMatch(FxRequest::isBusy)) throw new AssertionError("Tarea FX pendiente después de 10 segundos");
    }

    public static void awaitAll() {
        List<Object> controllers;
        synchronized (CONTROLLERS) { controllers = List.copyOf(CONTROLLERS.keySet()); }
        for (Object controller : controllers) await(controller);
    }
}
