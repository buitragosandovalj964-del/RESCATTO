package com.rescatto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos editables del perfil. El correo, el rol y el estado NO se pueden cambiar aquí. */
public record UpdateProfileRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 120, message = "El nombre admite máximo 120 caracteres.")
        String fullName,

        @Pattern(regexp = "^[0-9+()\\-\\s]{7,30}$", message = "El teléfono no es válido.")
        String phone,

        @Size(max = 160, message = "El nombre de la organización admite máximo 160 caracteres.")
        String organizationName) {
}
