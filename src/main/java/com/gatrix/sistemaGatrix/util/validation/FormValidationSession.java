package com.gatrix.sistemaGatrix.util.validation;

import javafx.animation.PauseTransition;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.control.*;
import javafx.util.Duration;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class FormValidationSession implements AutoCloseable {
    public enum ValidationStrategy { ON_BLUR, REAL_TIME, ON_SUBMIT }

    private record Rule<T extends Control>(String name, Predicate<T> predicate,
                                           ValidationStrategy strategy, boolean optional, int debounceMs, String message) {}
    private static final class Registration<T extends Control> {
        final T control;
        final Rule<T> rule;
        final List<Runnable> cleanup = new ArrayList<>();
        Registration(T control, Rule<T> rule) { this.control = control; this.rule = rule; }
        void dispose() { cleanup.forEach(Runnable::run); cleanup.clear(); }
    }

    private final Map<Control, Registration<?>> fieldRegistry = new LinkedHashMap<>();
    private final Map<Control, PauseTransition> debounceTimers = new HashMap<>();
    private final List<Runnable> extraCleanup = new ArrayList<>();
    private final Map<Control, BooleanSupplier> neutralWhenValid = new HashMap<>();
    private record InlineMessage(Label label, Supplier<String> message) {}
    private final Map<Control, InlineMessage> inlineMessages = new HashMap<>();
    private final Set<Control> revealed = new HashSet<>();
    private boolean closed;

    public <T extends Control> void validateOnBlur(T control, String name, Predicate<T> predicate) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.ON_BLUR, false, 0, "Verifica este campo."));
    }
    public <T extends Control> void validateOnInput(T control, String name, Predicate<T> predicate) {
        validateOnInput(control, name, predicate, 300);
    }
    public <T extends Control> void validateOnInput(T control, String name, Predicate<T> predicate, int debounceMs) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.REAL_TIME, false, debounceMs, "Formato o valor inválido."));
    }
    public <T extends Control> void validateOnSubmit(T control, String name, Predicate<T> predicate) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.ON_SUBMIT, false, 0, "Verifica este campo."));
    }
    public <T extends Control> void validateOptional(T control, String name, Predicate<T> predicate) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.ON_SUBMIT, true, 0, "El valor ingresado no tiene un formato válido."));
    }

    public <T extends Control> void validateOnBlur(T control, String name, Predicate<T> predicate, String message) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.ON_BLUR, false, 0, message));
    }
    public <T extends Control> void validateOnInput(T control, String name, Predicate<T> predicate, String message) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.REAL_TIME, false, 300, message));
    }
    public <T extends Control> void validateOnSubmit(T control, String name, Predicate<T> predicate, String message) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.ON_SUBMIT, false, 0, message));
    }
    public <T extends Control> void validateOptional(T control, String name, Predicate<T> predicate, String message) {
        register(control, new Rule<>(name, predicate, ValidationStrategy.ON_SUBMIT, true, 0, message));
    }

    public void neutralWhenValid(Control control, BooleanSupplier condition) {
        requireOpen();
        if (!fieldRegistry.containsKey(control)) throw new IllegalArgumentException("Registra el control primero.");
        neutralWhenValid.put(control, Objects.requireNonNull(condition));
    }

    /** Opt-in presentation: reveal on blur/submit, then reuse the existing input debounce. */
    public void showMessageBelow(Control control, Label label, Supplier<String> message) {
        requireOpen();
        Registration<?> registration = fieldRegistry.get(control);
        if (registration == null) throw new IllegalArgumentException("Registra el control primero.");
        inlineMessages.put(control, new InlineMessage(Objects.requireNonNull(label), Objects.requireNonNull(message)));
        label.setLabelFor(control);
        label.setText("");
        label.setVisible(false); // Keep its managed space to avoid layout jumps.
        observe(control.focusedProperty(), (obs, wasFocused, focused) -> {
            if (!focused && wasFocused) {
                PauseTransition timer = debounceTimers.get(control);
                if (timer != null) timer.stop();
                validateRegistration(registration);
            }
        });
    }

    private boolean isEmpty(Control control) {
        if (control instanceof TextInputControl input) return input.getText() == null || input.getText().isBlank();
        if (control instanceof ComboBox<?> combo) return combo.getValue() == null;
        if (control instanceof DatePicker dp) return dp.getValue() == null;
        if (control instanceof ListView<?> list) return list.getSelectionModel().getSelectedItems().isEmpty();
        return false;
    }

    public <T> void observe(ObservableValue<T> property, ChangeListener<? super T> listener) {
        requireOpen();
        property.addListener(listener);
        extraCleanup.add(() -> property.removeListener(listener));
    }

    public <T> void observeList(ObservableList<T> items, ListChangeListener<? super T> listener) {
        requireOpen();
        items.addListener(listener);
        extraCleanup.add(() -> items.removeListener(listener));
    }

    private <T extends Control> void register(T control, Rule<T> rule) {
        requireOpen();
        Objects.requireNonNull(control, "control");
        Objects.requireNonNull(rule.predicate(), "predicate");
        Registration<?> old = fieldRegistry.remove(control);
        if (old != null) {
            old.dispose();
            PauseTransition oldTimer = debounceTimers.remove(control);
            if (oldTimer != null) oldTimer.stop();
        }
        Registration<T> registration = new Registration<>(control, rule);
        fieldRegistry.put(control, registration);
        attachListener(registration);
    }

    private <T extends Control> void attachListener(Registration<T> registration) {
        T control = registration.control;
        switch (registration.rule.strategy()) {
            case ON_BLUR -> {
                ChangeListener<Boolean> listener = (obs, oldV, focused) -> {
                    if (!focused) validateRegistration(registration);
                };
                control.focusedProperty().addListener(listener);
                registration.cleanup.add(() -> control.focusedProperty().removeListener(listener));
            }
            case REAL_TIME -> {
                PauseTransition timer = new PauseTransition(Duration.millis(registration.rule.debounceMs()));
                timer.setOnFinished(e -> {
                    if (!closed && (!inlineMessages.containsKey(control) || revealed.contains(control)))
                        validateRegistration(registration);
                });
                debounceTimers.put(control, timer);
                if (control instanceof TextField tf) {
                    ChangeListener<String> listener = (obs, oldV, newV) -> timer.playFromStart();
                    tf.textProperty().addListener(listener);
                    registration.cleanup.add(() -> tf.textProperty().removeListener(listener));
                } else if (control instanceof TextArea ta) {
                    ChangeListener<String> listener = (obs, oldV, newV) -> timer.playFromStart();
                    ta.textProperty().addListener(listener);
                    registration.cleanup.add(() -> ta.textProperty().removeListener(listener));
                } else if (control instanceof ComboBox<?> cb) {
                    ChangeListener<Object> listener = (obs, oldV, newV) -> timer.playFromStart();
                    cb.valueProperty().addListener(listener);
                    registration.cleanup.add(() -> cb.valueProperty().removeListener(listener));
                } else if (control instanceof DatePicker dp) {
                    ChangeListener<java.time.LocalDate> listener = (obs, oldV, newV) -> timer.playFromStart();
                    dp.valueProperty().addListener(listener);
                    registration.cleanup.add(() -> dp.valueProperty().removeListener(listener));
                }
            }
            case ON_SUBMIT -> { }
        }
    }

    private <T extends Control> boolean validateRegistration(Registration<T> r) {
        Control control = r.control;
        revealed.add(control);
        boolean optionalEmpty = r.rule.optional() && isEmpty(control);
        boolean valid;
        if (optionalEmpty) valid = true;
        else {
            try { valid = r.rule.predicate().test(r.control); }
            catch (RuntimeException ex) { valid = false; }
        }
        InlineMessage inline = inlineMessages.get(control);
        if (inline != null) {
            inline.label().setText(valid ? "" : inline.message().get());
            inline.label().setVisible(!valid);
        }
        control.getStyleClass().removeAll(FormValidator.ERROR_CLASS,
                FormValidator.VALID_CLASS, FormValidator.WARNING_CLASS);
        if (!valid) {
            control.getStyleClass().add(r.rule.optional()
                    ? FormValidator.WARNING_CLASS : FormValidator.ERROR_CLASS);
            return false;
        }
        boolean neutral = optionalEmpty;
        BooleanSupplier condition = neutralWhenValid.get(control);
        if (condition != null) {
            try { neutral = neutral || condition.getAsBoolean(); }
            catch (RuntimeException ignored) {}
        }
        if (!neutral) control.getStyleClass().add(FormValidator.VALID_CLASS);
        return true;
    }

    public FormValidator.ValidationResult validateAll() {
        requireOpen();
        return validateRegistrations(new ArrayList<>(fieldRegistry.values()));
    }

    public FormValidator.ValidationResult validateFields(Control... controls) {
        requireOpen();
        List<Registration<?>> selected = new ArrayList<>();
        for (Control control : controls) {
            Registration<?> registration = fieldRegistry.get(control);
            if (registration != null) selected.add(registration);
        }
        return validateRegistrations(selected);
    }

    private FormValidator.ValidationResult validateRegistrations(List<Registration<?>> registrations) {
        List<FormValidator.FieldError> errors = new ArrayList<>();
        List<FormValidator.FieldError> warnings = new ArrayList<>();
        for (Registration<?> registration : registrations) {
            if (!validateRegistration(registration)) {
                FormValidator.FieldError detail = new FormValidator.FieldError(
                        registration.control, registration.rule.name(),
                        registration.rule.message());
                (registration.rule.optional() ? warnings : errors).add(detail);
            }
        }
        return new FormValidator.ValidationResult(errors, warnings);
    }

    public boolean isRegistered(Control control) { return fieldRegistry.containsKey(control); }
    public void clearStyles() {
        inlineMessages.keySet().forEach(control -> {
            PauseTransition timer = debounceTimers.get(control);
            if (timer != null) timer.stop();
        });
        revealed.clear();
        inlineMessages.values().forEach(inline -> {
            inline.label().setText("");
            inline.label().setVisible(false);
        });
        for (Control control : fieldRegistry.keySet()) {
            control.getStyleClass().removeAll(FormValidator.ERROR_CLASS,
                    FormValidator.VALID_CLASS, FormValidator.WARNING_CLASS);
        }
    }

    private void requireOpen() {
        if (closed) throw new IllegalStateException("La sesión de validación está cerrada.");
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        for (PauseTransition timer : debounceTimers.values()) { timer.stop(); timer.setOnFinished(null); }
        debounceTimers.clear();
        for (Registration<?> registration : fieldRegistry.values()) registration.dispose();
        clearStyles();
        fieldRegistry.clear();
        neutralWhenValid.clear();
        inlineMessages.clear();
        for (Runnable cleanup : extraCleanup) cleanup.run();
        extraCleanup.clear();
    }
}
