-- V4: categorías de alimentos y publicaciones de excedentes.

CREATE TABLE food_category (
    id          SMALLINT PRIMARY KEY,
    code        VARCHAR(30)  NOT NULL UNIQUE,
    name        VARCHAR(60)  NOT NULL,
    -- SUPUESTO DE PRODUCTO: kilogramos estimados por unidad (porción, pieza o bolsa) de esta categoría.
    -- No es una medición. Se usa solo para estimar kg recuperados en el módulo de impacto y se
    -- muestra siempre como "estimado". Es editable: ajustarlo no requiere cambiar código.
    kg_per_unit NUMERIC(6, 3) NOT NULL,
    CONSTRAINT ck_food_category_kg CHECK (kg_per_unit > 0)
);

INSERT INTO food_category (id, code, name, kg_per_unit) VALUES
    (1, 'BAKERY',        'Panadería',            0.150),
    (2, 'PASTRY',        'Postres y pasteles',   0.200),
    (3, 'PREPARED_MEAL', 'Comidas preparadas',   0.400),
    (4, 'FRUIT_VEG',     'Frutas y verduras',    0.500),
    (5, 'BEVERAGE',      'Bebidas',              0.350),
    (6, 'DAIRY',         'Lácteos y huevos',     0.250),
    (7, 'GROCERY',       'Abarrotes',            0.400),
    (8, 'OTHER',         'Otros',                0.300);

CREATE TABLE food_listing (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id       UUID           NOT NULL REFERENCES business (id),
    category_id       SMALLINT       NOT NULL REFERENCES food_category (id),
    name              VARCHAR(120)   NOT NULL,
    description       VARCHAR(1000),
    image_url         VARCHAR(300),
    original_price    NUMERIC(10, 2),
    rescue_price      NUMERIC(10, 2) NOT NULL,
    is_free           BOOLEAN        NOT NULL,
    total_quantity    INT            NOT NULL,
    -- Unidades que aún se pueden reservar. La reserva la descuenta con un UPDATE atómico (paso 6).
    available_quantity INT           NOT NULL,
    pickup_start      TIMESTAMPTZ    NOT NULL,
    pickup_deadline   TIMESTAMPTZ    NOT NULL,
    pickup_conditions VARCHAR(500),
    -- Información de alérgenos que da el negocio. La plataforma no la verifica.
    allergens         VARCHAR(300),
    status            VARCHAR(20)    NOT NULL DEFAULT 'DRAFT',
    cancel_reason     VARCHAR(300),
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),

    CONSTRAINT ck_listing_status CHECK (status IN
        ('DRAFT', 'ACTIVE', 'SOLD_OUT', 'COMPLETED', 'EXPIRED', 'CANCELLED')),
    -- Red de seguridad: aunque la aplicación falle, el inventario nunca queda negativo ni supera el total.
    CONSTRAINT ck_listing_quantity CHECK (total_quantity BETWEEN 1 AND 500),
    CONSTRAINT ck_listing_available CHECK (available_quantity BETWEEN 0 AND total_quantity),
    CONSTRAINT ck_listing_prices CHECK (rescue_price >= 0 AND (original_price IS NULL OR original_price > 0)),
    CONSTRAINT ck_listing_free CHECK (
        (is_free AND rescue_price = 0) OR (NOT is_free AND rescue_price > 0)
    ),
    CONSTRAINT ck_listing_original_ge_rescue CHECK (original_price IS NULL OR original_price >= rescue_price),
    CONSTRAINT ck_listing_window CHECK (pickup_deadline > pickup_start)
);

-- Explorar y expirar: publicaciones por estado y fecha límite.
CREATE INDEX ix_listing_status_deadline ON food_listing (status, pickup_deadline);
CREATE INDEX ix_listing_business_status ON food_listing (business_id, status);
CREATE INDEX ix_listing_category ON food_listing (category_id);
