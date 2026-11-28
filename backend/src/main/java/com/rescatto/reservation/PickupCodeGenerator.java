package com.rescatto.reservation;

import java.security.SecureRandom;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;

/**
 * Genera el código de recogida: 6 caracteres de un alfabeto de 31 (sin 0/O ni 1/I/L, que se confunden
 * al dictarlos). Son 31^6 ≈ 887 millones de combinaciones. Usa SecureRandom: no es predecible.
 */
@Component
public class PickupCodeGenerator {

    public static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    public static final int LENGTH = 6;
    private static final int MAX_TRIES = 10;

    private final SecureRandom random = new SecureRandom();

    public String next() {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int position = 0; position < LENGTH; position++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    /** Genera un código que {@code isTaken} no rechace. La colisión es rarísima; se reintenta unas veces. */
    public String nextAvailable(Predicate<String> isTaken) {
        for (int attempt = 0; attempt < MAX_TRIES; attempt++) {
            String candidate = next();
            if (!isTaken.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No se pudo generar un código de recogida único.");
    }

    /** Normaliza lo que escribe el negocio: mayúsculas y sin espacios ni guiones. */
    public static String normalize(String typed) {
        return typed == null ? "" : typed.trim().toUpperCase().replaceAll("[\\s-]", "");
    }
}
