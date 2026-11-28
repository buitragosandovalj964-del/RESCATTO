-- V5: reservas (con código de recogida) y notificaciones internas.

CREATE TABLE reservation (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id    UUID           NOT NULL REFERENCES food_listing (id),
    client_id     UUID           NOT NULL REFERENCES app_user (id),
    quantity      INT            NOT NULL,
    -- Copia del precio al reservar: si el negocio lo edita después, esta reserva no cambia.
    unit_price    NUMERIC(10, 2) NOT NULL,
    total_price   NUMERIC(10, 2) NOT NULL,
    -- 6 caracteres sin ambiguos (sin 0/O ni 1/I). El cliente lo muestra y el negocio lo valida.
    pickup_code   VARCHAR(6)     NOT NULL UNIQUE,
    code_attempts SMALLINT       NOT NULL DEFAULT 0,
    status        VARCHAR(20)    NOT NULL,
    cancel_reason VARCHAR(300),
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    picked_up_at  TIMESTAMPTZ,
    cancelled_at  TIMESTAMPTZ,

    -- PENDING existe pero está reservado para un futuro flujo con aprobación (el MVP no lo usa).
    CONSTRAINT ck_reservation_status CHECK (status IN ('PENDING', 'CONFIRMED', 'PICKED_UP', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT ck_reservation_quantity CHECK (quantity BETWEEN 1 AND 50),
    CONSTRAINT ck_reservation_prices CHECK (unit_price >= 0 AND total_price = unit_price * quantity),
    CONSTRAINT ck_reservation_attempts CHECK (code_attempts >= 0),
    CONSTRAINT ck_reservation_picked CHECK ((status = 'PICKED_UP') = (picked_up_at IS NOT NULL))
);

-- Límite de reservas activas por cliente y "mis reservas".
CREATE INDEX ix_reservation_client_status ON reservation (client_id, status, created_at DESC);
-- Reservas de una publicación (panel del negocio, expiración, cancelación en cascada).
CREATE INDEX ix_reservation_listing_status ON reservation (listing_id, status);

CREATE TABLE notification (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID         NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    type           VARCHAR(40)  NOT NULL,
    title          VARCHAR(120) NOT NULL,
    message        VARCHAR(500) NOT NULL,
    reservation_id UUID,
    listing_id     UUID,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    read_at        TIMESTAMPTZ
);

CREATE INDEX ix_notification_user_created ON notification (user_id, created_at DESC);
-- Contador de no leídas: índice parcial, mínimo.
CREATE INDEX ix_notification_unread ON notification (user_id) WHERE read_at IS NULL;
