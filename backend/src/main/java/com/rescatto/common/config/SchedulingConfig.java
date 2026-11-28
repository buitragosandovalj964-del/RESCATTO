package com.rescatto.common.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Habilita las tareas programadas, salvo que rescatto.scheduling.enabled sea false (p. ej. en pruebas). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "rescatto.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
