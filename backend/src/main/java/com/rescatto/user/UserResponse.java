package com.rescatto.user;

import java.time.Instant;
import java.util.UUID;

/** Vista pública de un usuario: nunca incluye el hash de la contraseña. */
public record UserResponse(
        UUID id,
        String email,
        String fullName,
        String phone,
        Role role,
        ClientType clientType,
        String organizationName,
        UserStatus status,
        Instant restrictedUntil,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getPhone(),
                user.getRole(), user.getClientType(), user.getOrganizationName(), user.getStatus(),
                user.getRestrictedUntil(), user.getCreatedAt());
    }
}
