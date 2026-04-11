# Product Service

The `product-service` is a core microservice in the Digital Asset Management marketplace. It manages the complete lifecycle of digital products, including creation, secure multi-stage file uploads (PREVIEW and SOURCE), asynchronous security scanning, administrative review, and public catalog search.



## Overview

This service implements a production-grade secure digital asset pipeline. It enforces a strict workflow where assets are validated, quarantined, scanned for viruses, transformed (watermark/thumbnail for previews), and stored in appropriate buckets before being available for secure download. The service strictly differentiates between **PREVIEW files** (public, watermarked) and **SOURCE files** (private, original, only for buyers who purchased).

## Architecture

### System Context Diagram

```mermaid
graph TB
    subgraph "External Systems"
        KC[Keycloak<br/>Identity Provider]
        PS[Payment Service<br/>Ownership Check]
    end
    
    subgraph "Product Service"
        API[API Layer<br/>REST Controllers]
        SVC[Service Layer<br/>Business Logic]
        WRK[ScanWorker<br/>Async Processor]
        REP[Repository Layer<br/>Data Access]
    end
    
    subgraph "Infrastructure"
        PG[(PostgreSQL<br/>Product Database)]
        MQ[RabbitMQ<br/>Message Queue]
        MN[MinIO<br/>Object Storage]
        CL[ClamAV<br/>Antivirus]
    end
    
    subgraph "Clients"
        WEB[Web Browser]
        MOB[Mobile App]
        SEL[Seller Dashboard]
        ADM[Admin Panel]
    end
    
    WEB --> API
    MOB --> API
    SEL --> API
    ADM --> API
    
    API --> KC
    API --> SVC
    SVC --> REP
    SVC --> PS
    REP --> PG
    
    SVC --> MQ
    MQ --> WRK
    WRK --> CL
    WRK --> MN
    SVC --> MN
```
## Key Features

- **Secure Upload Pipeline**: Multi-bucket strategy (Quarantine, Clean, Preview, Source) to isolate unverified files
- **Deep File Validation**: Uses **Apache Tika** for robust MIME type detection and magic byte verification
- **Async Antivirus Scanning**: Integrates with **ClamAV** via RabbitMQ async workers
- **Dual File Type Support**: Differentiates between PREVIEW (watermarked, public) and SOURCE (original, private) files
- **Asset Processing**: Automatic thumbnail (300x300) and watermark generation for PREVIEW files
- **Video Processing**: FFmpeg integration for video thumbnail extraction and watermarking
- **File Integrity**: SHA-256 checksum generation for every upload
- **Ownership Verification**: Integrates with Payment Service to verify purchases
- **Buyer Download Portal**: Dedicated API with time-limited presigned URLs (24h)
- **Rate Limiting**: IP-based rate limiting for upload endpoints
- **Secure Downloads**: Restricted access via presigned URLs with ownership validation

## File Types & Storage Strategy

| File Type | Purpose | Storage Bucket | Access | Processing |
|-----------|---------|----------------|--------|------------|
| **PREVIEW** | Display on UI (watermarked) | `digital-assets-preview` | PUBLIC | Watermark + Thumbnail |
| **SOURCE** | Original file for buyers | `digital-assets-source` | PRIVATE (24h URL) | None |

### Upload Endpoints

| Method | Endpoint | File Type | Allowed Formats |
|--------|----------|-----------|-----------------|
| POST | `/api/v1/seller/products/{id}/files` | PREVIEW | image/png, image/jpeg, video/mp4 |
| POST | `/api/v1/seller/products/{id}/source` | SOURCE | application/zip, application/pdf |

## Tech Stack

