-- ============================================
-- INITIAL DATABASE SETUP FOR DIGITAL ASSET MANAGEMENT
-- ============================================

-- ========= AUTH SERVICE =========
CREATE USER auth_user WITH PASSWORD 'auth123';
CREATE DATABASE auth_db OWNER auth_user;
GRANT ALL PRIVILEGES ON DATABASE auth_db TO auth_user;

\c auth_db
GRANT ALL PRIVILEGES ON SCHEMA public TO auth_user;
ALTER SCHEMA public OWNER TO auth_user;

-- ========= PRODUCT SERVICE =========
CREATE USER product_user WITH PASSWORD 'product123';
CREATE DATABASE product_db OWNER product_user;
GRANT ALL PRIVILEGES ON DATABASE product_db TO product_user;

\c product_db
GRANT ALL PRIVILEGES ON SCHEMA public TO product_user;
ALTER SCHEMA public OWNER TO product_user;

-- ========= CART SERVICE =========
CREATE USER cart_user WITH PASSWORD 'cart123';
CREATE DATABASE cart_db OWNER cart_user;
GRANT ALL PRIVILEGES ON DATABASE cart_db TO cart_user;

\c cart_db
GRANT ALL PRIVILEGES ON SCHEMA public TO cart_user;
ALTER SCHEMA public OWNER TO cart_user;

-- ========= PAYMENT SERVICE =========
CREATE USER payment_user WITH PASSWORD 'payment123';
CREATE DATABASE payment_db OWNER payment_user;
GRANT ALL PRIVILEGES ON DATABASE payment_db TO payment_user;

\c payment_db
GRANT ALL PRIVILEGES ON SCHEMA public TO payment_user;
ALTER SCHEMA public OWNER TO payment_user;

-- ========= DOWNLOAD SERVICE =========
CREATE USER download_user WITH PASSWORD 'download123';
CREATE DATABASE download_db OWNER download_user;
GRANT ALL PRIVILEGES ON DATABASE download_db TO download_user;

\c download_db
GRANT ALL PRIVILEGES ON SCHEMA public TO download_user;
ALTER SCHEMA public OWNER TO download_user;

-- ========= KEYCLOAK =========
CREATE USER keycloak_user WITH PASSWORD 'keycloak123';
CREATE DATABASE keycloak_db OWNER keycloak_user;
GRANT ALL PRIVILEGES ON DATABASE keycloak_db TO keycloak_user;

\c keycloak_db
GRANT ALL PRIVILEGES ON SCHEMA public TO keycloak_user;
ALTER SCHEMA public OWNER TO keycloak_user;
