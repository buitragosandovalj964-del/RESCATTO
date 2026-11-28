package com.rescatto.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Regla R8: restricción temporal por inasistencias (prefijo rescatto.restriction). */
@ConfigurationProperties(prefix = "rescatto.restriction")
public record RestrictionProperties(int noShowLimit, int durationDays) {
}