| Category | Technology | Purpose                           |
|----------|------------|-----------------------------------|
| Language | Java 21 | Programming language              |
| Framework | Spring Boot 4.0.1 | Application framework             |
| Security | Spring Security + OAuth2 + Keycloak | Authentication via Keycloak JWT   |
| ORM | Spring Data JPA | Database operations               |
| Database | PostgreSQL | Relational database (product_db)  |
| Storage | MinIO (S3-compatible) | Object storage (S3-compatible)    |
| Messaging | RabbitMQ | Message queue for async scan jobs |
| Antivirus | ClamAV | File virus scanning |
| Video | FFmpeg | Video thumbnail extraction |
| Image | Thumbnailator | Image resizing and watermarking |
| MIME Detection | Apache Tika | MIME type detection |
| Client | OpenFeign | REST client for Payment Service |
| Rate Limit | Bucket4j | Rate limiting for uploads |
| API Docs | Springdoc OpenAPI | API documentation (Swagger UI) |

## API Design & Roles

### 1. Public API (`/api/v1/public/products`)
*No authentication required*
- Browse and search APPROVED products
- View preview files (watermarked)
- Product ownership verification

### 2. Seller API (`/api/v1/seller/products`)
*Requires `SELLER` role*
- Create, Update, Delete products
- Upload PREVIEW files (image/video only)
- Upload SOURCE files (zip, pdf)
- Generate secure download URLs

### 3. User API (`/api/v1/user/products`)
*Requires `BUYER` role*
- Access source files of purchased products
- Automatic ownership verification with Payment Service
- Generate 24-hour presigned download URLs

### 4. Admin API (`/api/v1/admin/products`)
*Requires `ADMIN` role*
- Approval/Rejection workflow
- Audit logging
- Category management

## API Endpoints

### Public APIs (No Auth)

| Method | Endpoint                              | Description                        |
|--------|---------------------------------------|------------------------------------|
| GET | `/api/v1/public/products`             | Search and filter approved products |
| GET | `/api/v1/public/products/{id}`        | Get product details                |
| GET | `/api/v1/public/products/{id}/preview` | Get public preview files           |
| GET | `/api/v1/public/products/popular`     | Get popular products               |
| GET | `/api/v1/categories`                  | List all categories                |
| GET | `/api/v1/categories/{id}`             | Get category by ID               |

### Seller APIs (`SELLER` role)

| Method | Endpoint | Description        |
|--------|----------|--------------------|
| POST   | `/api/v1/seller/products` | Create new product |
| PUT    | `/api/v1/seller/products/{id}` | Update product     |
| DELETE | `/api/v1/seller/products/{id}` | Delete product     |
| GET    | `/api/v1/seller/products` | List my products   |
| GET    | `/api/v1/seller/products/{id}` | Get product detail |
| POST   | `/api/v1/seller/products/{id}/files` | Upload PREVIEW     |
| POST   | `/api/v1/seller/products/{id}/source` | Upload SOURCE      |
| PUT    | `/api/v1/seller/products/files/{uuid}` | Update existing file     |
| GET    | `/api/v1/seller/products/{id}/files` | Get all files of product   |
| GET    | `/api/v1/seller/products/files/{uuid}/download` | Get download URL   |

### User APIs (`BUYER` role)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/user/products/{id}/files/source` | Get download URLs |

### Admin APIs (`ADMIN` role)

| Method | Endpoint | Description     |
|--------|----------|-----------------|
| GET    | `/api/v1/admin/products/pending` | List pending    |
| POST   | `/api/v1/admin/products/{id}/approve` | Approve         |
| POST   | `/api/v1/admin/products/{id}/reject` | Reject          |
| POST   | `/api/v1/categories` | Create category |
| PUT    | `/api/v1/categories/{id}` | Update category |
| DELETE | `/api/v1/categories/{id}` | Delete category |

## Database Structure

### products table

