# Payment Service

The `payment-service` is a core microservice in the Digital Asset Management marketplace. It handles payment processing, order management, license key generation for digital products, revenue distribution to sellers, withdrawal management, and complete seller analytics.

## Overview

This service implements a complete payment and revenue management pipeline. It orchestrates the checkout flow, integrates with Stripe for payment processing, automatically generates license keys upon successful payment, distributes revenue between platform and sellers (70/30 split), and provides comprehensive seller analytics including revenue stats, top products, and withdrawal management.

## Architecture

### System Context Diagram

```mermaid
graph TB
    subgraph "External Systems"
        KC[Keycloak<br/>Identity Provider]
        SP[Stripe<br/>Payment Gateway]
    end
    
    subgraph "Payment Service"
        API[API Layer<br/>REST Controllers]
        SVC[Service Layer<br/>Business Logic]
        REP[Repository Layer<br/>Data Access]
        WEB[Stripe Webhook<br/>Event Handler]
    end
    
    subgraph "Infrastructure"
        PG[(PostgreSQL<br/>Payment Database)]
    end
    
    subgraph "Dependent Services"
        CS[Cart Service<br/>Cart Management]
        PS[Product Service<br/>Product Validation]
        US[User Service<br/>User Information]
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
    REP --> PG
    
    SVC --> CS
    SVC --> PS
    SVC --> US
    SVC --> SP
    
    SP --> WEB
    WEBHOOK[Stripe Webhook] --> API
```

## Key Features

- **Complete Checkout Flow**: Integrates with Cart Service to retrieve cart items and Product Service to validate products before order creation
- **Stripe Payment Integration**: Creates Payment Intents and handles webhook events for payment confirmation
- **Automatic License Generation:**: Generates unique license keys (format: XXXXX-XXXXX-XXXXX-XXXXX-XXXXX) for digital products after successful payment
- **Revenue Distribution**: Automatically calculates 30% platform fee and distributes 70% to sellers
- **Seller Analytics Dashboard**: Comprehensive stats including revenue, orders, top products, and customer insights
- **Seller Ranking System**: Top sellers ranking by earnings, sales volume, orders, and ratings
- **Withdrawal Management**: Sellers can request withdrawals, with admin processing workflow
- **Order History & Ownership**: Track user purchase history and verify product ownership for downloads
- **Refund Handling**: 30-day refund window with admin approval workflow
- **Activity Logging**: Complete audit trail for seller activities (orders, product approvals, reviews, withdrawals)

## Tech Stack

| Category            | Technology                              | Purpose                              |
|--------------------|------------------------------------------|--------------------------------------|
| Language           | Java 17                                 | Programming language                 |
| Framework          | Spring Boot 3.x                         | Application framework                |
| Security           | Spring Security + OAuth2 + Keycloak     | Authentication via Keycloak JWT      |
| Service Discovery  | Spring Cloud OpenFeign                  | Inter-service communication          |
| ORM                | Spring Data JPA                         | Database operations                  |
| Database           | PostgreSQL 14+                          | Relational database (payment_db)     |
| Payment Gateway    | Stripe SDK                              | Payment processing                   |
| API Docs           | Springdoc OpenAPI                       | API documentation (Swagger UI)       |
| Code Generation    | Lombok                                  | Boilerplate reduction                |


## API Design & Roles

### 1. Public API (`/api/v1/public/products`)
- No authentication required
- View top selling products across platform

---

### 2. User API (`/api/v1/payments`, `/api/v1/orders`)
- Requires authenticated user (**BUYER** role)
- Process checkout and create orders
- View personal order history
- Check product ownership
- Request refunds (within 30 days)

---

### 3. Seller API (`/api/v1/seller`)
- Requires **SELLER** role
- View orders containing seller's products
- View revenue statistics (daily/monthly/period)
- View top selling products
- Request withdrawals
- View withdrawal history
- View seller activity log

---

### 4. Admin API (`/api/v1/admin`)
- Requires **ADMIN** role
- Process withdrawal requests
- Approve/reject refund requests
- View platform-wide revenue analytics

## API Endpoints

### Payment APIs (Authenticated)

| Method | Endpoint                          | Description                              |
|--------|----------------------------------|------------------------------------------|
| POST   | /api/v1/payments/checkout        | Process checkout and create order        |
| POST   | /api/v1/payments/stripe          | Create Stripe Payment Intent             |
| POST   | /api/v1/webhooks/stripe          | Stripe webhook handler (public)          |

---

### Order APIs (Authenticated - BUYER)

