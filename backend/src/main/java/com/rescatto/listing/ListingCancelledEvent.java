package com.rescatto.listing;

import java.util.UUID;

/**
 * Evento interno: una publicación se canceló (por su negocio o por el admin).
 * Se publica dentro de la misma transacción. El módulo de reservas lo escuchará para cancelar las
 * reservas vivas y notificar a los clientes, sin que listing conozca a reservation (bajo acoplamiento).
 */
public record ListingCancelledEvent(UUID listingId, UUID businessId, String reason, boolean cancelledByAdmin) {
}
