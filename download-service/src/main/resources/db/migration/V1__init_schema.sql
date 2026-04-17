-- Tạo bảng download_logs
CREATE TABLE IF NOT EXISTS download_logs (
                                             id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    product_id UUID NOT NULL,
    ip_address VARCHAR(255),
    device_fingerprint VARCHAR(500),
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(50) NOT NULL
    );

-- Tạo index cho download_logs
CREATE INDEX IF NOT EXISTS idx_download_logs_user_id ON download_logs(user_id);
CREATE INDEX IF NOT EXISTS idx_download_logs_product_id ON download_logs(product_id);
CREATE INDEX IF NOT EXISTS idx_download_logs_timestamp ON download_logs(timestamp);

-- Tạo bảng download_limits
CREATE TABLE IF NOT EXISTS download_limits (
                                               id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    product_id UUID NOT NULL,
    download_count INT DEFAULT 0,
    last_download_time TIMESTAMP,
    UNIQUE(user_id, product_id)
    );

-- Tạo index cho download_limits
CREATE INDEX IF NOT EXISTS idx_download_limits_user_id ON download_limits(user_id);
CREATE INDEX IF NOT EXISTS idx_download_limits_product_id ON download_limits(product_id);

-- Tạo bảng revoked_licenses
CREATE TABLE IF NOT EXISTS revoked_licenses (
                                                license_id UUID PRIMARY KEY,
                                                revoked_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                                reason VARCHAR(500)
    );

-- Tạo index cho revoked_licenses
CREATE INDEX IF NOT EXISTS idx_revoked_licenses_revoked_at ON revoked_licenses(revoked_at);