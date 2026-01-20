-- =========================
-- DATABASES
-- =========================
CREATE DATABASE auth_db;
CREATE DATABASE product_db;
CREATE DATABASE cart_db;
CREATE DATABASE payment_db;
CREATE DATABASE download_db;
CREATE DATABASE keycloak_db;

-- =========================
-- USERS
-- =========================
CREATE USER auth_user WITH PASSWORD 'auth123';
CREATE USER product_user WITH PASSWORD 'product123';
CREATE USER cart_user WITH PASSWORD 'cart123';
CREATE USER payment_user WITH PASSWORD 'payment123';
CREATE USER download_user WITH PASSWORD 'download123';
CREATE USER keycloak_user WITH PASSWORD 'keycloak123';

-- =========================
-- OWNERS
-- =========================
ALTER DATABASE auth_db OWNER TO auth_user;
ALTER DATABASE product_db OWNER TO product_user;
ALTER DATABASE cart_db OWNER TO cart_user;
ALTER DATABASE payment_db OWNER TO payment_user;
ALTER DATABASE download_db OWNER TO download_user;
ALTER DATABASE keycloak_db OWNER TO keycloak_user;

-- =========================
-- PRIVILEGES
-- =========================
GRANT ALL PRIVILEGES ON DATABASE auth_db TO auth_user;
GRANT ALL PRIVILEGES ON DATABASE product_db TO product_user;
GRANT ALL PRIVILEGES ON DATABASE cart_db TO cart_user;
GRANT ALL PRIVILEGES ON DATABASE payment_db TO payment_user;
GRANT ALL PRIVILEGES ON DATABASE download_db TO download_user;
GRANT ALL PRIVILEGES ON DATABASE keycloak_db TO keycloak_user;

-- =========================
-- FIX SCHEMA (CỰC KỲ QUAN TRỌNG)
-- =========================
\connect auth_db
ALTER SCHEMA public OWNER TO auth_user;

\connect product_db
ALTER SCHEMA public OWNER TO product_user;

\connect cart_db
ALTER SCHEMA public OWNER TO cart_user;

\connect payment_db
ALTER SCHEMA public OWNER TO payment_user;

\connect download_db
ALTER SCHEMA public OWNER TO download_user;

\connect keycloak_db
ALTER SCHEMA public OWNER TO keycloak_user;
