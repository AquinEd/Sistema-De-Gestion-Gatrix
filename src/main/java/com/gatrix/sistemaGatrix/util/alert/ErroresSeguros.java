package com.gatrix.sistemaGatrix.util.alert;

import com.gatrix.sistemaGatrix.security.AccesoDenegadoException;
import com.gatrix.sistemaGatrix.security.SesionInvalidaException;
import org.slf4j.LoggerFactory;
import org.springframework.dao.*;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.UnexpectedRollbackException;

import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.util.*;
import java.util.regex.Pattern;

/** Frontera de presentación. No decide permisos, no reintenta y no altera transacciones. */
public final class ErroresSeguros {
    public enum Tipo { SESION, PERMISO, DUPLICADO, RELACION, DATOS, CONEXION, ESPERA, CONFLICTO, VALIDACION, TECNICO }
    private static final Pattern INTERNO = Pattern.compile(
            "(?is).*(jdbc:|postgres|hibernate|java\\.|org\\.|com\\.|sqlstate|sqlexception|\\b(select|insert|update|delete)\\b|"
            + "[a-z]:[\\\\/]|/(views|users|home|tmp)/|\\.fxml|\\$2[aby]\\$|password|clave_hash|contrase[nñ]a\\s*[:=]|\\bat\\s+\\w+\\.).*");
    private ErroresSeguros() { }

    private static List<Throwable> causas(Throwable error) {
        var resultado = new ArrayList<Throwable>();
        var vistas = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
        var pendientes = new ArrayDeque<Throwable>();
        if (error != null) pendientes.add(error);
        while (!pendientes.isEmpty() && resultado.size() < 64) {
            var causa = pendientes.removeFirst();
            if (!vistas.add(causa)) continue;
            resultado.add(causa);
            if (causa.getCause() != null) pendientes.add(causa.getCause());
            if (causa instanceof SQLException sql && sql.getNextException() != null) pendientes.add(sql.getNextException());
            if (causa instanceof org.springframework.transaction.TransactionSystemException tx
                    && tx.getOriginalException() != null && tx.getOriginalException() != tx)
                pendientes.add(tx.getOriginalException());
        }
        return resultado;
    }

    public static Tipo tipo(Throwable error) {
        var causas = causas(error);
        if (causas.stream().anyMatch(SesionInvalidaException.class::isInstance)) return Tipo.SESION;
        if (causas.stream().anyMatch(AccesoDenegadoException.class::isInstance)) return Tipo.PERMISO;
        var estados = causas.stream().filter(SQLException.class::isInstance).map(SQLException.class::cast)
                .map(SQLException::getSQLState).filter(Objects::nonNull).toList();
        if (estados.stream().anyMatch(s -> s.startsWith("08") || s.equals("40003"))) return Tipo.CONEXION;
        if (estados.contains("23505") || causas.stream().anyMatch(DuplicateKeyException.class::isInstance)) return Tipo.DUPLICADO;
        if (estados.contains("23503")) return Tipo.RELACION;
        if (estados.stream().anyMatch(s -> s.startsWith("23")) || causas.stream().anyMatch(DataIntegrityViolationException.class::isInstance)) return Tipo.DATOS;
        if (estados.stream().anyMatch(s -> s.equals("40001") || s.equals("40P01") || s.equals("55P03"))
                || causas.stream().anyMatch(t -> t instanceof ConcurrencyFailureException
                        || t instanceof jakarta.persistence.PessimisticLockException
                        || t instanceof jakarta.persistence.OptimisticLockException)) return Tipo.CONFLICTO;
        if (estados.contains("57014") || causas.stream().anyMatch(t -> t instanceof QueryTimeoutException || t instanceof SQLTimeoutException
                || t instanceof jakarta.persistence.QueryTimeoutException || t instanceof jakarta.persistence.LockTimeoutException)) return Tipo.ESPERA;
        if (causas.stream().anyMatch(t -> t instanceof DataAccessResourceFailureException || t instanceof CannotCreateTransactionException
                || t instanceof java.sql.SQLNonTransientConnectionException || t instanceof java.sql.SQLTransientConnectionException)) return Tipo.CONEXION;
        // Solo validaciones de aplicación sin causas técnicas; jamás NumberFormatException ni errores JPA.
        if (causas.size() == 1 && validacion(error)) return Tipo.VALIDACION;
        return Tipo.TECNICO;
    }

