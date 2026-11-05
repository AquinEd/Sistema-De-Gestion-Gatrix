package com.gatrix.sistemaGatrix.util.validation;

import javafx.scene.control.*;
import java.util.*;
import java.util.function.Predicate;

public final class FormValidator {

    private FormValidator() {}

    public static final String ERROR_CLASS = "field-error";
    public static final String VALID_CLASS = "field-valid";
    public static final String WARNING_CLASS = "field-warning";

    public record FieldError(Control control, String fieldName, String message) {}

    public static final class ValidationResult {
        private final List<FieldError> errors;
        private final List<FieldError> warnings;

        public ValidationResult(List<FieldError> errors, List<FieldError> warnings) {
            this.errors = List.copyOf(errors);
            this.warnings = List.copyOf(warnings);
        }

        public boolean isValid() { return errors.isEmpty(); }
        public boolean hasErrors() { return !errors.isEmpty(); }
        public boolean hasWarnings() { return !warnings.isEmpty(); }
        public List<String> getErrorMessages() { return formatMessages(errors); }
        public List<String> getWarningMessages() { return formatMessages(warnings); }
        private static List<String> formatMessages(List<FieldError> source) {
            return source.stream().map(e -> e.fieldName() + ": " + e.message()).toList();
        }

        public List<FieldError> getErrors() { return errors; }
        public List<FieldError> getWarnings() { return warnings; }

        public void showErrors() {
            errors.forEach(e -> mark(e.control(), ERROR_CLASS));
            warnings.forEach(w -> mark(w.control(), WARNING_CLASS));
            if (!errors.isEmpty()) errors.get(0).control().requestFocus();
            else if (!warnings.isEmpty()) warnings.get(0).control().requestFocus();
        }

        private static void mark(Control control, String style) {
            control.getStyleClass().removeAll(ERROR_CLASS, VALID_CLASS, WARNING_CLASS);
            control.getStyleClass().add(style);
        }
    }

    public static Predicate<TextField> notEmpty() {
        return tf -> ValidationUtils.notEmpty(tf.getText());
    }

    public static Predicate<TextField> contieneLetra() {
        return tf -> tf.getText() != null
                && tf.getText().codePoints().anyMatch(Character::isLetter);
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