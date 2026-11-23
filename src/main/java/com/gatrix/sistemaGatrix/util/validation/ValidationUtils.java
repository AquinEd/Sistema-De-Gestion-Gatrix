package com.gatrix.sistemaGatrix.util.validation;

import javafx.scene.control.Control;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;

import java.time.format.DateTimeFormatter;
import java.util.function.Predicate;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

public final class ValidationUtils {

    private ValidationUtils() {}

    private static final Pattern DNI_PATTERN = Pattern.compile("^[0-9]{8}$");
    private static final Pattern RUC_PATTERN = Pattern.compile("^[0-9]{11}$");
    private static final Pattern CE_PATTERN = Pattern.compile("^.+$");
    private static final Pattern PLACA_PATTERN = Pattern.compile("^[A-Z]{3}-[0-9]{3}$");
    private static final Pattern TELEFONO_PATTERN = Pattern.compile("^9[0-9]{8}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern NOMBRE_PATTERN = Pattern.compile("^[A-Za-zÁÉÍÓÚáéíóúÑñ\\s]{2,150}$");
    private static final Pattern NUMERIC_PATTERN = Pattern.compile("^[0-9]+$");
    private static final Pattern DECIMAL_PATTERN = Pattern.compile("^[0-9]+(\\.[0-9]{1,2})?$");
    public static final DateTimeFormatter FECHA_HORA_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public static final DateTimeFormatter HORA_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    public static boolean isValidDni(String value) {
        return value != null && DNI_PATTERN.matcher(value).matches();
    }

    public static boolean isValidRuc(String value) {
        return value != null && RUC_PATTERN.matcher(value).matches();
    }

    public static boolean isValidCe(String value) {
        return value != null && CE_PATTERN.matcher(value).matches();
    }

    public static boolean isValidDocumento(String tipoDocumento, String nroDocumento) {
        if (tipoDocumento == null || nroDocumento == null) return false;
        return switch (tipoDocumento) {
            case "DNI" -> isValidDni(nroDocumento);
            case "RUC" -> isValidRuc(nroDocumento);
            case "CE" -> isValidCe(nroDocumento);
            default -> false;
        };
    }

    public static boolean isValidPlaca(String value) {
        return value != null && PLACA_PATTERN.matcher(value.toUpperCase()).matches();
    }

    public static boolean isValidTelefono(String value) {
        return value != null && TELEFONO_PATTERN.matcher(value).matches();
    }

    public static boolean isValidEmail(String value) {
        return value != null && EMAIL_PATTERN.matcher(value).matches();
    }

    public static boolean isValidNombre(String value) {
        return value != null && NOMBRE_PATTERN.matcher(value).matches();
    }

    public static boolean notEmpty(Control control) {
        if (control == null) return false;

        if (control instanceof TextField tf) {
            return tf.getText() != null && !tf.getText().trim().isEmpty();
        }
        if (control instanceof javafx.scene.control.ComboBox<?> cb) {
            return cb.getValue() != null;
        }
        if (control instanceof javafx.scene.control.TextArea ta) {
            return ta.getText() != null && !ta.getText().trim().isEmpty();
        }
        if (control instanceof javafx.scene.control.ListView<?> lv) {
            return !lv.getSelectionModel().getSelectedItems().isEmpty();
        }
        return true;
    }

    public static boolean notEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean isPositive(Number value) {
        return value != null && value.doubleValue() > 0;
    }

    public static boolean isNonNegative(Number value) {
        return value != null && value.doubleValue() >= 0;
    }

    public static ValidationResult validateFacturaRequiereRuc(String tipoComprobante, String tipoDocumentoCliente) {
        if ("FACTURA".equals(tipoComprobante) && !"RUC".equals(tipoDocumentoCliente)) {
            return ValidationResult.invalid("Solo se puede emitir FACTURA cuando el cliente tiene RUC.");
        }
        return ValidationResult.valid();
    }

    public static ValidationResult validateFechasOrden(java.time.LocalDateTime ingreso, java.time.LocalDateTime entrega) {
        if (entrega != null && ingreso != null && entrega.isBefore(ingreso)) {
            return ValidationResult.invalid("La fecha de entrega no puede ser anterior a la de ingreso.");
        }
        return ValidationResult.valid();
    }

    public static ValidationResult validateTotalNoNegativo(Number total) {
        if (total == null || total.doubleValue() < 0) {
            return ValidationResult.invalid("El total no puede ser negativo.");
        }
        return ValidationResult.valid();
    }

    private static void resetField(TextField field) {
        field.setTextFormatter(null);
    }

    /** Rechaza la edición completa; una precarga explícita conserva históricos sin recortarlos. */
    public static void applyLengthLimit(TextField field, int maximum, BooleanSupplier loading) {
        field.setTextFormatter(new TextFormatter<String>(change -> {
            if (!change.isContentChange() || loading.getAsBoolean()) return change;
            if (change.getControlNewText().length() <= maximum) return change;
            // Un histórico excesivo puede borrarse parcialmente para corregirlo.
            return change.getText().isEmpty()
                    && change.getControlNewText().length() < change.getControlText().length() ? change : null;
        }));
    }

    public static String formatearPlaca(String texto) {
        if (texto == null || texto.isEmpty()) return "";

        StringBuilder caracteres = new StringBuilder(6);
        String mayusculas = texto.toUpperCase(java.util.Locale.ROOT);
        for (int i = 0; i < mayusculas.length() && caracteres.length() < 6; i++) {
            char c = mayusculas.charAt(i);
            if (caracteres.length() < 3 && c >= 'A' && c <= 'Z') {
                caracteres.append(c);
            } else if (caracteres.length() >= 3 && c >= '0' && c <= '9') {
                caracteres.append(c);
            }
        }

        if (caracteres.length() <= 3) return caracteres.toString();
        return caracteres.substring(0, 3) + "-" + caracteres.substring(3);
    }

    public static void applyPlacaMask(TextField field) {
        field.setTextFormatter(new TextFormatter<String>(change -> {
            if (!change.isContentChange()) return change;

            String propuesto = change.getControlNewText();
            String normalizado = formatearPlaca(propuesto);
            if (normalizado.equals(propuesto)) return change;

            int originalCaret = Math.max(0, Math.min(change.getCaretPosition(), propuesto.length()));
            String prefijo = propuesto.substring(0, originalCaret);
            int cursor = Math.min(formatearPlaca(prefijo).length(), normalizado.length());

            change.setRange(0, change.getControlText().length());
            change.setText(normalizado);
            change.setCaretPosition(cursor);
            change.setAnchor(cursor);
            return change;
        }));
    }

    public static void applyPlacaMask(TextField field, FormValidationSession session) {
        applyPlacaMask(field);
    }

    public static void applyNumericMask(TextField field, int maxLength) {
        field.setTextFormatter(new TextFormatter<String>(change -> {
            if (!change.isContentChange()) return change;
            String entrada = change.getText();
            String digitos = entrada.replaceAll("\\D", "");
            if (!digitos.equals(entrada)) {
                if (digitos.isEmpty()) return null;
                change.setText(digitos);
                int fin = change.getRangeStart() + digitos.length();
                change.selectRange(fin, fin);
            }
            return change.getControlNewText().length() <= maxLength ? change : null;
        }));
    }

    /** Cantidades: rechaza la edición completa sin reinterpretar signos ni separadores. */
    public static void applyIntegerMask(TextField field, int maxLength) {
        field.setTextFormatter(new TextFormatter<String>(change ->
                change.getControlNewText().matches("[0-9]{0," + maxLength + "}") ? change : null));
    }

    public static void applyTelefonoMask(TextField field) {
        applyNumericMask(field, 9);
    }

    public static void applyDniMask(TextField field) {
        applyNumericMask(field, 8);
    }

    public static void applyRucMask(TextField field) {
        applyNumericMask(field, 11);
    }

    public static void applyCeMask(TextField field) {
        TextFormatter<String> formatter = new TextFormatter<>(change -> {
            if (change.getControlNewText().length() <= 15) {
                return change;
            }
            return null;
        });
        field.setTextFormatter(formatter);
    }

    public static final class ValidationResult {
        private final boolean valid;
        private final String message;

        private ValidationResult(boolean valid, String message) {
            this.valid = valid;
            this.message = message;
        }

        public static ValidationResult valid() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult invalid(String message) {
            return new ValidationResult(false, message);
        }

        public boolean isValid() {
            return valid;
        }

        public String getMessage() {
            return message;
        }
    }

    public static final Predicate<String> DNI_VALIDATOR = ValidationUtils::isValidDni;
    public static final Predicate<String> RUC_VALIDATOR = ValidationUtils::isValidRuc;
    public static final Predicate<String> CE_VALIDATOR = ValidationUtils::isValidCe;
    public static final Predicate<String> PLACA_VALIDATOR = ValidationUtils::isValidPlaca;
    public static final Predicate<String> TELEFONO_VALIDATOR = ValidationUtils::isValidTelefono;
    public static final Predicate<String> EMAIL_VALIDATOR = ValidationUtils::isValidEmail;
    public static final Predicate<String> NOMBRE_VALIDATOR = ValidationUtils::isValidNombre;
    public static final Predicate<String> NOT_EMPTY = ValidationUtils::notEmpty;

    public static java.util.function.BiPredicate<String, String> documentoValidator() {
        return ValidationUtils::isValidDocumento;
    }
}
