package com.rescatto.listing;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Datos de una publicación. Aquí solo van validaciones de formato; las reglas que cruzan campos
 * (precios, ventana de recogida) viven en {@link ListingRules}. El estado y el inventario
 * disponible NO se reciben del cliente: los decide el backend.
 */
public record ListingRequest(
        @NotBlank(message = "El nombre del producto es obligatorio.")
        @Size(max = 120, message = "El nombre admite máximo 120 caracteres.")
        String name,

        @Size(max = 1000, message = "La descripción admite máximo 1000 caracteres.")
        String description,

        @NotNull(message = "La categoría es obligatoria.")
        Short categoryId,

        @Size(max = 300, message = "La URL de la imagen es demasiado larga.")
        @Pattern(regexp = "^(https://|/).*$", message = "La imagen debe ser una URL https o una ruta propia.")
        String imageUrl,

        /** Precio de referencia antes del descuento (opcional). */
        BigDecimal originalPrice,

        /** Precio RESCATTO. Se ignora si la publicación es gratuita. */
        BigDecimal rescuePrice,

        @NotNull(message = "Indica si la publicación es gratuita.")
        Boolean free,

        @NotNull(message = "La cantidad es obligatoria.")
        @Min(value = 1, message = "La cantidad mínima es 1.")
        @Max(value = 500, message = "La cantidad máxima es 500.")
        Integer quantity,

        @NotNull(message = "La hora de inicio de recogida es obligatoria.")
        Instant pickupStart,

        @NotNull(message = "La fecha límite de recogida es obligatoria.")
        Instant pickupDeadline,

        @Size(max = 500, message = "Las condiciones de recogida admiten máximo 500 caracteres.")
        String pickupConditions,

        @Size(max = 300, message = "La información de alérgenos admite máximo 300 caracteres.")
        String allergens,

        /** Solo al crear: true publica de inmediato; por defecto queda como borrador. */
        Boolean publishNow) {
}
