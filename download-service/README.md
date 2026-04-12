# Download Service

The Download Service is a high-performance, reactive microservice designed for secure digital asset distribution. It provides robust mechanisms for validated streaming, multi-layer watermarking, and dynamic encryption to ensure intellectual property protection and auditability.

## Table of Contents
- [Technologies](#technologies)
- [Features](#features)
- [Architecture](#architecture)
- [Prerequisites](#prerequisites)
- [Configuration](#configuration)
- [Environment Variables](#environment-variables)
- [API Endpoints](#api-endpoints)
- [Request / Response Examples](#request--response-examples)
- [Security](#security)
- [Database Schema](#database-schema)
- [Error Handling](#error-handling)
- [Audit Logging](#audit-logging)
- [Download Logic / Core Engine](#download-logic--core-engine)
- [Running the Service](#running-the-service)
- [API Documentation](#api-documentation)

## Technologies

| Category | Technology |
| :--- | :--- |
| Framework | Spring Boot 3.3.x (WebFlux) |
| Language | Java 21 |
| Database | PostgreSQL (R2DBC) |
| Cache | Redis (Reactive) |
| Security | Keycloak (OAuth2/JWT), HMAC-SHA256 |
| Storage | MinIO (Object Storage) |
| Encryption | AES-256 GCM |
| Build Tool | Maven |

## Features

### Download Management
- **Strict HMAC Binding**: Download links are bound to the User ID, Product ID, IP Address, and Device Fingerprint.
- **Secure Streaming**: Reactive file streaming using Spring WebFlux and MinIO.
- **Range Request Support**: Optimized for resumeable downloads and media streaming.

### Security & Protection
- **Dynamic Decryption**: Assets are stored encrypted and decrypted on-the-fly during the stream using KMS-managed keys.
- **Dual-Layer Watermarking**: Applies visible metadata and invisible deep-trace watermarks dynamically to the byte stream.
- **Fraud Detection**: Real-time risk evaluation based on IP velocity, device velocity, and download frequency.

### Admin Features
- **Access Revocation**: Capability to revoke license access and prevent further downloads.
- **Download Auditing**: Complete logging of all download attempts, failures, and successful streams.

## Architecture

The service follows a **Reactive Layered Architecture**, optimized for non-blocking I/O and high concurrency:
- **API Layer**: REST Controllers handling request validation and security context.
- **Service Layer**: Orchestrates business logic, including fraud checks, license validation, and stream processing.
- **Integration Layer**: Feign Clients for inter-service communication (Payment, Product, User services).
- **Utility Layer**: Optimized engines for HMAC generation, AES decryption, and Watermark injection.

## Prerequisites

- JDK 21
- Docker & Docker Compose
- PostgreSQL (Database: `download_db`)
- Redis
- Keycloak (Realm: `digital-asset`)
- MinIO

## Configuration

### application.yml

```yaml
server:
  port: 8085

spring:
  webflux:
    base-path: /download
  r2dbc:
    url: r2dbc:postgresql://${DB_HOST:postgres}:${DB_PORT:5432}/${DB_NAME:download_db}
  data:
    redis:
      host: ${REDIS_HOST:redis}
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${keycloak.server-url}/realms/${keycloak.realm}

minio:
  url: ${MINIO_URL:http://minio:9000}
  access-key: ${MINIO_ACCESS_KEY}
  secret-key: ${MINIO_SECRET_KEY}

keycloak:
  server-url: ${KEYCLOAK_SERVER_URL}
  realm: ${KEYCLOAK_REALM}

services:
  payment:
    url: ${PAYMENT_SERVICE_URL}
  product:
    url: ${PRODUCT_SERVICE_URL}

app:
  security:
    encryption-key: ${ENCRYPTION_KEY}
    signed-url-secret: ${URL_SECRET}
```

## Environment Variables

| Variable | Description | Default |
| :--- | :--- | :--- |
| `DB_HOST` | PostgreSQL Database Host | `postgres` |
| `DB_NAME` | Database Name | `download_db` |
| `REDIS_HOST` | Redis Server Host | `redis` |
| `MINIO_URL` | MinIO API Endpoint | `http://minio:9000` |
| `KEYCLOAK_SERVER_URL`| Keycloak Server URL | `http://keycloak:8080`|
| `ENCRYPTION_KEY` | Master Key for KMS | (32-char String) |
| `URL_SECRET` | Secret for HMAC Signing | (Secret String) |

## API Endpoints

### Public Endpoints
- `GET /download/actuator/health`: Service health check.
- `GET /download/v3/api-docs`: OpenAPI documentation.

### Authenticated Endpoints (User)
- `POST /api/v1/downloads/{productId}/request`: Generate a temporary HMAC-bound download token.
- `GET /api/v1/downloads/stream`: Stream the product asset using a valid token.

### Admin Endpoints
- `POST /api/v1/admin/downloads/revoke/{licenseId}`: Revoke a specific license access.

### Internal Endpoints
- Actuator metrics and info are exposed for monitoring.

## Request / Response Examples

### Request Download Token
**POST** `/api/v1/downloads/550e8400-e29b-41d4-a716-446655440000/request`

**Response:**
```json
{
  "token": "ZXhw...[Base64Payload].[HMACSignature]"
}
```

### Stream Asset
**GET** `/api/v1/downloads/stream?token=...`
**Headers:**
- `User-Agent`: (Used for fingerprinting)
- `X-OS`: Windows/Linux/Mac
- `X-Resolution`: 1920x1080
- `Range`: bytes=0-1048576 (Optional)

## Security

### Authentication
The service uses Keycloak as the Identity Provider. Security implementation relies on `spring-boot-starter-oauth2-resource-server`.
- **JWT Mapping**: Roles are extracted via `KeyCloakRoleConverter`.
- **Security Chain**: CSRF is disabled; Path-based authorization (PermitAll for health/swagger, Authenticated for others).

### Data Protection
- **AES-256 GCM**: Files are stored in MinIO with GCM encryption. The IV is prepended to the stream.
- **KMS**: Integration for secure asset key decryption (interface `KmsService`).
- **Device Fingerprinting**: SHA-256 hash generated from multiple browser/client headers to prevent token sharing.

## Database Schema

### Tables
- **`download_logs`**: Tracks every download event (User, Product, IP, Fingerprint, Timestamp, Status).
- **`download_limits`**: Enforces strict download counts per user-product license.
- **`revoked_licenses`**: Stores blacklisted license IDs.

### Relationships
- `download_limits` and `download_logs` are linked to User and Product IDs (external entity references).

## Error Handling

| HTTP Status | Message | Logic |
| :--- | :--- | :--- |
| 403 Forbidden | Access Denied: You do not own... | License validation failed |
| 429 Too Many Requests | Account Suspended / Download Blocked | Fraud risk threshold exceeded |
| 401 Unauthorized | Unauthorized | Invalid or missing JWT |
| 404 Not Found | Not Found | Resource or user not found |

**Response Format:**
```json
{
  "code": 403,
  "message": "Access Denied...",
  "result": null
}
```

## Audit Logging
Internal auditing is implemented via `DownloadLogRepository`.
- **States**: `TOKEN_ISSUED`, `TOKEN_FAILED`, `STREAM_SUCCESS`, `STREAM_FAILED`.
- Logs include full hardware footprint and IP mapping for forensic analysis.

## Download Logic / Core Engine

The download engine follows a rigorous verification pipeline:

1. **Pre-verification**: 
   - Checks ownership via `payment-service`.
   - Checks download limits (Max 5 downloads per license).
2. **Fraud Evaluation**: 
   - Queries Redis for IP/Device velocity.
   - If risk score > 0.7, the download is blocked.
3. **Token Generation**: 
   - Creates a short-lived (1 hour) HMAC-SHA256 token bound to current network/device parameters.
4. **Streaming & Transformation**:
   - Fetches encrypted stream from MinIO.
   - Reconstitutes Stream with `CipherInputStream` (AES/GCM).
   - Injects visible header and invisible footer watermarks on-the-fly.
   - Streams transformed bytes directly to the client as `DataBuffer` Flux.

## Running the Service

### Maven
```bash
./mvnw clean spring-boot:run
```

### Docker
```bash
docker build -t download-service .
docker run -p 8085:8085 download-service
```

## API Documentation
Once running, the Swagger UI is available at:
`http://localhost:8085/download/swagger-ui.html`
