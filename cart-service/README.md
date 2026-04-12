# Cart Service

The Cart Service is a specialized microservice responsible for managing the shopping lifecycle of digital assets. It provides high-performance cart persistence, real-time price validation, platform fee calculations, and seamless synchronization between guest and authenticated sessions.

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
- [Running the Service](#running-the-service)
- [API Documentation](#api-documentation)

## Technologies

| Category | Technology |
| :--- | :--- |
| Framework | Spring Boot 3.3.x (WebMVC) |
| Language | Java 21 |
| Database | PostgreSQL (JPA/Hibernate) |
| Security | Keycloak (OAuth2/JWT) |
| Communication | OpenFeign |
| API Docs | SpringDoc OpenAPI (Swagger) |
| Build Tool | Maven |

## Features

### Cart Management
- **Persistence**: Server-side storage of cart items linked to User IDs.
- **Selection Control**: Users can toggle specific items for checkout without removing them from the cart.
- **Auto-Cleanup**: One-click functionality to clear the entire cart.

### Business Logic & Validation
- **Real-time Price Sync**: Automatically refreshes cart prices based on the latest data from the Product Service.
- **Price Change Guardians**: Detects price fluctuations; invalidates items if price changes by >10% and warns if >5%.
- **Fee Calculation**: Automated calculation of a 10% platform fee on the subtotal.
- **Ownership Verification**: Automatically prevents users from adding products they already own or their own products (Seller protection).

### Advanced Utilities
- **Guest Syncing**: Merges guest-session items into the authenticated user's cart upon login.
- **Coupon System**: Support for applying/removing discount codes with dynamic total recalculation.
- **Checkout Preparation**: Generates a validated checkout payload ready for the Payment Service.

## Architecture

The service follows a **Use Case Driven Architecture** (Clean Architecture principles):
- **Controller**: Exposes REST endpoints and delegates to specific Use Case interfaces.
- **Use Cases**: Distinct interfaces for every operation (e.g., `AddToCartUseCase`, `SyncCartUseCase`) ensuring high modularity.
- **Service Implementation**: Centralized logic in `CartServiceImpl` coordinating between repositories and external clients.
- **Feign Clients**: Declarative REST clients for communication with the `Product Service`.

## Prerequisites

- JDK 21
- Docker & Docker Compose
- PostgreSQL (Database: `cart_db`)
- Keycloak (Realm: `digital-asset`)

## Configuration

### application.yml

```yaml
server:
  port: 8084
  servlet:
    context-path: /cart

spring:
  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5433}/${DB_NAME:cart_db}
  jpa:
    hibernate:
      ddl-auto: update
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${keycloak.server-url}/realms/${keycloak.realm}

keycloak:
  server-url: http://localhost:8081
  realm: digital-asset

product-service:
  url: http://localhost:8083/product
```

## Environment Variables

| Variable | Description | Default |
| :--- | :--- | :--- |
| `DB_HOST` | PostgreSQL Database Host | `localhost` |
| `DB_PORT` | PostgreSQL Database Port | `5433` |
| `DB_NAME` | Database Name | `cart_db` |
| `DB_USER` | Database Username | `cart_user` |
| `KEYCLOAK_SERVER_URL` | Keycloak Server URL | `http://localhost:8081` |
| `PRODUCT_SERVICE_URL` | Internal URL for Product Service | `http://localhost:8083/product` |

## API Endpoints

### Public Endpoints
- `GET /cart/actuator/health`: Service health check.
- `GET /cart/v3/api-docs`: OpenAPI documentation.

### Authenticated Endpoints (Cart)
- `GET /api/cart`: Retrieve the current user's cart.
- `POST /api/cart/items`: Add a product to the cart.
- `DELETE /api/cart/items/{productId}`: Remove a product.
- `PUT /api/cart/sync`: Merge guest cart items into the authenticated cart.
- `PATCH /api/cart/items/{productId}/selection`: Select/Deselect item for checkout.
- `POST /api/cart/validate`: Run validation (price, availability, ownership).
- `POST /api/cart/refresh`: Sync all items with current store prices.
- `POST /api/cart/coupon`: Apply a discount code.
- `GET /api/cart/estimate`: Get estimated totals (Subtotal, Fee, Discount, Total).
- `POST /api/cart/checkout`: Prepare final payload for payment.

## Request / Response Examples

### Add Item to Cart
**POST** `/api/cart/items`
```json
{
  "productId": "550e8400-e29b-41d4-a716-446655440000"
}
```

### Cart Response
```json
{
  "code": 200,
  "message": "Success",
  "result": {
    "items": [
      {
        "productId": "...",
        "productName": "Sleek Assets Pack",
        "currentPrice": 49.99,
        "isSelected": true,
        "warnings": []
      }
    ],
    "subtotal": 49.99,
    "platformFee": 5.00,
    "total": 54.99
  }
}
```

## Security

- **JWT Integration**: Auth is handled via Keycloak. Roles and User identity are extracted from the Bearer token.
- **Context Extraction**: The system expects an `X-User-Id` header (typically injected by the API Gateway after JWT validation).
- **Method Security**: Enabled for granular access control.

## Database Schema

- **`carts`**: Main table storing User IDs and active Coupon codes.
- **`cart_items`**: Stores itemized product data including `added_price` (to track fluctuations) and selection status.
- **Relationship**: 1:N between `carts` and `cart_items` with Cascade Delete and Orphan Removal.

## Error Handling

| HTTP Status | Exception / Scenario |
| :--- | :--- |
| 400 Bad Request | `AlreadyOwnedException`: Attempting to buy own/owned product. |
| 400 Bad Request | `DuplicateProductException`: Item already in cart. |
| 404 Not Found | `ResourceNotFoundException`: Cart or Product not found. |
| 409 Conflict | `PriceChangedException`: Significant price change detected. |

## Running the Service

### Maven
```bash
./mvnw clean spring-boot:run
```

### Docker
```bash
docker build -t cart-service .
docker run -p 8084:8084 cart-service
```

## API Documentation
Interactive documentation available at:
`http://localhost:8084/cart/swagger-ui.html`
