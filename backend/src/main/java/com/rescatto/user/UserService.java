package com.rescatto.user;

import com.rescatto.common.error.ApiException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta y edición del perfil del propio usuario. */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID actorId) {
        return UserResponse.from(findOrFail(actorId));
    }

    @Transactional
    public UserResponse updateProfile(UUID actorId, UpdateProfileRequest request) {
        User user = findOrFail(actorId);
        boolean isOrganization = user.getClientType() == ClientType.ORGANIZATION;

        if (isOrganization) {
            if (request.organizationName() == null || request.organizationName().isBlank()) {
                throw ApiException.badRequest("El nombre de la organización es obligatorio.");
            }
            user.setOrganizationName(request.organizationName().trim());
        } else if (request.organizationName() != null && !request.organizationName().isBlank()) {
            throw ApiException.badRequest("Solo las cuentas de organización tienen nombre de organización.");
        }

        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        return UserResponse.from(user);
    }

    private User findOrFail(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Usuario no encontrado."));
    }
}
