-- V2: separa el catálogo global de videojuegos de las bibliotecas personales,
-- rehace la wishlist sobre el catálogo y añade precios, historial y notificaciones.
-- No se pierde información: antes de transformar se copian las tablas originales.

-- 0. Copias de seguridad de los datos originales -----------------------------
CREATE TABLE IF NOT EXISTS legacy_games_backup AS TABLE games;
CREATE TABLE IF NOT EXISTS legacy_wishlist_backup AS TABLE wishlist;

-- 1. Catálogo global -----------------------------------------------------------
CREATE TABLE catalog_games (
    id                     BIGSERIAL PRIMARY KEY,
    rawg_id                INTEGER UNIQUE,
    slug                   VARCHAR(255),
    name                   VARCHAR(255)  NOT NULL,
    description            TEXT,
    cover_url              VARCHAR(1000),
    release_date           DATE,
    rating                 NUMERIC(4, 2),
    metacritic             INTEGER,
    genres                 VARCHAR(500),
    developers             VARCHAR(500),
    publishers             VARCHAR(500),
    platforms              VARCHAR(1000),
    website                VARCHAR(1000),
    steam_app_id           INTEGER,
    itad_id                VARCHAR(64),
    details_fetched_at     TIMESTAMP(6),
    store_ids_resolved_at  TIMESTAMP(6),
    prices_updated_at      TIMESTAMP(6),
    history_imported_at    TIMESTAMP(6),
    global_low_price       NUMERIC(10, 2),
    global_low_currency    VARCHAR(3),
    global_low_source      VARCHAR(100),
    created_at             TIMESTAMP(6)  NOT NULL DEFAULT now(),
    updated_at             TIMESTAMP(6),
    legacy_game_id         BIGINT,
    legacy_wishlist_id     BIGINT
);

-- 2. Pasar los datos generales de "games" al catálogo -------------------------
ALTER TABLE games ADD COLUMN catalog_game_id BIGINT;

-- Un registro de catálogo por cada juego de RAWG distinto.
INSERT INTO catalog_games (rawg_id, name, description, cover_url, release_date, rating,
                           genres, developers, created_at, updated_at)
SELECT DISTINCT ON (rawg_id)
       rawg_id, name, description, cover_url, release_date, CAST(global_rating AS NUMERIC(4, 2)),
       genre, developer, now(), now()
FROM games
WHERE rawg_id IS NOT NULL
ORDER BY rawg_id, updated_at DESC NULLS LAST;

-- Primera aparición de (usuario, juego RAWG) -> registro compartido del catálogo.
WITH ranked AS (
    SELECT id, rawg_id,
           ROW_NUMBER() OVER (PARTITION BY user_id, rawg_id ORDER BY id) AS rn
    FROM games
    WHERE rawg_id IS NOT NULL
)
UPDATE games g
SET catalog_game_id = c.id
FROM ranked r
JOIN catalog_games c ON c.rawg_id = r.rawg_id
WHERE g.id = r.id AND r.rn = 1;

-- Juegos manuales y duplicados de un mismo usuario: registro propio en el catálogo.
INSERT INTO catalog_games (name, description, cover_url, release_date, rating, genres,
                           developers, legacy_game_id, created_at, updated_at)
SELECT name, description, cover_url, release_date, CAST(global_rating AS NUMERIC(4, 2)), genre,
       developer, id, created_at, now()
FROM games
WHERE catalog_game_id IS NULL;

UPDATE games g
SET catalog_game_id = c.id
FROM catalog_games c
WHERE c.legacy_game_id = g.id AND g.catalog_game_id IS NULL;

-- 3. Pasar la wishlist al catálogo --------------------------------------------
ALTER TABLE wishlist ADD COLUMN catalog_game_id BIGINT;

INSERT INTO catalog_games (name, cover_url, steam_app_id, legacy_wishlist_id, created_at, updated_at)
SELECT name, cover_url,
       CAST(substring(steam_url FROM 'store\.steampowered\.com/app/([0-9]{1,9})') AS INTEGER),
       id, created_at, now()
FROM wishlist;

