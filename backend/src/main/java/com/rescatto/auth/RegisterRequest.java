package com.rescatto.auth;

import com.rescatto.user.ClientType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos de registro. El rol solo admite CLIENT o BUSINESS: ADMIN no se puede
 * autoasignar (la deserialización rechaza cualquier otro valor).
 */
public record RegisterRequest(
        @NotBlank(message = "El correo es obligatorio.")
        @Email(message = "El correo no es válido.")
        @Size(max = 254, message = "El correo es demasiado largo.")
        String email,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "La contraseña debe incluir letras y números.")
        String password,

        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 120, message = "El nombre admite máximo 120 caracteres.")
        String fullName,

        @Pattern(regexp = "^[0-9+()\\-\\s]{7,30}$", message = "El teléfono no es válido.")
        String phone,

        @NotNull(message = "El tipo de cuenta es obligatorio.")
        RegisterRole role,

        /** Solo para CLIENT. Si se omite se asume PERSON. */
        ClientType clientType,

        @Size(max = 160, message = "El nombre de la organización admite máximo 160 caracteres.")
        String organizationName,

        @NotNull(message = "Debes aceptar los términos y el tratamiento de datos.")
        Boolean acceptTerms) {
}
