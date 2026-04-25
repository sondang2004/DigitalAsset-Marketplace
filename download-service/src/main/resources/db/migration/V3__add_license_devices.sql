CREATE TABLE IF NOT EXISTS license_devices (
    id UUID PRIMARY KEY,
    license_id UUID NOT NULL,
    user_id UUID NOT NULL,
    product_id UUID NOT NULL,
    device_fingerprint VARCHAR(512) NOT NULL,
    assigned_at TIMESTAMP NOT NULL,
    UNIQUE(license_id, device_fingerprint)
);