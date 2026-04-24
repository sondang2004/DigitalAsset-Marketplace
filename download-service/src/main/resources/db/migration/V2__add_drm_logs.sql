ALTER TABLE download_logs ADD COLUMN fingerprint_payload VARCHAR(1000);
ALTER TABLE download_logs ADD COLUMN delivered_file_hash VARCHAR(64);
