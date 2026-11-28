-- V3: negocios y su proceso de verificación manual por el admin.

CREATE TABLE business (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Un usuario BUSINESS tiene como máximo un establecimiento en el MVP.
    owner_id            UUID          NOT NULL UNIQUE REFERENCES app_user (id),
    name                VARCHAR(120)  NOT NULL,
    description         VARCHAR(1000),
    business_type       VARCHAR(20)   NOT NULL,
    address             VARCHAR(200)  NOT NULL,
    neighborhood        VARCHAR(80),
    city                VARCHAR(80)   NOT NULL,
    -- Coordenadas que entrega el propio negocio (pin en el mapa): no se geocodifica en el servidor.
    latitude            NUMERIC(9, 6) NOT NULL,
    longitude           NUMERIC(9, 6) NOT NULL,
    phone               VARCHAR(30),
    opening_hours       VARCHAR(200),
    image_url           VARCHAR(300),
    verification_status VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    -- Motivo del rechazo o de la suspensión (lo escribe el admin).
    status_reason       VARCHAR(300),
    verified_at         TIMESTAMPTZ,
    verified_by         UUID REFERENCES app_user (id),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT ck_business_type CHECK (business_type IN
        ('BAKERY', 'CAFE', 'RESTAURANT', 'FRUIT_SHOP', 'STORE', 'SUPERMARKET', 'OTHER')),
    CONSTRAINT ck_business_status CHECK (verification_status IN
        ('PENDING', 'VERIFIED', 'REJECTED', 'SUSPENDED')),
    CONSTRAINT ck_business_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_business_longitude CHECK (longitude BETWEEN -180 AND 180),
    -- Rechazar o suspender exige un motivo.
    CONSTRAINT ck_business_reason CHECK (
        verification_status NOT IN ('REJECTED', 'SUSPENDED') OR status_reason IS NOT NULL
    )
);

CREATE INDEX ix_business_status ON business (verification_status, created_at);
CREATE INDEX ix_business_location ON business (latitude, longitude);
