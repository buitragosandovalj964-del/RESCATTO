package com.rescatto.impact;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Impacto público (sin sesión). Se puede cachear un minuto: son agregados, no datos personales. */
@RestController
@RequestMapping("/api/public/impact")
@RequiredArgsConstructor
public class PublicImpactController {

    private final PublicImpactService impactService;

    /** {@code days}: ventana en días (opcional). Sin él, el acumulado histórico. */
    @GetMapping
    public ResponseEntity<PublicImpactResponse> impact(@RequestParam(required = false) Integer days) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic())
                .body(impactService.impact(days));
    }
}
