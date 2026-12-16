-- V1: esquema heredado (el que generaba Hibernate con ddl-auto=update).
-- Es idempotente: en una base de datos existente no hace nada; en una vacía
-- crea las tablas originales para que V2 pueda migrarlas de forma uniforme.

CREATE TABLE IF NOT EXISTS users (
    id         BIGSERIAL PRIMARY KEY,
    username   VARCHAR(50)  NOT NULL UNIQUE,
    email      VARCHAR(100) NOT NULL UNIQUE,
    password   VARCHAR(255) NOT NULL,
    avatar_url VARCHAR(255),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6)
);

CREATE TABLE IF NOT EXISTS games (
    id              BIGSERIAL PRIMARY KEY,
    cover_url       VARCHAR(500),
    created_at      TIMESTAMP(6) NOT NULL,
    description     TEXT,
    developer       VARCHAR(255),
    genre           VARCHAR(255),
    global_rating   DOUBLE PRECISION,
    name            VARCHAR(200) NOT NULL,
    personal_rating INTEGER,
    platform        VARCHAR(255),
    rawg_id         INTEGER,
    release_date    DATE,
    status          VARCHAR(20)  NOT NULL,
    updated_at      TIMESTAMP(6),
    user_id         BIGINT       NOT NULL REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS reviews (
    id         BIGSERIAL PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    opinion    TEXT,
    rating     INTEGER      NOT NULL,
    updated_at TIMESTAMP(6),
    game_id    BIGINT       NOT NULL UNIQUE REFERENCES games (id),
    user_id    BIGINT       NOT NULL REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS wishlist (
    id               BIGSERIAL PRIMARY KEY,
    cover_url        VARCHAR(500),
    created_at       TIMESTAMP(6) NOT NULL,
    discount_percent INTEGER,
    eneba_price      DOUBLE PRECISION,
    eneba_url        VARCHAR(500),
    name             VARCHAR(200) NOT NULL,
    on_sale          BOOLEAN,
    original_price   DOUBLE PRECISION,
    steam_price      DOUBLE PRECISION,
    steam_url        VARCHAR(500),
    user_id          BIGINT       NOT NULL REFERENCES users (id)
);

CREATE TABLE IF NOT EXISTS rankings (
    id        BIGSERIAL PRIMARY KEY,
    list_name VARCHAR(100) NOT NULL,
    position  INTEGER      NOT NULL,
    game_id   BIGINT       NOT NULL REFERENCES games (id),
    user_id   BIGINT       NOT NULL REFERENCES users (id)
);
