package com.gatrix.sistemaGatrix.util;

import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.TextField;
import javafx.util.Duration;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

public final class FormValidator {

    private FormValidator() {}

    public static final String ERROR_CLASS = "field-error";
    public static final String VALID_CLASS = "field-valid";
    public static final String WARNING_CLASS = "field-warning";
    public static final String BASE_FIELD_CLASSES = "text-field password-field combo-box text-area list-view";

    public static final class FieldConfig<T extends Control> {
        final T control;
        final String fieldName;
        final Predicate<T> validator;
        final ValidationStrategy strategy;
        final boolean isOptional;
        final int debounceMs;

        private FieldConfig(Builder<T> b) {
            this.control = b.control;
            this.fieldName = b.fieldName;
            this.validator = b.validator;
            this.strategy = b.strategy;
            this.isOptional = b.isOptional;
            this.debounceMs = b.debounceMs;
        }

        public static <T extends Control> Builder<T> builder(T control, String fieldName) {
            return new Builder<>(control, fieldName);
        }

        public static class Builder<T extends Control> {
            final T control;
            final String fieldName;
            Predicate<T> validator = c -> true;
            ValidationStrategy strategy = ValidationStrategy.ON_SUBMIT;
            boolean isOptional = false;
            int debounceMs = 300;

            Builder(T control, String fieldName) {
                this.control = control;
                this.fieldName = fieldName;
            }

            public Builder<T> validator(Predicate<T> validator) {
                this.validator = validator;
                return this;
            }

            public Builder<T> strategy(ValidationStrategy strategy) {
                this.strategy = strategy;
                return this;
            }

            public Builder<T> optional(boolean optional) {
                this.isOptional = optional;
                return this;
            }

            public Builder<T> debounceMs(int ms) {
                this.debounceMs = ms;
                return this;
            }

            public FieldConfig<T> build() {
                return new FieldConfig<>(this);
            }
        }
    }

    public enum ValidationStrategy {
        ON_BLUR,
        REAL_TIME,
        ON_SUBMIT
    }

    public static <T extends Control> void validateOnBlur(T control, String fieldName, Predicate<T> validator) {
        register(FieldConfig.builder(control, fieldName)
                .validator(validator)
                .strategy(ValidationStrategy.ON_BLUR)
                .build());
    }

    public static <T extends Control> void validateOnInput(T control, String fieldName, Predicate<T> validator) {
        validateOnInput(control, fieldName, validator, 300);
    }

    public static <T extends Control> void validateOnInput(T control, String fieldName, Predicate<T> validator, int debounceMs) {
        register(FieldConfig.builder(control, fieldName)
                .validator(validator)
                .strategy(ValidationStrategy.REAL_TIME)
                .debounceMs(debounceMs)
                .build());
    }

    public static <T extends Control> void validateOptional(T control, String fieldName, Predicate<T> validator) {
        register(FieldConfig.builder(control, fieldName)
                .validator(validator)
                .strategy(ValidationStrategy.ON_SUBMIT)
                .optional(true)
                .build());
    }

    public static <T extends Control> void validateOnSubmit(T control, String fieldName, Predicate<T> validator) {
        register(FieldConfig.builder(control, fieldName)
                .validator(validator)
                .strategy(ValidationStrategy.ON_SUBMIT)
                .build());
    }

    private static final Map<Control, FieldConfig<?>> FIELD_REGISTRY = new LinkedHashMap<>();
    private static final Map<Control, PauseTransition> DEBOUNCE_TIMERS = new WeakHashMap<>();

    private static <T extends Control> void register(FieldConfig<T> config) {
        FIELD_REGISTRY.put(config.control, config);
        attachListener(config);
    }

    private static <T extends Control> void attachListener(FieldConfig<T> config) {
        T control = config.control;

        switch (config.strategy) {
            case ON_BLUR -> {
                control.focusedProperty().addListener((obs, oldVal, newVal) -> {
                    if (!newVal) {
                        validateField(config);
                    }
                });
            }
            case REAL_TIME -> {
                PauseTransition pause = new PauseTransition(Duration.millis(config.debounceMs));
                DEBOUNCE_TIMERS.put(control, pause);
                if (control instanceof TextField tf) {
                    tf.textProperty().addListener((obs, oldVal, newVal) -> {
                        pause.playFromStart();
                    });
                } else if (control instanceof javafx.scene.control.ComboBox<?> cb) {
                    cb.valueProperty().addListener((obs, oldVal, newVal) -> {
                        pause.playFromStart();
                    });
                } else if (control instanceof javafx.scene.control.TextArea ta) {
                    ta.textProperty().addListener((obs, oldVal, newVal) -> {
                        pause.playFromStart();
                    });
                }
                pause.setOnFinished(e -> validateField(config));
            }
            case ON_SUBMIT -> {}
        }
    }

    private static <T extends Control> ValidationUtils.ValidationResult validateField(FieldConfig<T> config) {
        boolean valid = config.validator.test(config.control);
        applyStyle(config.control, valid, config.isOptional);
        return valid ? ValidationUtils.ValidationResult.valid()
                     : ValidationUtils.ValidationResult.invalid(config.fieldName + " inválido");
    }

    private static void applyStyle(Control control, boolean valid, boolean isOptional) {
        control.getStyleClass().removeAll(ERROR_CLASS, VALID_CLASS, WARNING_CLASS);

        if (valid) {
            control.getStyleClass().add(VALID_CLASS);
        } else {
            if (isOptional) {
                control.getStyleClass().add(WARNING_CLASS);
            } else {
                control.getStyleClass().add(ERROR_CLASS);
            }
        }
    }

