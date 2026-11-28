-- V1: línea base. Confirma que Flyway gobierna el esquema desde el inicio.
-- Las tablas de cada módulo llegan en migraciones siguientes (V2, V3, ...).
CREATE TABLE app_metadata (
    key VARCHAR(60) PRIMARY KEY,
    value VARCHAR(200) NOT NULL
);

INSERT INTO app_metadata (key, value) VALUES ('project', 'RESCATTO');
