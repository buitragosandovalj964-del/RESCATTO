-- V2: usuarios, refresh tokens y registro de levantamientos de restricción.

CREATE TABLE app_user (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email             VARCHAR(254) NOT NULL,
    password_hash     VARCHAR(100) NOT NULL,
    full_name         VARCHAR(120) NOT NULL,
    phone             VARCHAR(30),
    role              VARCHAR(20)  NOT NULL,
    client_type       VARCHAR(20),
    organization_name VARCHAR(160),
    status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    -- Inasistencias acumuladas desde la última restricción (R8).
    no_show_count     INT          NOT NULL DEFAULT 0,
    -- Mientras sea futuro, el cliente no puede reservar (R8).
    restricted_until  TIMESTAMPTZ,
    terms_accepted_at TIMESTAMPTZ  NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_app_user_role CHECK (role IN ('CLIENT', 'BUSINESS', 'ADMIN')),
    CONSTRAINT ck_app_user_status CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    CONSTRAINT ck_app_user_client_type CHECK (client_type IN ('PERSON', 'ORGANIZATION')),
    CONSTRAINT ck_app_user_no_show CHECK (no_show_count >= 0),
    -- Solo los CLIENT tienen tipo (persona u organización).
    CONSTRAINT ck_app_user_client_type_by_role CHECK (
        (role = 'CLIENT' AND client_type IS NOT NULL) OR (role <> 'CLIENT' AND client_type IS NULL)
    ),
    -- Una organización debe tener nombre; los demás no.
    CONSTRAINT ck_app_user_org_name CHECK (
        (client_type = 'ORGANIZATION' AND organization_name IS NOT NULL) OR
        (client_type IS DISTINCT FROM 'ORGANIZATION' AND organization_name IS NULL)
    )
);

-- El correo es único sin distinguir mayúsculas.
CREATE UNIQUE INDEX uq_app_user_email ON app_user (lower(email));

CREATE TABLE refresh_token (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    -- Todos los tokens que descienden de un mismo login comparten familia.
    family_id  UUID        NOT NULL,
    -- SHA-256 en hexadecimal. El token en claro nunca se guarda.
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);

CREATE INDEX ix_refresh_token_family ON refresh_token (family_id);
CREATE INDEX ix_refresh_token_user ON refresh_token (user_id);

CREATE TABLE restriction_lift_log (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    lifted_by               UUID        NOT NULL REFERENCES app_user (id),
    lifted_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    restricted_until_before TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_restriction_lift_log_user ON restriction_lift_log (user_id);
