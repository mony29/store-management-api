# Store Management API

A REST backend for a small retail store, built with Spring Boot. It covers the day-to-day basics: a product catalog, point-of-sale checkout, stock adjustments with a full audit trail, and role-based access for staff.

## Features

- **JWT authentication** with three staff roles: `ADMIN`, `MANAGER` and `CASHIER`.
- **Product catalog** with categories, SKU/barcode uniqueness, soft delete and a computed `lowStock` flag.
- **POS checkout**: one transaction validates stock, deducts inventory, snapshots prices and writes the audit records.
- **Inventory control**: restock, damage and return adjustments, plus a paginated movement history per product.
- **Immutable stock ledger**: every change to stock quantity (sales included) is recorded in `stock_movements`.
- **Concurrency safety**: products carry a `@Version` column, so two cashiers selling the last unit at the same time can't both succeed.
- **Consistent errors** using RFC 7807 `ProblemDetail` responses.
- **Flyway migrations** with Hibernate set to `validate`, so the schema is owned by SQL, not by the ORM.

## Tech stack

| Area | Choice |
|---|---|
| Language / runtime | Java 25 |
| Framework | Spring Boot 4.2.0 (Web MVC, Data JPA, Validation, Security) |
| Database | PostgreSQL 17 |
| Migrations | Flyway |
| Auth | Spring Security + JJWT 0.12.6, BCrypt password hashing |
| Build | Maven (wrapper included) |
| Boilerplate | Lombok |

## Getting started

### Prerequisites

- JDK 25
- A PostgreSQL database named `store_management` (the included Docker Compose file gives you one)

### 1. Start PostgreSQL

```bash
docker compose up -d
```

This starts Postgres 17 on `localhost:5432` with database `store_management`, user `postgres`, password `postgres`.

> **Heads up:** [application.yml](src/main/resources/application.yml) defaults to the password `postgres_pwd`, but the Compose file sets `postgres`. Override one of them. The simplest way is an environment variable, shown in the next step.

### 2. Run the app

```bash
SPRING_DATASOURCE_PASSWORD=postgres ./mvnw spring-boot:run
```

On first start, Flyway creates the schema from [V1__init.sql](src/main/resources/db/migration/V1__init.sql). The API is then available at `http://localhost:8080`.

To build and run a jar instead:

```bash
./mvnw clean package
java -jar target/demo-0.0.1-SNAPSHOT.jar
```

### Configuration

Everything lives in [application.yml](src/main/resources/application.yml). Any property can be overridden with the matching environment variable.

