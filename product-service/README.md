# Product Service

The `product-service` is a core microservice in the Digital Asset Management marketplace. It manages the complete lifecycle of digital products, including creation, secure multi-stage file uploads, asynchronous security scanning, administrative review, and public catalog search.

## Overview

This service implements a production-grade secure digital asset pipeline. It enforces a strict workflow where assets are validated, quarantined, scanned for viruses, and transformed before being available for secure download.

## Key Features

- **Secure Upload Pipeline**: Multi-bucket strategy (Quarantine, Clean, Preview) to isolate unverified files.
- **Deep File Validation**: Uses **Apache Tika** for robust MIME type detection and magic byte verification.
- **Async Antivirus Scanning**: Integrates with **ClamAV** via RabbitMQ async workers.
- **Asset Processing**: Automatic thumbnail and watermark generation using **Thumbnailator**.
- **File Integrity**: SHA-256 checksum generation and verification for every upload.
- **Rate Limiting**: IP-based rate limiting for upload endpoints using **Bucket4j**.
- **Secure Downloads**: Restricted access via time-limited presigned URLs.

## Tech Stack

*   **Language:** Java 21
*   **Framework:** Spring Boot 4.0.1
*   **Messaging:** RabbitMQ (Scan Jobs)
*   **Database:** PostgreSQL (`product_db`)
*   **Object Storage:** MinIO (S3 Compatible)
*   **Security:** Keycloak (OAuth2 Resource Server with JWT)
*   **Validation:** Apache Tika
*   **Image Processing:** Thumbnailator
*   **Documentation:** Springdoc OpenAPI (Swagger UI)

## Service Architecture & Documentation

For a deep dive into the internal flows, class-by-class explanations, and detailed API execution flows, please refer to the:
👉 **[Full Technical Documentation](C:\Users\Win10\.gemini\antigravity\brain\622c01bc-10a3-44ee-99fa-35c7c19a4b72\product_service_docs.md)**

---

## API Design & Roles

The API is strictly segregated by roles:

### 1. Public API (`/api/v1/public/products`)
*No authentication required.*
* Browsing and searching APPROVED products.
* Product ownership verification support for internal services.

### 2. Seller API (`/api/v1/seller/products`)
*Requires `SELLER` role.*
* Create, Update, Delete products.
* Secure multi-stage file uploads.
* Management of product files and metadata.

### 3. Admin API (`/api/v1/admin/products`)
*Requires `ADMIN` role.*
* Approval/Rejection workflow for pending products.
* Audit logging of security and review events.

---

## Secure Storage Workflow

1.  **Upload**: File is validated by Tika and uploaded to the `quarantine` bucket.
2.  **Queue**: A scan job is published to RabbitMQ.
3.  **Scan**: `ScanWorker` picks up the job and scans the file using ClamAV.
4.  **Promote**: Clean files are moved to the `clean` bucket.
5.  **Transform**: Original images trigger thumbnail and watermark generation in the `preview` bucket.
6.  **Download**: Secure download URLs are generated only for files in `CLEAN` status.

## Local Configuration

The service requires the following environment variables (normally provided via Docker Compose):

```yaml
DB_HOST: postgres
DB_USER: product_user
DB_PASSWORD: product123
RABBITMQ_HOST: rabbitmq
MINIO_URL: http://minio:9000
MINIO_ACCESS_KEY: minioadmin
MINIO_SECRET_KEY: minioadmin123
MINIO_QUARANTINE_BUCKET: digital-assets-quarantine
MINIO_CLEAN_BUCKET: digital-assets-clean
MINIO_PREVIEW_BUCKET: digital-assets-preview
```
Technical Documentation: Product Service
1. SERVICE OVERVIEW
Purpose
The product-service is a core microservice in the Digital Asset Management system. It is responsible for managing the lifecycle of digital products, including their metadata, categorization, reviews, and the secure handling of associated digital assets (files).

Role in Architecture
As the primary service for product management, it acts as the source of truth for available products and handles the complex workflow of asset ingestion, validation, security scanning, and transformation.

Interactions
User Backend Service: For user profile and identity verification (indirectly via JWT).
Payment Service: For checking ownership or processing transactions (via Feign Client).
API Gateway: Routing requests and potentially handling initial security.
External Dependencies
PostgreSQL: Relational database for persistent storage (Products, Categories, Files, Logs).
MinIO: Object storage for digital assets, using a multi-bucket strategy (Quarantine, Clean, Preview).
RabbitMQ: Messaging broker for asynchronous file scanning and processing.
Keycloak: Identity and Access Management for JWT issuance and role verification.
ClamAV: Antivirus engine for scanning uploaded files.
High-Level Architecture
The service follows a standard Layered Architecture:

Web Layer: REST Controllers handling HTTP requests.
Service Layer: Core business logic and external integrations.
Persistence Layer: Spring Data JPA Repositories.
Messaging Layer: RabbitMQ producers and consumers (Worker).
2. PROJECT STRUCTURE
The project is organized into the following packages under com.digitalasset.product_service:

