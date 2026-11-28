package com.rescatto.notification;

/**
 * Punto de extensión: cada canal sabe entregar un mensaje por un medio.
 * Hoy solo existe el canal interno (la campana dentro de la app). Un canal de correo o un webhook
 * hacia n8n sería otra implementación de esta interfaz: los módulos de negocio no cambian, porque
 * solo conocen {@link NotificationService}.
 */
public interface NotificationChannel {

    void deliver(NotificationMessage message);
}