| Method | Endpoint                          | Description                              |
|--------|----------------------------------|------------------------------------------|
| GET    | /api/v1/orders/{id}              | Get order details by ID                  |
| GET    | /api/v1/orders/my-orders         | Get paginated user orders                |
| GET    | /api/v1/orders/my-orders/stats   | Get user order statistics                |
| GET    | /api/v1/orders/{id}/items        | Get items in specific order              |
| GET    | /api/v1/orders/ownership         | Check product ownership                  |
| GET    | /api/v1/orders/history/{userId}  | Get complete order history               |

---

### Refund APIs (Authenticated - BUYER)

| Method | Endpoint                         | Description                              |
|--------|----------------------------------|------------------------------------------|
| POST   | /api/v1/refunds/request         | Request refund for purchased product     |

---

### Seller APIs (SELLER role)

| Method | Endpoint                              | Description                              |
|--------|----------------------------------------|------------------------------------------|
| GET    | /api/v1/seller/activities             | Get seller activity log                  |
| GET    | /api/v1/seller/orders                 | Get orders containing seller's products  |
| GET    | /api/v1/seller/revenue/stats          | Get revenue statistics                   |
| GET    | /api/v1/seller/revenue/daily          | Get daily revenue for a month            |
| GET    | /api/v1/seller/stats/{sellerId}       | Get seller aggregated stats              |
| GET    | /api/v1/seller/top-products           | Get seller's top selling products        |
| POST   | /api/v1/seller/withdrawals            | Request withdrawal                       |
| GET    | /api/v1/seller/withdrawals            | Get withdrawal history                   |

---

### Top Sellers APIs (Public / Partial Auth)

| Method | Endpoint                                      | Description                                      |
|--------|-----------------------------------------------|--------------------------------------------------|
| GET    | /api/v1/seller/top-sellers                    | Top sellers (earnings/sales/rating/orders)       |
| GET    | /api/v1/seller/top-sellers/by-earnings        | Top sellers by earnings                          |
| GET    | /api/v1/seller/top-sellers/by-sales           | Top sellers by sales volume                      |
| GET    | /api/v1/seller/top-sellers/by-rating          | Top sellers by rating                            |
| GET    | /api/v1/public/products/top-selling           | Top selling products platform-wide               |

---

## Database Structure

### orders table

| Column        | Type            | Description                         |
|---------------|----------------|-------------------------------------|
| id            | UUID           | Primary key                         |
| user_id       | VARCHAR(255)   | Buyer user ID                       |
| status        | VARCHAR(50)    | PENDING / PAID / FAILED / REFUNDED  |
| total_amount  | DECIMAL(12,2)  | Order total                         |
| created_at    | TIMESTAMP      | Creation timestamp                  |
| updated_at    | TIMESTAMP      | Last update timestamp               |

---

### order_items table

| Column             | Type            | Description                     |
|--------------------|----------------|---------------------------------|
| id                 | UUID           | Primary key                     |
| order_id           | UUID           | Foreign key to orders           |
| product_id         | UUID           | Product ID                      |
| seller_id          | UUID           | Seller user ID                  |
| price_at_purchase  | DECIMAL(12,2)  | Price at time of purchase       |
| quantity           | INTEGER        | Quantity purchased              |

---

### license_keys table

| Column        | Type            | Description                         |
|---------------|----------------|-------------------------------------|
| id            | UUID           | Primary key                         |
| order_item_id | UUID           | Foreign key to order_items          |
| product_id    | UUID           | Product ID                          |
| user_id       | VARCHAR(255)   | Owner user ID                       |
| key_string    | VARCHAR(50)    | Unique license key                  |
| status        | VARCHAR(20)    | ACTIVE / REVOKED                    |
| issued_at     | TIMESTAMP      | Issuance timestamp                  |

---

### payments table

| Column                   | Type            | Description                          |
|--------------------------|----------------|--------------------------------------|
| id                       | UUID           | Primary key                          |
| order_id                 | UUID           | Foreign key to orders                |
| provider                 | VARCHAR(20)    | STRIPE / PAYPAL                      |
| provider_transaction_id  | VARCHAR(255)   | Stripe PaymentIntent ID              |
| amount                   | DECIMAL(12,2)  | Payment amount                       |
| status                   | VARCHAR(20)    | PENDING / SUCCESS / FAILED / REFUNDED|
| created_at               | TIMESTAMP      | Creation timestamp                   |

---

### seller_revenue table

| Column         | Type            | Description                  |
|----------------|----------------|------------------------------|
| id             | UUID           | Primary key                  |
| seller_id      | UUID           | Seller user ID               |
| order_item_id  | UUID           | Foreign key to order_items   |
| gross_amount   | DECIMAL(12,2)  | Original sale amount         |
| platform_fee   | DECIMAL(12,2)  | 30% platform fee             |
| net_earnings   | DECIMAL(12,2)  | 70% seller earnings          |
| status         | VARCHAR(20)    | PENDING / CLEARED / ROLLED_BACK |
| created_at     | TIMESTAMP      | Creation timestamp           |

