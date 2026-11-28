package com.rescatto.listing;

import jakarta.validation.constraints.Size;

/** Motivo de cancelación del negocio (opcional). */
public record CancelListingRequest(
        @Size(max = 300, message = "El motivo admite máximo 300 caracteres.")
        String reason) {
}