| Setting | Env var | Default |
|---|---|---|
| Database URL | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/store_management` |
| Database user | `SPRING_DATASOURCE_USERNAME` | `postgres` |
| Database password | `SPRING_DATASOURCE_PASSWORD` | `postgres_pwd` |
| JWT signing secret | `JWT_SECRET` | a built-in development key |
| Token lifetime | `APP_JWT_EXPIRATION_MS` | `86400000` (24 hours) |

`JWT_SECRET` must be a **Base64-encoded** value of at least 256 bits. Generate one with:

```bash
openssl rand -base64 64
```

**Always set your own `JWT_SECRET` outside local development.** The default is committed to the repository.

## Roles and permissions

| Endpoint | ADMIN | MANAGER | CASHIER |
|---|:-:|:-:|:-:|
| Register / login | public | public | public |
| Browse categories, products, orders | ✅ | ✅ | ✅ |
| Create category / product | ✅ | ✅ | ❌ |
| Deactivate product | ✅ | ✅ | ✅ (see [limitations](#known-limitations)) |
| Checkout (create order) | ✅ | ✅ | ✅ |
| Adjust stock / view stock history | ✅ | ✅ | ❌ |

All endpoints other than `/api/auth/**` require an `Authorization: Bearer <token>` header.

## API reference

### Auth

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Create a staff account and return a token (`201`) |
| `POST` | `/api/auth/login` | Log in and return a token |

### Categories

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/categories` | Create a category (`ADMIN`, `MANAGER`) |
| `GET` | `/api/categories` | List all categories |
| `GET` | `/api/categories/{id}` | Get one category |

### Products

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/products` | Create a product (`ADMIN`, `MANAGER`) |
| `GET` | `/api/products` | List **active** products, paginated (default sort: `name`) |
| `GET` | `/api/products/{id}` | Get one product |
| `DELETE` | `/api/products/{id}` | Soft-delete (deactivate) a product (`204`) |

### Orders (POS)

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/orders` | Check out a cart (`201`) |
| `GET` | `/api/orders` | List orders, newest first, paginated. Line items are omitted from the list view. |
| `GET` | `/api/orders/{id}` | Get one order with its line items |

### Inventory

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/inventory/adjust-stock` | Record a `RESTOCK`, `DAMAGE` or `RETURN` (`ADMIN`, `MANAGER`) |
| `GET` | `/api/inventory/products/{productId}/movements` | Paginated movement history, newest first (`ADMIN`, `MANAGER`) |

Paginated endpoints accept the standard Spring parameters: `?page=0&size=20&sort=name,asc`.

## Example walkthrough

```bash
BASE=http://localhost:8080

# 1. Create a manager account (the response contains a token)
curl -s -X POST $BASE/api/auth/register -H 'Content-Type: application/json' -d '{
  "fullName": "Dara Manager",
  "email": "dara@store.test",
  "password": "secret123",
  "role": "MANAGER"
}'

# 2. Log in and keep the token
TOKEN=$(curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"dara@store.test","password":"secret123"}' | jq -r .token)

# 3. Create a category and a product
curl -s -X POST $BASE/api/categories \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Beverages","description":"Soft drinks and water"}'

curl -s -X POST $BASE/api/products \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{
    "categoryId": 1,
    "sku": "COLA-330",
    "barcode": "8850001234567",
    "name": "Cola 330ml",
    "unitPrice": 1.25,
    "costPrice": 0.80,
    "initialStock": 50,
    "lowStockThreshold": 10
  }'

# 4. Restock, then sell
curl -s -X POST $BASE/api/inventory/adjust-stock \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"productId":1,"movementType":"RESTOCK","quantity":24,"reason":"Weekly delivery"}'

curl -s -X POST $BASE/api/orders \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"paymentMethod":"CASH","items":[{"productId":1,"quantity":3}]}'

# 5. Review the stock history
curl -s "$BASE/api/inventory/products/1/movements" -H "Authorization: Bearer $TOKEN"
```

## Business rules

- **Checkout** runs in a single transaction. Any failure (unknown or inactive product, insufficient stock) rolls back the whole order. On success it:
  1. deducts stock for each line,
  2. snapshots the product's current `unitPrice` onto the order line, so later price changes never alter past receipts,
  3. writes a `SALE` entry to the stock ledger,
  4. sums the order total.
- **Order numbers** look like `ORD-<epoch-millis>-<4 hex chars>`.
- **Payment methods:** `CASH`, `CARD`, `KHQR`.
- **Stock adjustments:** `RESTOCK` and `RETURN` add stock, `DAMAGE` removes it. A `SALE` adjustment is rejected, because sales go through `/api/orders`. Stock can never go below zero.
- **Soft delete:** deactivating a product hides it from the catalog and blocks new sales, but keeps it for historical orders and movements.
- **Low stock:** `lowStock` is `true` when `stockQuantity <= lowStockThreshold` (default threshold: 10).

## Error responses

Errors use the `application/problem+json` format and include a `timestamp`. Validation errors also include an `errors` map of field to message.

| Status | When |
|---|---|
| `400` | Request body failed validation |
| `401` | Missing or invalid token, or wrong email or password |
| `403` | Authenticated, but the role isn't allowed |
| `404` | Resource doesn't exist |
| `409` | Duplicate email, SKU or category name, or a concurrent-modification conflict (optimistic lock) |
| `422` | Business rule violation, such as insufficient stock or selling an inactive product |

```json
{
  "title": "Business rule violation",
  "status": 422,
  "detail": "Insufficient stock for 'Cola 330ml'. Available: 2",
  "timestamp": "2026-12-19T09:30:00Z"
}
```

## Data model

```
users ──< orders ──< order_items >── products >── categories
  └──────< stock_movements >───────────┘
```

| Table | Purpose |
|---|---|
| `users` | Staff accounts with a role and an `active` flag |
| `categories` | Product groupings |
| `products` | Catalog, prices, stock count, `version` column for optimistic locking |
| `orders` | One per checkout: cashier, total, payment method, status |
| `order_items` | Order lines with the price snapshot at time of sale |
| `stock_movements` | Append-only ledger of every stock change, with who and why |

## Project structure

```
src/main/java/store_management_system/demo/
├── config/       Security filter chain, JWT filter, user details loading
├── controller/   REST endpoints and @PreAuthorize rules
├── service/      Business logic and transaction boundaries
├── repository/   Spring Data JPA repositories
├── entity/       JPA entities and enums
├── dto/          Request and response records (dto/request, dto/respone)
└── exception/    Custom exceptions and the global handler
src/main/resources/
├── application.yml
└── db/migration/ Flyway SQL migrations
```

## Testing

```bash
./mvnw test
```

The only test today is a Spring context-load check, so it needs the PostgreSQL database from step 1 to be running.

## Known limitations

This is a demo project. Before using it for anything real, be aware of the following:

- **Open registration:** `/api/auth/register` is public and accepts the `role` in the request body, so anyone can create an `ADMIN` account. In a real deployment, restrict registration to admins or force a default role.
- **Product deactivation has no role check:** any authenticated user, including a `CASHIER`, can call `DELETE /api/products/{id}`.
- **Cancelled orders aren't implemented:** the `CANCELLED` status exists, but there is no endpoint to cancel or refund an order.
- **Default JWT secret:** a development key is committed in `application.yml` (see [Configuration](#configuration)).
- **Minimal tests:** there are no unit or integration tests for the business rules yet.
