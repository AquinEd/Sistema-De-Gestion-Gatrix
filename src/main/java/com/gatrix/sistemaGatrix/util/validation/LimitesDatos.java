package com.gatrix.sistemaGatrix.util.validation;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

/** Comprueba representabilidad sin redondear, truncar ni modificar el valor recibido. */
public final class LimitesDatos {
    private LimitesDatos() { }

    public static void longitud(String valor, int maximo, String campo) {
        if (valor != null && valor.trim().length() > maximo) {
            throw new IllegalArgumentException(campo + " no debe superar " + maximo + " caracteres.");
        }
    }

    public static boolean decimalExacto(BigDecimal valor, int precision, int escala) {
        if (valor == null) return false;
        BigDecimal exacto = valor.stripTrailingZeros();
        return exacto.scale() <= escala
                && (long) exacto.precision() - exacto.scale() <= precision - escala;
    }

    /** Límite del BCryptPasswordEncoder configurado; no mide caracteres ni tamaño del hash. */
    public static boolean cabeEnBcrypt(String clave) {
        return clave != null && clave.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
