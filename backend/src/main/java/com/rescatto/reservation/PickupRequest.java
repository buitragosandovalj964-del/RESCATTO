package com.rescatto.reservation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Código que el cliente muestra y el negocio digita para confirmar la entrega. */
public record PickupRequest(
        @NotBlank(message = "Ingresa el código de recogida.")
        @Size(max = 12, message = "El código no es válido.")
        String code) {
}
