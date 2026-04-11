# User Service

User Service is a microservice responsible for user management, authentication, authorization, device fingerprinting, risk assessment, and seller approval workflows. It integrates with Keycloak for identity management and uses JWT-based security.

## Table of Contents

- [Technologies](#technologies)
- [Features](#features)
- [Architecture](#architecture)
- [Prerequisites](#prerequisites)
- [Configuration](#configuration)
- [API Endpoints](#api-endpoints)
- [Security](#security)
- [Database Schema](#database-schema)
- [Error Handling](#error-handling)
- [Audit Logging](#audit-logging)
- [Device Management & Risk Engine](#device-management--risk-engine)
- [Running the Service](#running-the-service)
- [License](#license)

## Technologies

| Technology | Version | Purpose |
|------------|---------|---------|
| Java | 17+ | Core language |
| Spring Boot | 3.x | Application framework |
| Spring Security | 6.x | Authentication & authorization |
| Spring Data JPA | - | Database access |
| PostgreSQL | - | Primary database |
| Keycloak | - | Identity management |
| Flyway | - | Database migration |
| Swagger/OpenAPI | 3.0 | API documentation |

## Features

### User Management
- User registration (with Keycloak sync)
- Profile retrieval and updates
- Role-based access control (BUYER, SELLER, ADMIN)
- User status management (ACTIVE, PENDING_SELLER, SUSPENDED)

### Admin Features
- User suspension/lift suspension
- Seller request approval/rejection
- View all user profiles
- Role assignment via Keycloak

### Seller Workflow
- Users can request seller status with a reason
- Admin reviews and approves/rejects requests
- Automatic Keycloak role assignment upon approval

### Device Management & Security
- Device fingerprinting and tracking
- Trust status management (ACTIVE, FLAGGED, BLOCKED)
- Risk score calculation for each device
- Access decisions based on device trust and risk

### Audit & Compliance
- Comprehensive audit logging
- Action tracking with metadata
- IP address logging

## Architecture



## Prerequisites

- Java 17 or higher
- PostgreSQL database
- Keycloak instance configured with realm `digital-asset`
- Maven/Gradle for building

## Configuration

### Application Properties (`application.yml`)

```yaml
server:
  port: 8082
  servlet:
    context-path: /user

spring:
  datasource:
    url: jdbc:postgresql://localhost:5433/user_db
    username: auth_user
    password: auth123

keycloak:
  server-url: http://localhost:8080
  realm: digital-asset
  client-id: auth-service
  client-secret: "auth-service-secret"
```

## Environment Variables

| Variable                   | Description                   | Default                                      |
|----------------------------|-------------------------------|----------------------------------------------|
| DB_URL                     | PostgreSQL connection URL     | jdbc:postgresql://localhost:5433/user_db     |
| DB_USERNAME                | Database username             | auth_user                                    |
| DB_PASSWORD                | Database password             | auth123                                      |
| KEYCLOAK_URL               | Keycloak server URL           | http://localhost:8080                        |
| KEYCLOAK_CLIENT_SECRET     | Keycloak client secret        | auth-service-secret                          |

---

## API Endpoints

### Public Endpoints

| Method | Endpoint              | Description              |
|--------|----------------------|--------------------------|
| POST   | /api/v1/users        | Register new user        |
| GET    | /api/v1/profiles     | Get user profile         |
| GET    | /api/v1/users        | List users (public)      |

---

### Authenticated Endpoints (USER)

| Method | Endpoint                                   | Description                         |
|--------|--------------------------------------------|-------------------------------------|
| GET    | /api/v1/users/me                           | Get current user profile            |
| PUT    | /api/v1/users/me                           | Update current user profile         |
| POST   | /api/v1/users/me/seller-request            | Request seller status               |
| GET    | /api/v1/users/me/devices                   | Get user's devices                  |
| DELETE | /api/v1/users/me/devices/{hash}            | Remove a device                     |
| PATCH  | /api/v1/users/me/devices/{hash}/trust      | Update device trust status          |

---

### Admin Endpoints

| Method | Endpoint                                         | Description                              |
|--------|--------------------------------------------------|------------------------------------------|
| GET    | /api/v1/admin/users                              | Get all pending seller requests          |
| POST   | /api/v1/admin/users/suspensions                  | Suspend a user                           |
| DELETE | /api/v1/admin/users/suspensions                  | Lift user suspension                     |
| POST   | /api/v1/admin/users/{userId}/approve-seller      | Approve seller status                    |
| POST   | /api/v1/admin/users/{requestId}/approve          | Approve seller request                   |
| POST   | /api/v1/admin/users/{requestId}/reject           | Reject seller request                    |
| GET    | /api/v1/users/all                               | Get all user profiles                    |

---

### Internal Endpoints

| Method | Endpoint                  | Description                                   |
|--------|---------------------------|-----------------------------------------------|
| POST   | /internal/user-context    | Evaluate user access context (risk assessment)|

---

## Request / Response Examples

### Register User

```bash
POST /api/v1/users
{
  "username": "john_doe",
  "email": "john@example.com",
  "password": "securePassword123",
  "firstName": "John",
  "lastName": "Doe",
  "phoneNumber": "1234567890"
}
```

### Request Seller Status
```bash
POST /api/v1/users/me/seller-request
{
  "reason": "I want to sell digital assets on the platform"
}
```

### Evaluate User Context (Internal)
```bash
POST /internal/user-context
{
  "userId": "uuid-123",
  "deviceHash": "device-fingerprint-hash",
  "ip": "192.168.1.100",
  "action": "DOWNLOAD"
}
```

## Security
### JWT Authentication
- JWT tokens are validated using Keycloak as the issuer
- Custom JwtDecoder parses tokens without remote validation
- Roles extracted from realm_access claim

---

### Role Hierarchy
- BUYER: Browse and purchase assets
- SELLER: List assets for sale
- ADMIN: Full system access, user management

---

### CORS Configuration
- Allowed origin: http://localhost:5173
- Allowed methods: GET, POST, PUT, DELETE, OPTIONS

---

### Security Headers
- CSRF disabled (stateless API)
- JWT-based authentication required for protected endpoints

---

## Database Schema

### Tables

| Table             | Description                              |
|------------------|------------------------------------------|
| user_profile     | User profile information                 |
| user_devices     | Registered devices with trust scores     |
| seller_requests  | Seller approval requests                 |
| user_audit_logs  | Audit trail for user actions             |

---

## Error Handling

### Error Codes

| Code | Message                                     | HTTP Status            |
|------|---------------------------------------------|------------------------|
| 400  | Email existed, please choose another one    | BAD_REQUEST            |
| 400  | Username existed, please choose another one | BAD_REQUEST            |
| 401  | Login said invalid or expired               | UNAUTHORIZED           |
| 403  | Access denied                               | FORBIDDEN              |
| 404  | Profile not found                           | NOT_FOUND              |
| 404  | User not existed                            | NOT_FOUND              |
| 409  | Request already exists                      | CONFLICT               |
| 500  | Unknown Exception                           | INTERNAL_SERVER_ERROR  |

### Error Response Format
```bash
{
  "code": 404,
  "status": 404,
  "message": "User not existed",
  "error": "Not Found",
  "path": "/api/v1/users/me"
}
```
---
## Audit Logging

All critical actions are logged with metadata:

| Action               | Description                                      |
|---------------------|--------------------------------------------------|
| SUSPEND_USER        | Admin suspends a user                            |
| LIFT_SUSPENSION     | Admin lifts user suspension                      |
| APPROVE_SELLER      | Admin approves seller status                     |
| ACCESS_DENIED       | User denied access due to risk/suspension        |
| ACCESS_GRANTED      | User granted access                              |
| NEW_DEVICE          | New device registered                            |
| DELETE_DEVICE       | Device removed                                   |
| UPDATE_DEVICE_TRUST | Device trust status changed                      |

---
## Device Management & Risk Engine
### Device Status
- ACTIVE: Normal device, allowed access
- FLAGGED: Suspicious device, restricted actions
- BLOCKED: Denied all access

### Risk Assessment

The DecisionEngineService evaluates each request:

- Identity Check: User exists and not suspended
- Device Validation: Device trust status
- Risk Calculation:
- Action sensitivity (e.g., DOWNLOAD +0.05 risk)
- Device hash validity
- Historical behavior

### Access Decision
- Risk > 0.8 → Denied, device flagged
- FLAGGED device + DOWNLOAD → Denied
- BLOCKED device → Denied

### Device Trust Management

Users can:

- View all devices
- Remove devices
- Update trust status (ACTIVE / FLAGGED / BLOCKED)
---

## Running the Service
### Using Maven
```bash
# Build
mvn clean package

# Run
java -jar target/user-service-1.0.0.jar
```

### Using Docker
```bash
# Build image
docker build -t user-service .

# Run container
docker run -p 8082:8082 \
-e DB_URL=jdbc:postgresql://host.docker.internal:5433/user_db \
-e DB_USERNAME=auth_user \
-e DB_PASSWORD=auth123 \
user-service
```

## API Documentation
- Swagger UI: http://localhost:8082/user/swagger-ui.html
- OpenAPI JSON: http://localhost:8082/user/v3/api-docs