| Column | Type  | Description                                 |
|------|-------|---------------------------------------------|
| id   | UUID  | Primary key                                 |
| seller_id | UUID  | Owner ID                                    |
| category_id | UUID  | Foreign key to categories                   |
| title | VARCHAR(200) | Product title                               |
| description | TEXT  | Product description                         |
| price | DECIMAL(12,2) | Product price                               |
| demo_url | VARCHAR(500) | Demo video URL                              |
| status | VARCHAR(20) | 	PENDING/APPROVED/REJECTED/SUSPENDED/DELETED |
| tags | Set<String> | Product tags (max 10)                       |
| version | BIGINT  | 	Optimistic locking version                 |
| created_at | TIMESTAMP | Creation timestamp                          |
| updated_at | TIMESTAMP | Last update timestamp                       |
| approved_at | TIMESTAMP | Approval timestamp                          |
| approved_by | UUID | Admin ID who approved                       |

---

### product_files table

| Column | Type          | Description |
|--------|---------------|-------------|
| id | UUID          | Primary key |
| uuid | UUID          | Public identifier |
| product_id | UUID          | Foreign key |
| file_type | VARCHAR(20)   | PREVIEW/SOURCE |
| original_filename | VARCHAR(255)  | Original file name from upload |
| storage_bucket | VARCHAR(255)  | Generated storage name |
| object_key | VARCHAR(500)  | MinIO key |
| security_status | VARCHAR(20)   | SCANNING/CLEAN/INFECTED |
| watermark_url | VARCHAR(1000) | Watermarked URL |
| resized_url | VARCHAR(1000) | Thumbnail URL |

---

### categories table

| Column | Type | Description |
|--------|------|-------------|
| id | UUID | Primary key |
| name | VARCHAR(100) | Category name (unique) |
| parent_id | UUID | Self-referential foreign key (for hierarchical categories) |

---

### file_scan_log table

| Column | Type | Description |
|--------|------|-------------|
| id | UUID | Primary key |
| file_uuid | UUID | Reference to product file |
| scan_engine | VARCHAR(50) | Scan engine (e.g., ClamAV) |
| previous_status | VARCHAR(20) | Status before scan |
| new_status | VARCHAR(20) | Status after scan |
| details | TEXT | Scan details or error messages |
| created_at | TIMESTAMP | Log timestamp |

---

## MinIO Buckets

| Bucket | Access | Purpose |
|--------|--------|---------|
| `digital-assets-quarantine` | PRIVATE | Files awaiting scan |
| `digital-assets-clean` | PRIVATE | Intermediate storage |
| `digital-assets-preview` | PUBLIC | Watermarked previews |
| `digital-assets-source` | PRIVATE | Original source files |

## Environment Variables

```yaml
# Database
DB_HOST: postgres
DB_PORT: 5433
DB_NAME: product_db
DB_USER: product_user
DB_PASSWORD: product123

# MinIO
MINIO_URL: http://minio:9000
MINIO_EXTERNAL_URL: http://localhost:9000
MINIO_ACCESS_KEY: minioadmin
MINIO_SECRET_KEY: minioadmin123
MINIO_QUARANTINE_BUCKET: digital-assets-quarantine
MINIO_CLEAN_BUCKET: digital-assets-clean
MINIO_PREVIEW_BUCKET: digital-assets-preview
MINIO_SOURCE_BUCKET: digital-assets-source

# RabbitMQ
RABBITMQ_HOST: rabbitmq
RABBITMQ_PORT: 5672
RABBITMQ_USER: admin
RABBITMQ_PASSWORD: admin123

# Keycloak
KEYCLOAK_SERVER_URL: http://keycloak:8080
KEYCLOAK_REALM: digital-asset

# External Services
PAYMENT_SERVICE_URL: http://payment-service:8086/payment

# FFmpeg
ffmpeg.path: C:\\ffmpeg\\bin\\ffmpeg.exe
ffmpeg.timeout: 60
```
## Local Development Setup
### Prerequisites
- Docker & Docker Compose
- PostgreSQL 15+
- MinIO
- RabbitMQ
- Keycloak
- ClamAV
- FFmpeg (for video processing)

