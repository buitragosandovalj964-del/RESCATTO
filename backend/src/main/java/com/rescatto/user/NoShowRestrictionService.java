package com.rescatto.user;

import com.rescatto.common.config.RestrictionProperties;
import com.rescatto.common.error.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regla R8: inasistencias y restricción temporal.
 * Al llegar al límite el cliente queda restringido N días; un admin puede levantarla.
 */
@Service
@RequiredArgsConstructor
public class NoShowRestrictionService {

    private final UserRepository userRepository;
    private final RestrictionLiftLogRepository liftLogRepository;
    private final RestrictionProperties properties;
    private final Clock clock;

    /** Suma una inasistencia. Lo invocará la expiración de reservas (paso 6). */
    @Transactional
    public void registerNoShow(UUID clientId) {
        User client = userRepository.findByIdForUpdate(clientId)
                .orElseThrow(() -> ApiException.notFound("Usuario no encontrado."));
        client.setNoShowCount(client.getNoShowCount() + 1);
        if (client.getNoShowCount() >= properties.noShowLimit()) {
            client.setRestrictedUntil(clock.instant().plus(Duration.ofDays(properties.durationDays())));
            client.setNoShowCount(0);
        }
    }

    /** Lanza 403 si el cliente tiene una restricción vigente. Lo usará la reserva (paso 6). */
    public void assertCanReserve(User client) {
        if (client.isRestrictedAt(clock.instant())) {
            throw ApiException.forbidden("Tu cuenta tiene una restricción para reservar hasta "
                    + client.getRestrictedUntil() + " por inasistencias.");
        }
    }

    /** Levanta la restricción y deja constancia de quién y cuándo. */
    @Transactional
    public UserResponse liftRestriction(UUID clientId, UUID adminId) {
        User client = userRepository.findByIdForUpdate(clientId)
                .orElseThrow(() -> ApiException.notFound("Usuario no encontrado."));
        Instant now = clock.instant();
        if (!client.isRestrictedAt(now)) {
            throw ApiException.conflict("El usuario no tiene una restricción vigente.");
        }

        RestrictionLiftLog entry = new RestrictionLiftLog();
        entry.setUserId(client.getId());
        entry.setLiftedBy(adminId);
        entry.setLiftedAt(now);
        entry.setRestrictedUntilBefore(client.getRestrictedUntil());
        liftLogRepository.save(entry);

        client.setRestrictedUntil(null);
        client.setNoShowCount(0);
        return UserResponse.from(client);
    }
}
