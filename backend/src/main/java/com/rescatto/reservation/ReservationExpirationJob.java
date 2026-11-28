package com.rescatto.reservation;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Dispara la expiración con un intervalo fijo. Se desactiva con rescatto.scheduling.enabled=false. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "rescatto.scheduling.enabled", havingValue = "true", matchIfMissing = true)
class ReservationExpirationJob {

    private final ReservationExpirationService expirationService;

    @Scheduled(fixedDelayString = "PT${rescatto.scheduling.expiration-interval-seconds:60}S",
            initialDelayString = "PT30S")
    void run() {
        int changed = expirationService.runOnce();
        if (changed > 0) {
            log.info("Expiración automática: {} elementos actualizados", changed);
        }
    }
}
