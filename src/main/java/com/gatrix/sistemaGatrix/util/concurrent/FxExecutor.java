package com.gatrix.sistemaGatrix.util.concurrent;

import com.gatrix.sistemaGatrix.security.SesionManager;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Ejecutor de I/O acotado, compartido y propiedad del contexto Spring. */
@Component
public final class FxExecutor implements AutoCloseable {
    private final ThreadPoolExecutor pool;
    private final SesionManager sesion;
    private final AtomicInteger escrituras = new AtomicInteger();

    public FxExecutor(SesionManager sesion) {
        this.sesion = sesion;
        var secuencia = new AtomicInteger();
        pool = new ThreadPoolExecutor(4, 4, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(32), trabajo -> {
            var hilo = new Thread(trabajo, "gatrix-io-" + secuencia.incrementAndGet());
            hilo.setDaemon(true);
            return hilo;
        }, new ThreadPoolExecutor.AbortPolicy());
        pool.allowCoreThreadTimeOut(true);
    }

    public void execute(Runnable trabajo) { pool.execute(trabajo); }

    /** Identidad a asociar con una instantánea presentada por la vista. No almacena permisos. */
    public com.gatrix.sistemaGatrix.model.entity.Usuario identidadActual() { return sesion.getUsuarioActual(); }

    <T> Callable<T> conIdentidad(Callable<T> trabajo) {
        var actor = sesion.getUsuarioActual();
        return () -> {
            if (actor != sesion.getUsuarioActual())
                throw new SesionCambiadaException();
            return trabajo.call();
        };
    }

    java.util.function.BooleanSupplier mismaIdentidad() {
        var actor = sesion.getUsuarioActual();
        return () -> actor == sesion.getUsuarioActual();
    }

    public static final class SesionCambiadaException extends RejectedExecutionException {
        private SesionCambiadaException() { super("La sesión cambió antes de iniciar la operación. Vuelve a abrir el formulario."); }
    }

    void comenzarEscritura() { escrituras.incrementAndGet(); }
    void terminarEscritura() { escrituras.decrementAndGet(); }
    public boolean hasWrites() { return escrituras.get() != 0; }

    void retirar(Runnable trabajo) { pool.remove(trabajo); }

    /** No interrumpe escrituras. El cierre espera su retorno antes de destruir los servicios. */
    @Override @PreDestroy public void close() {
        pool.shutdown();
        boolean interrumpido = false;
        while (!pool.isTerminated()) {
            try { pool.awaitTermination(1, TimeUnit.SECONDS); }
            catch (InterruptedException e) { interrumpido = true; }
        }
        if (interrumpido) Thread.currentThread().interrupt();
    }
}