---

### seller_stats table

| Column            | Type            | Description                     |
|-------------------|----------------|---------------------------------|
| seller_id         | UUID           | Primary key                     |
| total_items_sold  | BIGINT         | Total quantity sold             |
| total_earnings    | DECIMAL(12,2)  | Total earnings                  |
| total_orders      | BIGINT         | Total orders received           |
| unique_customers  | BIGINT         | Distinct customers              |
| average_rating    | FLOAT          | Average seller rating           |
| total_reviews     | BIGINT         | Total reviews received          |
| created_at        | TIMESTAMP      | Creation timestamp              |
| updated_at        | TIMESTAMP      | Last update timestamp           |

---

### withdrawal_requests table

| Column            | Type            | Description                              |
|-------------------|----------------|------------------------------------------|
| id                | UUID           | Primary key                              |
| seller_id         | UUID           | Seller user ID                           |
| amount            | DECIMAL(12,2)  | Withdrawal amount                        |
| bank_name         | VARCHAR(100)   | Bank name                                |
| account_number    | VARCHAR(50)    | Bank account number                      |
| account_name      | VARCHAR(100)   | Account holder name                      |
| status            | VARCHAR(20)    | PENDING / PROCESSING / COMPLETED / FAILED|
| transaction_id    | VARCHAR(255)   | External transaction ID                  |
| failure_reason    | VARCHAR(255)   | Failure reason                           |
| created_at        | TIMESTAMP      | Creation timestamp                       |
| updated_at        | TIMESTAMP      | Last update timestamp                    |
| completed_at      | TIMESTAMP      | Completion timestamp                     |

---

### refund_requests table

| Column        | Type            | Description                         |
|---------------|----------------|-------------------------------------|
| id            | UUID           | Primary key                         |
| order_id      | UUID           | Foreign key to orders               |
| user_id       | VARCHAR(255)   | Requester user ID                   |
| reason        | TEXT           | Refund reason                       |
| status        | VARCHAR(20)    | PENDING / APPROVED / REJECTED       |
| requested_at  | TIMESTAMP      | Request timestamp                   |
| resolved_at   | TIMESTAMP      | Resolution timestamp                |

---

### seller_activity_logs table

| Column        | Type            | Description                                      |
|---------------|----------------|--------------------------------------------------|
| id            | UUID           | Primary key                                      |
| seller_id     | UUID           | Seller user ID                                   |
| type          | VARCHAR(50)    | ORDER / PRODUCT_APPROVED / REVIEW / WITHDRAWAL   |
| title         | VARCHAR(200)   | Activity title                                   |
| description   | VARCHAR(500)   | Activity description                             |
| amount        | DECIMAL(12,2)  | Associated amount                                |
| status        | VARCHAR(20)    | SUCCESS / PENDING / FAILED                       |
| reference_id  | VARCHAR(255)   | Reference to related entity                      |
| created_at    | TIMESTAMP      | Creation timestamp                               |


## Environment Variables

```yaml
# Database
DB_HOST: localhost
DB_PORT: 5433
DB_NAME: payment_db
DB_USER: payment_user
DB_PASSWORD: payment123

# Stripe
STRIPE_SECRET_KEY: sk_live_xxx
STRIPE_PUBLIC_KEY: pk_live_xxx
STRIPE_WEBHOOK_SECRET: whsec_xxx

# Service URLs
CART_SERVICE_URL: http://localhost:8084/cart
PRODUCT_SERVICE_URL: http://localhost:8083/product/api/v1
USER_SERVICE_URL: http://localhost:8082/user

# Keycloak
KEYCLOAK_SERVER_URL: http://localhost:8080
KEYCLOAK_REALM: digital-asset
KEYCLOAK_CLIENT_ID: auth-service
KEYCLOAK_CLIENT_SECRET: auth-service-secret

# Server
SERVER_PORT: 8086
CONTEXT_PATH: /payment
```

## Local Development Setup
### Prerequisites
- Docker & Docker Compose (for PostgreSQL)
- JDK 17+
- Maven 3.8+
- Stripe Account (for testing)
- Keycloak Server

## Database Setup
```bash
-- Create database and user
CREATE DATABASE payment_db;
CREATE USER payment_user WITH PASSWORD 'payment123';
GRANT ALL PRIVILEGES ON DATABASE payment_db TO payment_user;
```

