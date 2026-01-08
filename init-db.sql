CREATE DATABASE auth_db;
CREATE DATABASE product_db;
CREATE DATABASE cart_db;
CREATE DATABASE payment_db;
CREATE DATABASE download_db;

-- Tạo user riêng cho mỗi DB
CREATE USER auth_user WITH PASSWORD 'auth123';
CREATE USER product_user WITH PASSWORD 'product123';
CREATE USER cart_user WITH PASSWORD 'cart123';
CREATE USER payment_user WITH PASSWORD 'payment123';
CREATE USER download_user WITH PASSWORD 'download123';

-- Cấp quyền
GRANT ALL PRIVILEGES ON DATABASE auth_db TO auth_user;
GRANT ALL PRIVILEGES ON DATABASE product_db TO product_user;
GRANT ALL PRIVILEGES ON DATABASE cart_db TO cart_user;
GRANT ALL PRIVILEGES ON DATABASE payment_db TO payment_user;
GRANT ALL PRIVILEGES ON DATABASE download_db TO download_user;

CREATE DATABASE keycloak_db;
