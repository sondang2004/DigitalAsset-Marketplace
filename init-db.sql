-- ============================================
-- INITIAL DATABASE SETUP FOR DIGITAL ASSET SYSTEM
-- ============================================

-- ========= USER SERVICE =========
DO $$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'auth_user') THEN
      CREATE USER auth_user WITH PASSWORD 'auth123';
END IF;
END
$$;

CREATE DATABASE user_db OWNER auth_user
    TEMPLATE template0
    ENCODING 'UTF8'
    LC_COLLATE 'C'
    LC_CTYPE 'C';

-- ========= PRODUCT SERVICE =========
DO $$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'product_user') THEN
      CREATE USER product_user WITH PASSWORD 'product123';
END IF;
END
$$;

CREATE DATABASE product_db OWNER product_user;

-- ========= CART SERVICE =========
DO $$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'cart_user') THEN
      CREATE USER cart_user WITH PASSWORD 'cart123';
END IF;
END
$$;

CREATE DATABASE cart_db OWNER cart_user;

-- ========= PAYMENT SERVICE =========
DO $$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'payment_user') THEN
      CREATE USER payment_user WITH PASSWORD 'payment123';
END IF;
END
$$;

CREATE DATABASE payment_db OWNER payment_user;

-- ========= DOWNLOAD SERVICE =========
DO $$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'download_user') THEN
      CREATE USER download_user WITH PASSWORD 'download123';
END IF;
END
$$;

CREATE DATABASE download_db OWNER download_user;

-- ========= KEYCLOAK =========
DO $$
BEGIN
   IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'keycloak_user') THEN
      CREATE USER keycloak_user WITH PASSWORD 'keycloak123';
END IF;
END
$$;

CREATE DATABASE keycloak_db OWNER keycloak_user;