    private static boolean validacion(Throwable e) {
        if (e == null) return false;
        // IllegalStateException también procede de JPA/JavaFX. Solo estos rechazos locales conocidos son públicos.
        boolean estadoPublico = e.getClass() == IllegalStateException.class && e.getMessage() != null && Set.of(
                "No se puede editar una orden ya finalizada.",
                "No hay un empleado asociado a la sesión actual.",
                "Cierra la operación en curso antes de guardar desde el formulario.").contains(e.getMessage());
        boolean aplicacion = e.getClass() == IllegalArgumentException.class || estadoPublico
                || e.getClass().getPackageName().equals("com.gatrix.sistemaGatrix.model.service") && e instanceof IllegalArgumentException;
        return aplicacion && e.getMessage() != null && e.getMessage().length() <= 600 && !INTERNO.matcher(e.getMessage()).matches();
    }

    public static String mensaje(Throwable error, String alternativa) {
        return switch (tipo(error)) {
            case SESION -> "Tu sesión ya no está disponible. Inicia sesión nuevamente.";
            case PERMISO -> "No tienes permisos para realizar esta operación.";
            case DUPLICADO -> "Ya existe un registro con esos datos. Revisa los datos ingresados.";
            case RELACION -> "El registro está relacionado con otros datos. Actualiza la lista y revisa la selección.";
            case DATOS -> "Revisa los datos ingresados. Alguno no cumple los requisitos del registro.";
            case CONEXION -> "No se pudo conectar con la base de datos. Comprueba la conexión e inténtalo nuevamente.";
            case ESPERA -> "La operación tardó demasiado. Actualiza la lista antes de intentarlo nuevamente.";
            case CONFLICTO -> "Otro usuario está modificando estos datos. Actualiza la lista y revisa los cambios.";
            case VALIDACION -> error.getMessage();
            case TECNICO -> alternativa;
        };
    }

    /** Solo permite corregir si hay prueba de rechazo; una conexión perdida no demuestra rollback. */
    public static boolean rechazoConfirmado(Throwable error) {
        Tipo tipo = tipo(error);
        if (tipo == Tipo.VALIDACION || tipo == Tipo.DUPLICADO || tipo == Tipo.RELACION || tipo == Tipo.DATOS) return true;
        return causas(error).stream().anyMatch(t -> t instanceof UnexpectedRollbackException || t instanceof CannotCreateTransactionException);
    }

    public static String escritura(Throwable error, String operacion) {
        if (rechazoConfirmado(error)) return mensaje(error, "No se guardaron los cambios. Revisa los datos ingresados.");
        return "No se pudo confirmar " + operacion + ". Verifica el registro en el módulo antes de repetir la operación.";
    }

    /** Sin mensajes, valores, rutas, SQL, objetos de negocio ni Throwable como argumento al logger. */
    public static void registrar(String operacion, Throwable error) {
        LoggerFactory.getLogger(ErroresSeguros.class).warn("operacion={} diagnostico={} {}", operacion,
                UUID.randomUUID(), diagnostico(error));
    }

    public static String diagnostico(Throwable error) {
        var salida = new StringBuilder("categoria=").append(tipo(error));
        for (Throwable causa : causas(error)) {
            salida.append(" tipo=").append(causa.getClass().getName());
            if (causa instanceof SQLException sql && sql.getSQLState() != null && sql.getSQLState().matches("[0-9A-Z]{5}"))
                salida.append(" estado=").append(sql.getSQLState());
            Arrays.stream(causa.getStackTrace()).filter(f -> f.getClassName().startsWith("com.gatrix.sistemaGatrix.")
                    && f.getClassName().matches("[\\w.$]+") && f.getMethodName().matches("[\\w$<>]+"))
                    .limit(3).forEach(f -> salida.append(" punto=").append(f.getClassName()).append('#')
                            .append(f.getMethodName()).append(':').append(f.getLineNumber()));
        }
        return salida.toString();
    }
}