controller/: Contains REST Controllers. Responsible for exposing API endpoints, handling request mapping, and role-based access control.
service/: Contains service interfaces and implementations. Encapsulates business logic, validation, and coordination between repositories and external services.
repository/: Spring Data JPA repositories. Interfaces for database interactions.
entity/: JPA Entities representing the database schema.
dto/: Data Transfer Objects for request and response mapping.
request/: DTOs sent by clients.
response/: DTOs returned to clients (e.g., ApiResponse<T>).
config/: Configuration classes for Security, MinIO, RabbitMQ, Swagger/OpenAPI, and Feign.
interceptor/: Handlers that intercept requests (e.g., 
RateLimitInterceptor
).
exception/: Custom exceptions and the 
GlobalExceptionHandler
.
worker/: Asynchronous message consumers (e.g., 
ScanWorker
).
3. FILE-BY-FILE EXPLANATION (KEY FILES)
Controllers
ProductController.java: Manages seller-owned products. APIs for creating, updating, listing, and deleting products. Requires SELLER role.
AdminProductController.java: Handles administrative tasks like reviewing pending products, approving, or rejecting them. Requires ADMIN role.
PublicProductController.java: Exposes public APIs for browsing approved products, searching by tags/categories, and checking ownership. No authentication required for most endpoints.
FileController.java: Manages file uploads, listing product files, and generating secure download URLs.
Services
ProductService.java / ProductServiceImpl.java: Orchestrates product operations, ownership checks, and status transitions.
FileStorageService.java: Manages the multi-step upload process, checksum calculation, and interaction with MinIO.
FileValidationService.java: Uses Apache Tika to perform deep MIME type detection and size/extension validation.
FileScanService.java: Interface for scanning files (implemented using ClamAV).
FileProcessingService.java: Handles image transformations (watermarking, resizing) using Thumbnailator.
MinioService.java: Low-level wrapper for MinIO Java client.
Core Logic
ScanWorker.java: RabbitMQ listener that processes 
FileScanJobMessage
. It downloads files from quarantine, triggers scans, moves clean files to the clean bucket, and initiates asset processing.
4. API DOCUMENTATION
[POST] /api/v1/seller/products
Purpose: Create a new product.
Auth: SELLER role.
Body: 
CreateProductRequest
 (title, description, price, categoryId, tags).
Response: ApiResponse<ProductResponse> with status 201 CREATED.
[POST] /api/v1/seller/products/{productId}/files
Purpose: Upload a file to a specific product.
Auth: SELLER role.
Body: MultipartFile and fileType (e.g., ARCHIVE, PREVIEW).
Note: Triggers an async scan job. File starts in SCANNING status.
[GET] /api/v1/files/files/{uuid}/download
Purpose: Generate a temporary secure presigned URL for a clean file.
Auth: SELLER (owner) or ADMIN.
Response: Plain string URL.
5. API EXECUTION FLOW: Product Upload
Client Request: Sends MultipartFile and productId to FileController.uploadFile().
Validation: 
FileValidationService
 checks size, extension, and Tika-detected MIME type.
Storage (Quarantine): 
FileStorageService
 calculates SHA-256 and uploads file to digital-assets-quarantine.
Persistence: 
FileEntity
 is saved with status SCANNING and bucket information.
Messaging: 
ScanMessagePublisher
 sends 
FileScanJobMessage
 to RabbitMQ.
Async Processing: 
ScanWorker
 picks up the job.
Scan: 
FileScanService
 (ClamAV) scans the file.
Movement: If clean, file is moved to digital-assets-clean bucket.
Transformation: If image, 
FileProcessingService
 generates thumbnail/watermark in digital-assets-preview.
Finalization: 
FileEntity
 updated to CLEAN.
6. DATABASE STRUCTURE
products: Core product data. 
id
, seller_id, status (PENDING, APPROVED, etc.), price, version (optimistic locking).
product_files: Metadata for all files. uuid, product_id, security_status, storage_bucket, object_key, file_hash.
categories: Hierarchical categories. 
id
, parent_id, name.
file_scan_log: Audit log for security scans. file_uuid, previous_status, new_status, details.
product_review_logs: History of admin changes (approval/rejection).
7. SECURITY & ERROR HANDLING
Security
Authentication: JWT-based via Keycloak.
Authorization: @PreAuthorize used on controllers for hasRole('SELLER') or hasRole('ADMIN').
Role Mapping: KeyCloakRoleConverter extracts roles from the "realm_access" claim in the JWT.
Error Handling
AppException: Custom runtime exception for business errors.
GlobalExceptionHandler: @RestControllerAdvice that maps exceptions (AppException, Validation, OptimisticLock) to standard 
ErrorResponse
 objects via ErrorCode.
8. HOW TO USE THE SERVICE
Obtain Token: Authenticate with Keycloak to get a JWT.
Create Product: Call POST /api/v1/seller/products with your token.
Upload Asset: Use POST /api/v1/seller/products/{id}/files with the file.
Wait for Scan: Monitor file status or await async processing.
Download: Once clean, call GET /api/v1/seller/products/files/{uuid}/download.
9. EXAMPLE END-TO-END WORKFLOW
Scenario: User sells a digital painting.

Seller creates product entry (Status: PENDING).
Seller uploads "painting.zip" (Status: SCANNING, Bucket: quarantine).
RabbitMQ triggers 
ScanWorker
.
ClamAV verifies file is clean.
Worker moves file to "clean" bucket.
Admin reviews the product and clicks "Approve" (Status: APPROVED).
Customer buys product (via external service).
Customer accesses the product, triggering the secure download URL generation.