    public static final class ValidationResult {
        private final boolean valid;
        private final List<FieldError> errors;
        private final List<FieldError> warnings;

        private ValidationResult(boolean valid, List<FieldError> errors, List<FieldError> warnings) {
            this.valid = valid;
            this.errors = Collections.unmodifiableList(errors);
            this.warnings = Collections.unmodifiableList(warnings);
        }

        public static ValidationResult valid() {
            return new ValidationResult(true, List.of(), List.of());
        }

        public static ValidationResult invalid(List<FieldError> errors, List<FieldError> warnings) {
            return new ValidationResult(false, errors, warnings);
        }

        public boolean isValid() {
            return valid;
        }

        public List<FieldError> getErrors() {
            return errors;
        }

        public List<FieldError> getWarnings() {
            return warnings;
        }

        public boolean hasErrors() {
            return !errors.isEmpty();
        }

        public boolean hasWarnings() {
            return !warnings.isEmpty();
        }

        public void showErrors() {
            for (FieldError e : errors) {
                applyStyle(e.control(), false, false);
            }
            for (FieldError w : warnings) {
                applyStyle(w.control(), false, true);
            }

            if (!errors.isEmpty()) {
                errors.get(0).control().requestFocus();
            } else if (!warnings.isEmpty()) {
                warnings.get(0).control().requestFocus();
            }
        }
    }

    public record FieldError(Control control, String fieldName, String message) {}

    public static ValidationResult validateAll() {
        List<FieldError> errors = new ArrayList<>();
        List<FieldError> warnings = new ArrayList<>();

        for (Map.Entry<Control, FieldConfig<?>> entry : FIELD_REGISTRY.entrySet()) {
            FieldConfig<?> config = entry.getValue();
            @SuppressWarnings("unchecked")
            ValidationUtils.ValidationResult result = validateField(config);

            if (!result.isValid()) {
                if (config.isOptional) {
                    warnings.add(new FieldError(config.control, config.fieldName, result.getMessage()));
                } else {
                    errors.add(new FieldError(config.control, config.fieldName, result.getMessage()));
                }
            }
        }

        for (Map.Entry<Control, FieldConfig<?>> entry : FIELD_REGISTRY.entrySet()) {
            FieldConfig<?> config = entry.getValue();
            boolean hasError = errors.stream().anyMatch(e -> e.control() == config.control);
            boolean hasWarning = warnings.stream().anyMatch(w -> w.control() == config.control);
            if (!hasError && !hasWarning) {
                applyStyle(config.control, true, false);
            }
        }

        return errors.isEmpty() ? ValidationResult.valid()
                                 : ValidationResult.invalid(errors, warnings);
    }

    public static ValidationResult validateFields(Control... controls) {
        List<FieldError> errors = new ArrayList<>();
        List<FieldError> warnings = new ArrayList<>();

        for (Control control : controls) {
            FieldConfig<?> config = FIELD_REGISTRY.get(control);
            if (config == null) continue;

            @SuppressWarnings("unchecked")
            ValidationUtils.ValidationResult result = validateField(config);

            if (!result.isValid()) {
                if (config.isOptional) {
                    warnings.add(new FieldError(config.control, config.fieldName, result.getMessage()));
                } else {
                    errors.add(new FieldError(config.control, config.fieldName, result.getMessage()));
                }
            }
        }

        return errors.isEmpty() ? ValidationResult.valid()
                                 : ValidationResult.invalid(errors, warnings);
    }

    public static void clear() {
        for (Control control : FIELD_REGISTRY.keySet()) {
            control.getStyleClass().removeAll(ERROR_CLASS, VALID_CLASS, WARNING_CLASS);
        }
        FIELD_REGISTRY.clear();
        DEBOUNCE_TIMERS.values().forEach(PauseTransition::stop);
        DEBOUNCE_TIMERS.clear();
    }

    public static void clearStyles() {
        for (Control control : FIELD_REGISTRY.keySet()) {
            control.getStyleClass().removeAll(ERROR_CLASS, VALID_CLASS, WARNING_CLASS);
        }
    }

    public static boolean isRegistered(Control control) {
        return FIELD_REGISTRY.containsKey(control);
    }

    public static FieldConfig<?> getConfig(Control control) {
        return FIELD_REGISTRY.get(control);
    }

    public static Predicate<TextField> notEmpty() {
        return tf -> ValidationUtils.notEmpty(tf.getText());
    }

    public static Predicate<TextField> email() {
        return tf -> ValidationUtils.isValidEmail(tf.getText());
    }

    public static Predicate<TextField> dni() {
        return tf -> ValidationUtils.isValidDni(tf.getText());
    }

    public static Predicate<TextField> ruc() {
        return tf -> ValidationUtils.isValidRuc(tf.getText());
    }

    public static Predicate<TextField> placa() {
        return tf -> ValidationUtils.isValidPlaca(tf.getText());
    }

    public static Predicate<TextField> telefono() {
        return tf -> ValidationUtils.isValidTelefono(tf.getText());
    }

    public static <T> Predicate<javafx.scene.control.ComboBox<T>> selected() {
        return cb -> cb.getValue() != null;
    }

    public static <T> Predicate<javafx.scene.control.ListView<T>> selectionNotEmpty() {
        return lv -> !lv.getSelectionModel().getSelectedItems().isEmpty();
    }

    public static <T> Predicate<TextField> documentoSegunTipo(javafx.scene.control.ComboBox<T> tipoDocCombo) {
        return tf -> {
            T tipo = tipoDocCombo.getValue();
            String tipoStr = (tipo != null) ? tipo.toString() : null;
            String nro = tf.getText();
            return ValidationUtils.isValidDocumento(tipoStr, nro);
        };
    }
}