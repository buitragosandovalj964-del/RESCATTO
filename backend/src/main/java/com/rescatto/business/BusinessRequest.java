package com.rescatto.business;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Datos que el dueño controla. El estado de verificación NO está aquí a propósito: solo el admin lo cambia.
 * Las coordenadas se limitan a Colombia (el piloto es Bucaramanga, pero el producto puede expandirse).
 */
public record BusinessRequest(
        @NotBlank(message = "El nombre del negocio es obligatorio.")
        @Size(max = 120, message = "El nombre admite máximo 120 caracteres.")
        String name,

        @Size(max = 1000, message = "La descripción admite máximo 1000 caracteres.")
        String description,

        @NotNull(message = "El tipo de establecimiento es obligatorio.")
        BusinessType businessType,

        @NotBlank(message = "La dirección es obligatoria.")
        @Size(max = 200, message = "La dirección admite máximo 200 caracteres.")
        String address,

        @Size(max = 80, message = "El barrio admite máximo 80 caracteres.")
        String neighborhood,

        @NotBlank(message = "La ciudad es obligatoria.")
        @Size(max = 80, message = "La ciudad admite máximo 80 caracteres.")
        String city,

        @NotNull(message = "La latitud es obligatoria.")
        @DecimalMin(value = "-4.3", message = "La ubicación debe estar en Colombia.")
        @DecimalMax(value = "13.5", message = "La ubicación debe estar en Colombia.")
        BigDecimal latitude,

        @NotNull(message = "La longitud es obligatoria.")
        @DecimalMin(value = "-79.1", message = "La ubicación debe estar en Colombia.")
        @DecimalMax(value = "-66.8", message = "La ubicación debe estar en Colombia.")
        BigDecimal longitude,

        @Pattern(regexp = "^[0-9+()\\-\\s]{7,30}$", message = "El teléfono no es válido.")
        String phone,

        @Size(max = 200, message = "El horario admite máximo 200 caracteres.")
        String openingHours,

        // Solo https o rutas propias: evita esquemas peligrosos como javascript:.
        @Size(max = 300, message = "La URL de la imagen es demasiado larga.")
        @Pattern(regexp = "^(https://|/).*$", message = "La imagen debe ser una URL https o una ruta propia.")
        String imageUrl) {
}
