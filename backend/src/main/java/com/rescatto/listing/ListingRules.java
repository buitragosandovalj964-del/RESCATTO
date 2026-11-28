package com.rescatto.listing;

import com.rescatto.common.error.ApiException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * Reglas de negocio que cruzan campos de una publicación (precios y ventana de recogida).
 * Es una clase pura (sin Spring ni BD) para poder probarla de forma unitaria.
 */
public final class ListingRules {

    /** Los excedentes son de corto plazo: la recogida debe caer dentro de esta ventana a futuro. */
    public static final Duration MAX_DEADLINE_AHEAD = Duration.ofDays(7);
    /** Una publicación debe dar al menos este margen de recogida desde que se publica. */
    public static final Duration MIN_TIME_LEFT_TO_PUBLISH = Duration.ofMinutes(15);
    /** Duración máxima de la ventana de recogida. */
    public static final Duration MAX_PICKUP_WINDOW = Duration.ofHours(24);

    private ListingRules() {
    }

    /** Valida precios y devuelve el precio RESCATTO efectivo (0 si es gratuita). */
    public static BigDecimal resolveRescuePrice(boolean free, BigDecimal rescuePrice, BigDecimal originalPrice) {
        requireValidMoney(originalPrice, "El precio original");
        BigDecimal effective;
        if (free) {
            if (rescuePrice != null && rescuePrice.signum() != 0) {
                throw ApiException.badRequest("Una publicación gratuita no puede tener precio.");
            }
            effective = BigDecimal.ZERO;
        } else {
            if (rescuePrice == null || rescuePrice.signum() <= 0) {
                throw ApiException.badRequest("El precio RESCATTO debe ser mayor a 0 (o marca la publicación como gratuita).");
            }
            requireValidMoney(rescuePrice, "El precio RESCATTO");
            effective = rescuePrice;
        }
        if (originalPrice != null && originalPrice.signum() <= 0) {
            throw ApiException.badRequest("El precio original debe ser mayor a 0.");
        }
        if (originalPrice != null && originalPrice.compareTo(effective) < 0) {
            throw ApiException.badRequest("El precio original no puede ser menor que el precio RESCATTO.");
        }
        return effective;
    }

    /** Valida la ventana de recogida respecto al instante actual. */
    public static void validatePickupWindow(Instant start, Instant deadline, Instant now) {
        if (!deadline.isAfter(start)) {
            throw ApiException.badRequest("La fecha límite debe ser posterior al inicio de la recogida.");
        }
        if (Duration.between(start, deadline).compareTo(MAX_PICKUP_WINDOW) > 0) {
            throw ApiException.badRequest("La ventana de recogida no puede superar 24 horas.");
        }
        if (!deadline.isAfter(now)) {
            throw ApiException.badRequest("La fecha límite de recogida ya pasó.");
        }
        if (deadline.isAfter(now.plus(MAX_DEADLINE_AHEAD))) {
            throw ApiException.badRequest("La fecha límite no puede estar a más de 7 días.");
        }
    }

    /** Para publicar (DRAFT -> ACTIVE) debe quedar un margen razonable de recogida. */
    public static void validateEnoughTimeToPublish(Instant deadline, Instant now) {
        if (deadline.isBefore(now.plus(MIN_TIME_LEFT_TO_PUBLISH))) {
            throw ApiException.conflict(
                    "A la publicación le quedan menos de 15 minutos de recogida. Actualiza la fecha límite.");
        }
    }

    private static void requireValidMoney(BigDecimal amount, String label) {
        if (amount != null && (amount.scale() > 2 || amount.compareTo(new BigDecimal("99999999.99")) > 0)) {
            throw ApiException.badRequest(label + " no es válido (máximo 2 decimales).");
        }
    }
}
