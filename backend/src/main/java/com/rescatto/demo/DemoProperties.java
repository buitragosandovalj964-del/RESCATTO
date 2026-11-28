package com.rescatto.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuración del seeder de demostración (prefijo rescatto.demo). */
@ConfigurationProperties(prefix = "rescatto.demo")
public record DemoProperties(boolean enabled, int startDelaySeconds, int days) {
}