### Create MinIO Buckets
```bash
# Create buckets
docker exec minio mc mb myminio/digital-assets-quarantine
docker exec minio mc mb myminio/digital-assets-clean
docker exec minio mc mb myminio/digital-assets-preview
docker exec minio mc mb myminio/digital-assets-source

# Set public policy for preview bucket
docker exec minio mc policy set download myminio/digital-assets-preview

# Private buckets (default)
docker exec minio mc policy set none myminio/digital-assets-quarantine
docker exec minio mc policy set none myminio/digital-assets-clean
docker exec minio mc policy set none myminio/digital-assets-source
```

### Run Locally
```bash
# 1. Clone repository
git clone https://github.com/quinquin123/Digital-asset-management.git
cd product-service

# 2. Build project
mvn clean package

# 3. Run service
java -jar target/product-service.jar

# Or with Maven
mvn spring-boot:run
```

## Testing APIs
### Upload PREVIEW file (Seller)
```bash
curl -X POST "http://localhost:8083/product/api/v1/seller/products/{id}/files" \
  -H "Authorization: Bearer {seller_token}" \
  -F "file=@image.jpg"
```

### Upload SOURCE file (Seller)
```bash
curl -X POST "http://localhost:8083/product/api/v1/seller/products/{id}/source" \
  -H "Authorization: Bearer {seller_token}" \
  -F "file=@product.zip"
```

### View preview (Public)
```bash
curl -X GET "http://localhost:8083/product/api/v1/public/products/{productId}/preview"
```

### Get download URLs (Buyer)
```bash
curl -X GET "http://localhost:8083/product/api/v1/user/products/{id}/files/source" \
  -H "Authorization: Bearer {buyer_token}"
```

### Download file
```bash
curl -X GET "{download_url}" --output product.zip
```

### Troubleshooting
#### Issue 1: Buyer cannot download source file (403 Access Denied)
```bash
# 1. Verify user has BUYER role in JWT
# Decode JWT at https://jwt.io, check realm_access.roles

# 2. Check Payment Service is accessible
curl http://payment-service:8084/actuator/health

# 3. Test ownership API directly
curl "http://payment-service:8084/api/v1/orders/ownership?userId={userId}&productId={productId}"

# 4. Verify file status in database
SELECT security_status, status FROM product_files WHERE uuid = '{fileUuid}';
# Expected: security_status = 'CLEAN', status = 'ACTIVE'

# 5. Verify product is APPROVED
SELECT status FROM products WHERE id = '{productId}';
# Expected: status = 'APPROVED'
```

#### Issue 2: Preview file shows no watermark
```bash
# 1. Verify file type is PREVIEW
SELECT file_type FROM product_files WHERE uuid = '{fileUuid}';
# Expected: 'PREVIEW'

# 2. Check ScanWorker logs for watermark generation
docker logs product-service | grep "watermark"

# 3. Verify MinIO preview bucket is PUBLIC
docker exec minio mc policy get myminio/digital-assets-preview
# Expected: download

# 4. For video files, check FFmpeg installation
ffmpeg -version
```

#### Issue 3: File stuck in SCANNING status
```bash
# 1. Check RabbitMQ queue
rabbitmqctl list_queues | grep file-scan-queue

# 2. Check ScanWorker is running
docker logs product-service | grep "ScanWorker"

# 3. Check ClamAV is running
docker exec clamav clamscan --version
```

#### Issue 4: Presigned URL expired
Solution: URLs expire after 24 hours by design. User must:
1. Call GET /api/v1/user/products/{id}/files/source again
2. System generates new presigned URLs
3. No additional payment required (ownership verified each time)

#### Issue 5: Upload fails with "Invalid file format"
Common causes:
- File extension doesn't match actual MIME type (e.g., .jpg but actual PNG)
- Executable files (.exe, .bat, .sh) are blocked
- Preview files must be image/png, image/jpeg, or video/mp4 only

### API Documentation
Swagger UI: http://localhost:8083/product/swagger-ui.html