## Run Locally
```bash
# 1. Clone repository
git clone https://github.com/quinquin123/Digital-asset-management.git
cd payment-service

# 2. Build project
mvn clean package

# 3. Set environment variables
export STRIPE_SECRET_KEY=sk_test_xxx
export STRIPE_PUBLIC_KEY=pk_test_xxx
export STRIPE_WEBHOOK_SECRET=whsec_xxx

# 4. Run service
java -jar target/payment-service.jar

# Or with Maven
mvn spring-boot:run
```

## Run with Docker Compose
```bash
version: '3.8'
services:
  postgres:
    image: postgres:15
    environment:
      POSTGRES_DB: payment_db
      POSTGRES_USER: payment_user
      POSTGRES_PASSWORD: payment123
    ports:
      - "5433:5432"
    volumes:
      - postgres_data:/var/lib/postgresql/data

volumes:
  postgres_data:
```

## Testing APIs
### Process Checkout
```bash
curl -X POST "http://localhost:8086/payment/api/v1/payments/checkout" \
  -H "Authorization: Bearer {user_token}"
```
### Create Payment Intent
```bash
curl -X POST "http://localhost:8086/payment/api/v1/payments/stripe" \
  -H "Authorization: Bearer {user_token}" \
  -H "Content-Type: application/json" \
  -d '{"orderId": "550e8400-e29b-41d4-a716-446655440000"}'
```
### Get My Orders
```bash
curl -X GET "http://localhost:8086/payment/api/v1/orders/my-orders?page=0&size=10" \
  -H "Authorization: Bearer {user_token}"
```
### Get Seller Stats
```bash
curl -X GET "http://localhost:8086/payment/api/v1/seller/stats/{sellerId}" \
-H "Authorization: Bearer {seller_token}"
```
### Request Withdrawal (Seller)
```bash
curl -X POST "http://localhost:8086/payment/api/v1/seller/withdrawals?sellerId={sellerId}" \
-H "Authorization: Bearer {seller_token}" \
-H "Content-Type: application/json" \
-d '{
"amount": 500000,
"bankName": "Vietcombank",
"accountNumber": "123456789",
"accountName": "Nguyen Van A"
}'
```
### Get Top Sellers
```bash
curl -X GET "http://localhost:8086/payment/api/v1/seller/top-sellers?limit=10&sortBy=earnings"
```

## Business Logic & Calculations
### Revenue Distribution Formula
- Gross Amount = Price × Quantity
- Platform Fee (30%) = Gross Amount × 0.30
- Seller Earnings (70%) = Gross Amount × 0.70
### License Key Format
```bash
XXXXX-XXXXX-XXXXX-XXXXX-XXXXX
```
- 25 characters total
- 5 groups of 5 characters
- Uppercase letters A-Z and numbers 0-9
- Unique across system
### Refund Eligibility
- Order must be in PAID status
- Request within 30 days of order creation
- One refund request per order
- Admin approval required
### Withdrawal Requirements
- Minimum withdrawal: 50,000 VND
- Requires bank account information
- Admin processing required

## Troubleshooting
### Issue 1: Payment webhook not received
```bash
# Check webhook secret
echo $STRIPE_WEBHOOK_SECRET

# Check logs
docker logs payment-service | grep "webhook"
```
### Issue 2: License keys not generated
```bash
SELECT status FROM payments WHERE provider_transaction_id = '{intent_id}';
SELECT status FROM orders WHERE id = '{order_id}';
docker logs payment-service | grep "LicenseGenerator"
```
### Issue 3: Seller stats not updating
```bash
SELECT seller_id FROM order_items WHERE order_id = '{order_id}';
SELECT * FROM seller_stats WHERE seller_id = '{seller_id}';
docker logs payment-service | grep "SellerStatsUpdate"
```
### Issue 4: Cannot verify product ownership
```bash
SELECT status FROM orders WHERE user_id = '{user_id}' AND id = '{order_id}';
SELECT * FROM license_keys WHERE user_id = '{user_id}' AND product_id = '{product_id}';
curl "http://localhost:8086/payment/api/v1/orders/ownership?productId={product_id}" \
-H "Authorization: Bearer {user_token}"
```
### Issue 5: Withdrawal request fails
```bash
SELECT total_earnings FROM seller_stats WHERE seller_id = '{seller_id}';

SELECT COUNT(*) FROM withdrawal_requests
WHERE seller_id = '{seller_id}'
AND status IN ('PENDING', 'PROCESSING');
```

## API Documentation
- Swagger UI: http://localhost:8086/payment/swagger-ui.html
- OpenAPI JSON: http://localhost:8086/payment/v3/api-docs