UPDATE wishlist w
SET catalog_game_id = c.id
FROM catalog_games c
WHERE c.legacy_wishlist_id = w.id;

ALTER TABLE catalog_games DROP COLUMN legacy_game_id;
ALTER TABLE catalog_games DROP COLUMN legacy_wishlist_id;

-- 4. Eliminar las claves foráneas antiguas (nombres generados por Hibernate) ---
DO $$
DECLARE r record;
BEGIN
    FOR r IN SELECT conname, conrelid::regclass AS tbl
             FROM pg_constraint
             WHERE contype = 'f'
               AND conrelid IN ('games'::regclass, 'reviews'::regclass,
                                'rankings'::regclass, 'wishlist'::regclass)
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', r.tbl, r.conname);
    END LOOP;
END $$;

-- 5. games -> library_entries (entradas de biblioteca personales) ---------------
ALTER TABLE games RENAME TO library_entries;
ALTER SEQUENCE IF EXISTS games_id_seq RENAME TO library_entries_id_seq;
ALTER TABLE library_entries DROP CONSTRAINT IF EXISTS games_status_check;

ALTER TABLE library_entries
    DROP COLUMN name,
    DROP COLUMN description,
    DROP COLUMN genre,
    DROP COLUMN developer,
    DROP COLUMN cover_url,
    DROP COLUMN release_date,
    DROP COLUMN global_rating,
    DROP COLUMN rawg_id;

ALTER TABLE library_entries
    ADD COLUMN hours_played INTEGER,
    ADD COLUMN started_on   DATE,
    ADD COLUMN finished_on  DATE;

ALTER TABLE library_entries ALTER COLUMN catalog_game_id SET NOT NULL;

-- Las puntuaciones antiguas no se validaban: se ajustan al rango 1-5 en lugar de borrarse.
UPDATE library_entries
SET personal_rating = LEAST(GREATEST(personal_rating, 1), 5)
WHERE personal_rating IS NOT NULL;

ALTER TABLE library_entries
    ADD CONSTRAINT fk_library_entries_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_library_entries_catalog FOREIGN KEY (catalog_game_id) REFERENCES catalog_games (id),
    ADD CONSTRAINT ck_library_entries_status
        CHECK (status IN ('PLAYING', 'PLAYED', 'PENDING', 'WISHED', 'PURCHASED', 'ABANDONED')),
    ADD CONSTRAINT ck_library_entries_rating CHECK (personal_rating IS NULL OR personal_rating BETWEEN 1 AND 5),
    ADD CONSTRAINT ck_library_entries_hours CHECK (hours_played IS NULL OR hours_played >= 0);

CREATE UNIQUE INDEX uk_library_entries_user_catalog ON library_entries (user_id, catalog_game_id);
CREATE INDEX idx_library_entries_user_status ON library_entries (user_id, status);
CREATE INDEX idx_library_entries_user_created ON library_entries (user_id, created_at DESC);

