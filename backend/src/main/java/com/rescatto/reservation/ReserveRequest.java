package com.rescatto.reservation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Lo único que el cliente decide: qué publicación y cuántas unidades. El precio, el total, el
 * estado y el código los calcula el backend; el cliente nunca los envía.
 */
public record ReserveRequest(
        @NotNull(message = "La publicación es obligatoria.") UUID listingId,

        @NotNull(message = "La cantidad es obligatoria.")
        @Min(value = 1, message = "La cantidad mínima es 1.")
        @Max(value = 50, message = "La cantidad es demasiado alta.")
        Integer quantity) {
}
