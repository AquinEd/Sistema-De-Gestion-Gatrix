package com.gatrix.sistemaGatrix.util.concurrent;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.concurrent.Task;
import com.gatrix.sistemaGatrix.util.alert.ErroresSeguros;

import java.util.concurrent.Callable;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/** Una ranura por recorrido de UI. Solo se usa desde FX; el Callable no toca controles. */
public final class FxRequest implements AutoCloseable {
    private final FxExecutor executor;
    private final ReadOnlyBooleanWrapper busy = new ReadOnlyBooleanWrapper();
    private Task<?> actual;
    private boolean cerrada;
    private boolean escribiendo;
    private long revision;

    public FxRequest(FxExecutor executor) { this.executor = executor; }
    public ReadOnlyBooleanProperty busyProperty() { return busy.getReadOnlyProperty(); }
    public boolean isBusy() { return busy.get(); }

    /** La lectura anterior pierde sus callbacks; cancelar no significa cancelar SQL. */
    public <T> void read(Callable<T> trabajo, Consumer<T> presentar, Consumer<Throwable> error) {
        exigirFx();
        if (cerrada) return;
        if (escribiendo) throw new IllegalStateException("Hay una escritura pendiente de confirmación.");
        invalidar();
        submit(trabajo, resultado -> {
            try { presentar.accept(resultado); }
            catch (RuntimeException e) {
                ErroresSeguros.registrar("presentar-lectura", e);
                error.accept(e);
            }
        }, error, false);
    }

    /** No cancela ni sustituye una escritura ya enviada. */
    public <T> boolean write(Callable<T> trabajo, Consumer<T> confirmado, Consumer<Throwable> error) {
        exigirFx();
        if (cerrada || isBusy()) return false;
        submit(trabajo, confirmado, error, true);
        return true;
    }

    private <T> void submit(Callable<T> trabajo, Consumer<T> presentar, Consumer<Throwable> error, boolean escritura) {
        long version = ++revision;
        var autorizado = executor.conIdentidad(trabajo);
        var identidad = executor.mismaIdentidad();
        Task<T> task = new Task<>() { @Override protected T call() throws Exception { return autorizado.call(); } };
        actual = task;
        busy.set(true);
        escribiendo = escritura;
        if (escritura) executor.comenzarEscritura();
        task.setOnSucceeded(e -> {
            if (cerrada || version != revision) return;
            actual = null;
            if (!escritura && !identidad.getAsBoolean()) { terminar(task, version, false); return; }
            // El callback distingue fallo de presentación de fallo de servicio.
            try { presentar.accept(task.getValue()); }
            finally { terminar(task, version, escritura); }
        });
        task.setOnFailed(e -> {
            if (cerrada || version != revision) return;
            actual = null;
            if (!escritura && !identidad.getAsBoolean()) { terminar(task, version, false); return; }
            ErroresSeguros.registrar(escritura ? "escritura-fx" : "lectura-fx", task.getException());
            try { error.accept(task.getException()); }
            finally { terminar(task, version, escritura); }
        });
        try { executor.execute(task); }
        catch (RejectedExecutionException e) {
            actual = null;
            try { error.accept(e); }
            finally { terminar(task, version, escritura); }
        }
    }

    private void terminar(Task<?> task, long version, boolean escritura) {
        if (version == revision) escribiendo = false;
        if (version == revision) busy.set(false);
        if (escritura) executor.terminarEscritura();
        limpiar(task);
    }

    private static void limpiar(Task<?> task) {
        task.setOnSucceeded(null); task.setOnFailed(null); task.setOnCancelled(null);
    }

    private void invalidar() {
        revision++;
        if (actual != null) {
            limpiar(actual);
            actual.cancel(false);
            executor.retirar(actual);
            actual = null;
        }
    }

    public void discard() {
        exigirFx();
        if (escribiendo) return;
        invalidar();
        busy.set(false);
    }

    /** Solo para lecturas. Las escrituras deben conservar el callback de confirmación. */
    @Override public void close() {
        exigirFx();
        if (escribiendo) return;
        cerrada = true;
        invalidar();
        busy.set(false);
    }

    private static void exigirFx() {
        if (!Platform.isFxApplicationThread()) throw new IllegalStateException("La operación de UI requiere el hilo JavaFX.");
    }
}
