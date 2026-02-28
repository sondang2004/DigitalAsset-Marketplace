# Product Service

The `product-service` is a core microservice in the Digital Asset Management marketplace. It handles the lifecycle of digital products, including creation, file uploads, administrative review, and public catalog search.

## Overview

This service is designed specifically for a digital asset marketplace. It enforces a strict workflow where a seller creates a draft, uploads their digital assets, and submits them for review. Administrators then approve or reject the products before they become visible to the public. 

To handle large digital assets efficiently, the service integrates with MinIO (an S3-compatible object storage server) to store the actual files, while PostgreSQL stores the metadata and relationships.

## Tech Stack

*   **Language:** Java 21
*   **Framework:** Spring Boot 3.4
*   **Database:** PostgreSQL (`product_db`)
*   **Object Storage:** MinIO
*   **Security:** Keycloak (OAuth2 Resource Server with JWT)
*   **Documentation:** Springdoc OpenAPI (Swagger UI)

## Core Domain Models

The domain is split into two primary entities to optimize storage and queries:

*   **`Product`**: Represents the digital asset's listing metadata.
    *   Fields: `id`, `sellerId`, `title`, `description`, `price`, `status`, `category`, `version`.
*   **`ProductFile`**: Represents the physical files associated with a product, linking the database to MinIO.
    *   Fields: `id`, `product_id`, `fileType` (ORIGINAL, PREVIEW, THUMBNAIL), `storageKey`, `fileSize`, `checksum`.
*   **`ProductStatus`**: Enum tracking the lifecycle state: `DRAFT`, `PENDING`, `APPROVED`, `REJECTED`.

## API Design & Roles

The API is strictly segregated by roles to ensure security and clean interfaces.

### 1. Public API (`/api/v1/products`)
*No authentication required.*
*   `GET /api/v1/products`: Search and filter products. **Only returns products with status `APPROVED`.**
*   `GET /api/v1/products/{id}`: Get product details. **Only returns the product if it is `APPROVED`.**

### 2. Seller API (`/api/v1/seller/products`)
*Requires `SELLER` role.*
All actions verify that the `sellerId` from the JWT token matches the product owner.
*   `POST /` : Create a new product. Initial status is always `DRAFT`.
*   `PUT /{id}`: Update listing details. If `APPROVED`, reverts status to `PENDING` and increments the `version`.
*   `DELETE /{id}`: Delete a product (prevented if `APPROVED`).
*   `POST /{id}/files`: Upload a multipart file (e.g., the ZIP asset or a preview image) to MinIO. Links the generated `storageKey` to the product via a `ProductFile` record.
*   `POST /{id}/submit`: Submits a `DRAFT` or `REJECTED` product for review, changing its status to `PENDING`.

### 3. Admin API (`/api/v1/admin/products`)
*Requires `ADMIN` role.*
*   `GET /pending`: List all products awaiting review.
*   `POST /{id}/approve`: Changes a product's status to `APPROVED`, making it public.
*   `POST /{id}/reject`: Changes a product's status to `REJECTED` with an optional reason.

### 4. Internal API (`/api/v1/internal/products`)
*Internal network access only.*
*   `GET /{id}`: Retrieves product details regardless of approval status. Used by other microservices like `cart-service` or `payment-service` to verify prices and historical references.

## MinIO Storage Flow

1.  **Draft Creation**: The seller calls `POST /api/v1/seller/products` to create the metadata shell.
2.  **Upload**: The seller posts a file to `POST /api/v1/seller/products/{id}/files`.
3.  **Storage Engine**: `MinioService` streams the file directly to the `digital-assets` bucket under the key format: `products/{productId}/{fileType}_{uuid}.{ext}`.
4.  **Database Linking**: A `ProductFile` record is saved containing the `storageKey`.
5.  **Access**: When the frontend requests a product, the `ProductResponse` DTO dynamically constructs preview/thumbnail URLs pointing to the `download-service` using the `storageKey`.

## Local Development Configuration

The service relies on several key environment variables defined in the `docker-compose.yml`:

```yaml
DB_HOST: postgres
DB_PORT: 5432
DB_NAME: product_db
DB_USER: product_user
DB_PASSWORD: product123

KEYCLOAK_SERVER_URL: http://keycloak:8080
KEYCLOAK_REALM: digital-asset

MINIO_URL: http://minio:9000
MINIO_ACCESS_KEY: minioadmin
MINIO_SECRET_KEY: minioadmin123
MINIO_BUCKET: digital-assets
```
*Note: The `multipart` max file size is configured in `application.yml` to support up to 500MB uploads.*
