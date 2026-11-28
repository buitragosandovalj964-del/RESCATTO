package com.rescatto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo obligatorio al rechazar o suspender (lo ve el dueño del negocio). */
public record StatusReasonRequest(
        @NotBlank(message = "Debes indicar el motivo.")
        @Size(max = 300, message = "El motivo admite máximo 300 caracteres.")
        String reason) {
}