-- 6. Reseñas -------------------------------------------------------------------
ALTER TABLE reviews RENAME COLUMN game_id TO library_entry_id;
UPDATE reviews SET rating = LEAST(GREATEST(rating, 1), 5);
ALTER TABLE reviews
    ADD CONSTRAINT fk_reviews_entry FOREIGN KEY (library_entry_id) REFERENCES library_entries (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    ADD CONSTRAINT ck_reviews_rating CHECK (rating BETWEEN 1 AND 5);
CREATE INDEX idx_reviews_user ON reviews (user_id);

-- 7. Rankings ------------------------------------------------------------------
ALTER TABLE rankings RENAME COLUMN game_id TO library_entry_id;
ALTER TABLE rankings
    ADD CONSTRAINT fk_rankings_entry FOREIGN KEY (library_entry_id) REFERENCES library_entries (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_rankings_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
CREATE INDEX idx_rankings_user_list ON rankings (user_id, list_name, position);

-- 8. wishlist -> wishlist_items --------------------------------------------------
ALTER TABLE wishlist RENAME TO wishlist_items;
ALTER SEQUENCE IF EXISTS wishlist_id_seq RENAME TO wishlist_items_id_seq;
ALTER TABLE wishlist_items
    DROP COLUMN name,
    DROP COLUMN cover_url,
    DROP COLUMN steam_price,
    DROP COLUMN eneba_price,
    DROP COLUMN original_price,
    DROP COLUMN on_sale,
    DROP COLUMN discount_percent,
    DROP COLUMN steam_url,
    DROP COLUMN eneba_url;
ALTER TABLE wishlist_items
    ADD COLUMN platform           VARCHAR(100) NOT NULL DEFAULT 'PC',
    ADD COLUMN target_price       NUMERIC(10, 2),
    ADD COLUMN target_notified_at TIMESTAMP(6);
ALTER TABLE wishlist_items ALTER COLUMN catalog_game_id SET NOT NULL;
ALTER TABLE wishlist_items
    ADD CONSTRAINT fk_wishlist_items_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    ADD CONSTRAINT fk_wishlist_items_catalog FOREIGN KEY (catalog_game_id) REFERENCES catalog_games (id),
    ADD CONSTRAINT ck_wishlist_items_target CHECK (target_price IS NULL OR target_price >= 0);
CREATE UNIQUE INDEX uk_wishlist_items_user_catalog ON wishlist_items (user_id, catalog_game_id);

-- 9. Precios actuales por tienda --------------------------------------------------
CREATE TABLE price_offers (
    id               BIGSERIAL PRIMARY KEY,
    catalog_game_id  BIGINT        NOT NULL REFERENCES catalog_games (id) ON DELETE CASCADE,
    provider         VARCHAR(30)   NOT NULL,
    store_key        VARCHAR(60)   NOT NULL,
    store_name       VARCHAR(120)  NOT NULL,
    store_type       VARCHAR(20)   NOT NULL,
    price            NUMERIC(10, 2) NOT NULL,
    regular_price    NUMERIC(10, 2),
    discount_percent INTEGER,
    currency         VARCHAR(3)    NOT NULL,
    activation       VARCHAR(120),
    edition          VARCHAR(120),
    region           VARCHAR(20),
    fees_note        VARCHAR(255),
    store_low_price  NUMERIC(10, 2),
    voucher          VARCHAR(100),
    url              VARCHAR(2000),
    fetched_at       TIMESTAMP(6)  NOT NULL,
    CONSTRAINT uk_price_offers_game_store UNIQUE (catalog_game_id, store_key)
);

-- 10. Historial de precios ----------------------------------------------------------
CREATE TABLE price_history (
    id               BIGSERIAL PRIMARY KEY,
    catalog_game_id  BIGINT         NOT NULL REFERENCES catalog_games (id) ON DELETE CASCADE,
    store_key        VARCHAR(60)    NOT NULL,
    store_name       VARCHAR(120)   NOT NULL,
    store_type       VARCHAR(20)    NOT NULL,
    price            NUMERIC(10, 2) NOT NULL,
    regular_price    NUMERIC(10, 2),
    discount_percent INTEGER,
    currency         VARCHAR(3)     NOT NULL,
    source           VARCHAR(20)    NOT NULL,
    recorded_at      TIMESTAMP(6)   NOT NULL,
    CONSTRAINT uk_price_history_point UNIQUE (catalog_game_id, store_key, source, recorded_at)
);
CREATE INDEX idx_price_history_game_time ON price_history (catalog_game_id, recorded_at);
CREATE INDEX idx_price_history_game_store_time ON price_history (catalog_game_id, store_key, recorded_at DESC);

-- 11. Notificaciones dentro de la aplicación ----------------------------------------
CREATE TABLE notifications (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type            VARCHAR(40)   NOT NULL,
    title           VARCHAR(200)  NOT NULL,
    message         VARCHAR(1000),
    catalog_game_id BIGINT REFERENCES catalog_games (id) ON DELETE SET NULL,
    read_at         TIMESTAMP(6),
    created_at      TIMESTAMP(6)  NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user_created ON notifications (user_id, created_at DESC);

CREATE INDEX idx_catalog_games_steam_app ON catalog_games (steam_app_id);
CREATE INDEX idx_catalog_games_prices_updated ON catalog_games (prices_updated_at);
