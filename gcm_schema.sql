-- ============================================================
-- GCM – Global City Map System
-- Database schema only (tables + foreign keys, no seed data)
-- MySQL 8.0+
--
-- New database: run this script, configure GCM_DB_* / persistence.xml,
-- then start the server (Hibernate hbm2ddl.auto=update can add minor
-- adjustments). Populate data via the application or your own SQL.
-- ============================================================

CREATE DATABASE IF NOT EXISTS gcm
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE gcm;

-- ── Users (employees + customers) ──
CREATE TABLE IF NOT EXISTS users (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    username        VARCHAR(100) NOT NULL UNIQUE,
    email           VARCHAR(255) NOT NULL UNIQUE,
    password        VARCHAR(255) NOT NULL,
    role            VARCHAR(50)  NOT NULL,
    first_name      VARCHAR(100),
    last_name       VARCHAR(100),
    phone           VARCHAR(50),
    employee_id     VARCHAR(50)
);

-- ── Customers (linked to users) ──
CREATE TABLE IF NOT EXISTS customers (
    id                INT AUTO_INCREMENT PRIMARY KEY,
    user_id           INT NOT NULL UNIQUE,
    payment_terms     TEXT,
    registration_date DATE NOT NULL DEFAULT (CURRENT_DATE),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ── Cities ──
CREATE TABLE IF NOT EXISTS cities (
    id                           INT AUTO_INCREMENT PRIMARY KEY,
    name                         VARCHAR(255) NOT NULL,
    description                  TEXT,
    one_time_price               DOUBLE NOT NULL DEFAULT 0,
    subscription_price           DOUBLE NOT NULL DEFAULT 0,
    version                      INT NOT NULL DEFAULT 1,
    is_approved                  BOOLEAN NOT NULL DEFAULT FALSE,
    hidden_from_customers        BOOLEAN NOT NULL DEFAULT FALSE,
    published_map_count           INT,
    published_poi_count           INT,
    published_tour_count          INT,
    published_description_length  INT,
    price_approved               BOOLEAN NOT NULL DEFAULT FALSE,
    pending_one_time_price       DOUBLE,
    pending_subscription_price   DOUBLE,
    hero_image                   LONGBLOB
);

-- ── Maps (belong to a city) ──
CREATE TABLE IF NOT EXISTS maps (
    id                     INT AUTO_INCREMENT PRIMARY KEY,
    city_id                INT NOT NULL,
    description            VARCHAR(500) NOT NULL,
    image_data             LONGBLOB,
    center_lat             DOUBLE NULL,
    center_lon             DOUBLE NULL,
    map_zoom               INT NULL,
    hidden_from_customers  BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY (city_id) REFERENCES cities(id) ON DELETE CASCADE
);

-- ── POI Categories ──
CREATE TABLE IF NOT EXISTS categories (
    id    INT AUTO_INCREMENT PRIMARY KEY,
    name  VARCHAR(100) NOT NULL UNIQUE
);

-- ── Shared POI identity (same place on multiple maps in a city) ──
CREATE TABLE IF NOT EXISTS poi_places (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    city_id        INT NOT NULL,
    category_id    INT NOT NULL,
    name           VARCHAR(255) NOT NULL,
    description    TEXT,
    accessibility  TEXT,
    image_data     LONGBLOB,
    FOREIGN KEY (city_id)     REFERENCES cities(id) ON DELETE CASCADE,
    FOREIGN KEY (category_id) REFERENCES categories(id)
);

-- ── Points of Interest (on a map; may link to poi_places) ──
CREATE TABLE IF NOT EXISTS points_of_interest (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    map_id         INT NOT NULL,
    poi_place_id   INT NULL,
    name           VARCHAR(255) NOT NULL,
    x              DOUBLE NOT NULL,
    y              DOUBLE NOT NULL,
    category_id    INT NOT NULL,
    description    TEXT,
    accessibility  TEXT,
    image_data     LONGBLOB,
    FOREIGN KEY (map_id)       REFERENCES maps(id) ON DELETE CASCADE,
    FOREIGN KEY (poi_place_id) REFERENCES poi_places(id) ON DELETE SET NULL,
    FOREIGN KEY (category_id)  REFERENCES categories(id)
);

-- ── Tours ──
CREATE TABLE IF NOT EXISTS tours (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    city_id      INT NOT NULL,
    description  TEXT,
    cover_image  LONGBLOB,
    FOREIGN KEY (city_id) REFERENCES cities(id) ON DELETE CASCADE
);

-- ── Tour stops ──
CREATE TABLE IF NOT EXISTS tour_stops (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    tour_id          INT NOT NULL,
    poi_id           INT NOT NULL,
    stop_order       INT NOT NULL,
    duration_minutes INT NOT NULL,
    FOREIGN KEY (tour_id) REFERENCES tours(id) ON DELETE CASCADE,
    FOREIGN KEY (poi_id)  REFERENCES points_of_interest(id) ON DELETE CASCADE
);

-- ── City version approval workflow ──
CREATE TABLE IF NOT EXISTS city_versions (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    city_id          INT NOT NULL,
    version_number   INT NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    approved_by      INT,
    approved_date    DATETIME(6),
    submitted_date   DATETIME(6),
    rejection_reason TEXT,
    FOREIGN KEY (city_id)     REFERENCES cities(id) ON DELETE CASCADE,
    FOREIGN KEY (approved_by) REFERENCES users(id)
);

-- ── Purchases ──
CREATE TABLE IF NOT EXISTS purchases (
    id                  INT AUTO_INCREMENT PRIMARY KEY,
    customer_id         INT NOT NULL,
    city_id             INT NOT NULL,
    purchase_type       VARCHAR(20) NOT NULL,
    purchase_date       DATE NOT NULL DEFAULT (CURRENT_DATE),
    expiry_date         DATE,
    version_at_purchase INT NOT NULL,
    price_paid          DOUBLE NOT NULL,
    active              BOOLEAN NOT NULL DEFAULT TRUE,
    FOREIGN KEY (customer_id) REFERENCES customers(id),
    FOREIGN KEY (city_id)     REFERENCES cities(id)
);

-- ── One-time purchase: map download / visit-list tracking ──
CREATE TABLE IF NOT EXISTS one_time_map_downloads (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    purchase_id     INT NOT NULL,
    map_id          INT NOT NULL,
    download_kind   VARCHAR(32) NOT NULL,
    downloaded_at   DATETIME(6) NOT NULL,
    UNIQUE KEY uq_otmd_purchase_map_kind (purchase_id, map_id, download_kind),
    FOREIGN KEY (purchase_id) REFERENCES purchases(id) ON DELETE CASCADE,
    FOREIGN KEY (map_id)      REFERENCES maps(id) ON DELETE CASCADE
);

-- ── Customer support requests ──
CREATE TABLE IF NOT EXISTS customer_requests (
    id                   INT AUTO_INCREMENT PRIMARY KEY,
    customer_id          INT NOT NULL,
    subject              VARCHAR(255) NOT NULL,
    message              TEXT NOT NULL,
    status               VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    response             TEXT,
    bot_response         TEXT,
    assigned_employee_id INT,
    created_at           DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           DATETIME,
    FOREIGN KEY (customer_id)          REFERENCES customers(id),
    FOREIGN KEY (assigned_employee_id) REFERENCES users(id)
);

-- ── Daily statistics ──
CREATE TABLE IF NOT EXISTS daily_statistics (
    id                 INT AUTO_INCREMENT PRIMARY KEY,
    stat_date          DATE NOT NULL,
    city_id            INT NOT NULL,
    purchase_count     INT NOT NULL DEFAULT 0,
    subscription_count INT NOT NULL DEFAULT 0,
    renewal_count      INT NOT NULL DEFAULT 0,
    view_count         INT NOT NULL DEFAULT 0,
    download_count     INT NOT NULL DEFAULT 0,
    UNIQUE KEY uq_date_city (stat_date, city_id),
    FOREIGN KEY (city_id) REFERENCES cities(id)
);

-- ── Notifications ──
CREATE TABLE IF NOT EXISTS notifications (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    user_id    INT NOT NULL,
    message    TEXT NOT NULL,
    type       VARCHAR(50) NOT NULL,
    is_read    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- ── Staff: map removal pending company/manager approval ──
CREATE TABLE IF NOT EXISTS pending_map_deletions (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    map_id         INT NOT NULL,
    requested_by   INT,
    status         VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at     DATETIME(6),
    FOREIGN KEY (map_id)       REFERENCES maps(id) ON DELETE CASCADE,
    FOREIGN KEY (requested_by) REFERENCES users(id) ON DELETE SET NULL
);

-- ── Staff: whole-city removal pending approval ──
CREATE TABLE IF NOT EXISTS pending_city_deletions (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    city_id        INT NOT NULL,
    requested_by   INT,
    status         VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at     DATETIME(6),
    FOREIGN KEY (city_id)      REFERENCES cities(id) ON DELETE CASCADE,
    FOREIGN KEY (requested_by) REFERENCES users(id) ON DELETE SET NULL
);
