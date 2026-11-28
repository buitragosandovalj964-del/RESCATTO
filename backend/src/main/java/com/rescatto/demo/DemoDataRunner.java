package com.rescatto.demo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Lanza la carga de demostración en un HILO APARTE de baja prioridad y con retraso, para no bloquear el arranque
 * (en Render Free, con CPU mínima, una carga pesada en el arranque hacía fallar el despliegue por "Timed Out").
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "rescatto.demo.enabled", havingValue = "true")
class DemoDataRunner implements ApplicationRunner {

    private final DemoDataService demoDataService;
    private final DemoProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        Thread worker = new Thread(() -> {
            try {
                Thread.sleep(properties.startDelaySeconds() * 1000L);
                demoDataService.seedIfNeeded();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException exception) {
                log.error("Falló la carga de datos de demostración (se reintentará en el próximo arranque).", exception);
            }
        }, "demo-seeder");
        worker.setPriority(Thread.MIN_PRIORITY);
        worker.setDaemon(true);
        worker.start();
        log.info("Carga de demostración programada en {} s (hilo aparte).", properties.startDelaySeconds());
    }
}
