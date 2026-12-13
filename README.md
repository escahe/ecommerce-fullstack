# E-commerce full stack

[![Backend](https://github.com/escahe/ecommerce-fullstack/actions/workflows/backend.yml/badge.svg)](https://github.com/escahe/ecommerce-fullstack/actions/workflows/backend.yml)
[![Frontend](https://github.com/escahe/ecommerce-fullstack/actions/workflows/frontend.yml/badge.svg)](https://github.com/escahe/ecommerce-fullstack/actions/workflows/frontend.yml)
[![Docker](https://github.com/escahe/ecommerce-fullstack/actions/workflows/docker.yml/badge.svg)](https://github.com/escahe/ecommerce-fullstack/actions/workflows/docker.yml)

A full-stack e-commerce application: customers register, browse and search the catalog, fill a cart and place orders; admins manage products. Spring Boot and PostgreSQL on the backend, React on the frontend, packaged with Docker Compose.

- [Features](#features)
- [Stack](#stack)
- [Quick start with Docker](#quick-start-with-docker)
- [Run locally](#run-locally)
- [Tests and checks](#tests-and-checks)
- [API](#api)
- [Architecture](#architecture)
- [Domain model](#domain-model)
- [Design decisions and trade-offs](#design-decisions-and-trade-offs)
- [Security (OWASP Top 10:2025)](#security-owasp-top-102025)
- [Cryptography inventory](#cryptography-inventory)
- [Scalability and load tests](#scalability-and-load-tests)
- [Challenges](#challenges)
- [Screenshots](#screenshots)
- [How this project was built](#how-this-project-was-built)
- [What would come next](#what-would-come-next)

## Features

Backend
- Registration and login with JWT (HS512), roles `CUSTOMER` and `ADMIN`, rate limit on the auth endpoints.
- Product CRUD (admin only; delete is a soft delete so past orders keep their product) and a public catalog with search by name, category and price range, sorting and pagination.
- Orders with one or more products: prices and totals computed on the server, stock decremented atomically (no overselling under concurrency), and an `Idempotency-Key` header so a retried or double-clicked checkout never creates two orders.
- Order history and order detail, each customer sees only their own orders.
- Errors as RFC 9457 `ProblemDetail` with field errors for validation; OpenAPI documentation with Swagger UI.

Frontend
- Login and registration with client-side validation (same rules as the backend).
- Catalog with filters (name with debounce, category, price range), sorting and pagination; the filters live in the URL, so a search can be shared and the back button works.
- Product detail, cart (add, remove, change quantity, persisted in the browser) and checkout protected against double clicks and retries.
- Order history and order detail. Loading, empty and error states on every screen; responsive layout from 320 px.

## Stack

| Area | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4.1 (Spring MVC on virtual threads), Spring Data JPA / Hibernate, Spring Security (OAuth2 resource server, JWT), Flyway, Jakarta Validation, springdoc-openapi, Bucket4j + Caffeine |
| Database | PostgreSQL 16 |
| Backend tests | JUnit 5, Mockito, MockMvc, Testcontainers (real PostgreSQL), ArchUnit, JaCoCo (80 % line coverage gate) |
| Frontend | React 19, TypeScript, Vite, Redux Toolkit + RTK Query over axios, Material UI, React Router, React Hook Form + Zod |
| Frontend tests | Vitest, React Testing Library, MSW (80 % line coverage gate) |
| Infrastructure | Docker Compose (PostgreSQL, backend, nginx serving the frontend over HTTPS), GitHub Actions, Dependabot, k6 for load tests |

## Quick start with Docker

Requirements: Docker with Compose.

```bash
cp .env.example .env          # optional: every value has a local default
docker compose up --build
```

| What | URL |
|---|---|
| Application | https://localhost:3443 (http://localhost:3000 redirects to it) |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI document | http://localhost:8080/v3/api-docs |

The certificate is self-signed and generated on the first start, so the browser shows a warning once; accept it to continue. It is kept in a volume, so the exception survives restarts. Every port is bound to `localhost` only.

The Compose stack runs the backend with production settings (`prod` profile) plus the demo catalog, the demo users and Swagger UI (`docker` profile).

### Demo users

Loaded only by the `dev` and `docker` profiles, never in `prod`.

| Role | Email | Password |
|---|---|---|
| Customer | `customer@ecommerce.local` | `Customer123!demo` |
| Admin | `admin@ecommerce.local` | `Admin123!demo` |

You can also register a new customer from the app. Admins manage products through the API (Swagger UI: log in with `POST /api/auth/login`, then use **Authorize** with the access token).

## Run locally

Requirements: JDK 21, Node 24 (`.nvmrc`), Docker (for PostgreSQL and the backend tests). Maven is not needed: the project uses the Maven Wrapper.

```bash
# 1. Database
docker compose up -d db

# 2. Backend (dev profile: local defaults, demo data, Swagger UI) on http://localhost:8080
cd backend
./mvnw spring-boot:run

# 3. Frontend on http://localhost:5173 (proxies /api to http://localhost:8080)
cd frontend
npm ci
npm run dev
```

Set `API_URL` to point the Vite proxy at another backend (`API_URL=http://localhost:8081 npm run dev`).

Configuration comes from environment variables; `.env.example` lists them with safe local defaults. In the `prod` profile there are no defaults for credentials, and the backend refuses to start without a JWT secret of at least 512 bits.

## Tests and checks

```bash
cd backend && ./mvnw verify          # unit, MockMvc and Testcontainers tests, ArchUnit rules, JaCoCo gate
cd frontend && npm run lint && npm run test:coverage && npm run build
bash scripts/smoke-test.sh           # against the running Compose stack
```

`./mvnw verify` needs Docker, because the integration tests run against a real PostgreSQL in Testcontainers.

### Test coverage

| Part | Tests | Line coverage | Gate |
|---|---|---|---|
| Backend (JaCoCo) | 320 | 98.87 % | 80 %, fails `./mvnw verify` |
| Frontend (Vitest, V8) | 162 | 98.57 % | 80 %, fails `npm run test:coverage` |

The only class excluded from the backend coverage is the Spring Boot bootstrap class (`EcommerceBackendApplication`), which holds no logic. Configuration classes and DTOs are covered by the tests that use them. The frontend excludes only its entry point (`main.tsx`) and the test helpers.

What the tests cover, besides the happy paths:
- Access control per role and per owner (anonymous, customer, admin; another customer's order is a 404).
- Validation and injection attempts in filters (treated as literals), unknown JSON fields rejected, invalid sort fields rejected.
- JWT: missing, expired, tampered, signed with another algorithm or a short key; the app does not start in `prod` with a weak secret.
- Rate limiting (429 with `Retry-After`), security headers, CORS allow-list, error bodies without stack traces or SQL, no passwords or tokens in the logs.
- Concurrency: concurrent orders on the last units of stock (no overselling) and 16 concurrent requests with the same idempotency key (one order).
- No N+1: the main queries are checked by counting SQL statements.
- Architecture: module boundaries and hexagonal layer rules (ArchUnit).
- Frontend: forms, filters, cart reducer, checkout with retries and errors, route guards; tests render the real routes against MSW handlers, and any request without a handler fails the test.

CI (GitHub Actions) runs three workflows on every pull request: backend (`./mvnw verify`), frontend (`npm audit`, lint, tests with the coverage gate, build) and Docker (builds the Compose stack, checks the post-quantum TLS handshake, runs the smoke tests and a short order load test).

## API

Interactive documentation: Swagger UI at http://localhost:8080/swagger-ui.html (dev and Docker profiles; disabled in `prod`).

| Method | Path | Access | Description |
|---|---|---|---|
| POST | `/api/auth/register` | public, rate-limited | Create a customer account; returns a token (201). 409 if the email is taken |
| POST | `/api/auth/login` | public, rate-limited | Returns `{ accessToken, tokenType, expiresIn, user }`. 401 with one generic message for any bad credential |
| GET | `/api/auth/me` | signed in | Current user |
| GET | `/api/products` | public | Search: `name`, `categoryId`, `minPrice`, `maxPrice`, `page`, `size` (max 100), `sort` (allow-list). `ETag` and `Cache-Control` |
| GET | `/api/products/{id}` | public | Product detail |
| POST | `/api/products` | ADMIN | Create a product |
| PUT | `/api/products/{id}` | ADMIN | Update a product; carries `version`, a stale edit is a 409 |
| DELETE | `/api/products/{id}` | ADMIN | Soft delete (`active = false`) |
| GET | `/api/categories` | public | Categories (cached) |
| POST | `/api/orders` | CUSTOMER | Place an order: `{ "items": [{ "productId": 1, "quantity": 2 }] }`, optional `Idempotency-Key` header |
| GET | `/api/orders` | CUSTOMER | The customer's orders, newest first, paginated |
| GET | `/api/orders/{id}` | CUSTOMER | One of the customer's orders (404 for anyone else's) |

Orders and users are addressed by random UUIDs; products keep numeric ids because the catalog is public.

`POST /api/orders` with an `Idempotency-Key` (1 to 64 letters, digits, `-` or `_`):
- first request: 201 with the order;
- same key and same items again: 200 with the same order and `Idempotent-Replayed: true`;
- same key with other items: 409.

Errors use `ProblemDetail` (RFC 9457) with a `traceId` that matches the server log line:

| Status | When |
|---|---|
| 400 | Validation, with `errors: [{ field, message }]`; malformed JSON or parameters |
| 401 / 403 | Missing or invalid token / wrong role |
| 404 | Unknown resource, or an order that belongs to another customer |
| 409 | Email taken, not enough stock, idempotency key reused with another body, stale product edit |
| 422 | Valid request that breaks a business rule (inactive or unknown product) |
| 429 | Rate limit, with `Retry-After` |
| 503 | Database lock or statement timeout, with `Retry-After` |

## Architecture

A modular monolith: one Spring Boot application split into business modules, one package per module. Each module is a hexagon (ports and adapters). ArchUnit tests fail the build when a module reaches into another module's internals or a layer depends on the wrong one.

```mermaid
flowchart LR
  browser[Browser<br/>React SPA] -->|HTTPS, TLS 1.3<br/>X25519MLKEM768| nginx[nginx<br/>static files + /api proxy]
  nginx -->|HTTP| backend
  subgraph backend[Spring Boot backend]
    identity[identity<br/>users, login, JWT]
    catalog[catalog<br/>products, categories, stock]
    orders[orders<br/>orders, idempotency, history]
    shared[shared<br/>errors, security, web config]
    orders -->|in-port: reserve stock| catalog
    orders -->|in-port: find customer| identity
  end
  backend -->|JPA / JDBC| db[(PostgreSQL)]
```

Inside each module:

```
<module>/
├─ domain/                      entities and domain rules (no Spring web, security or Spring Data types)
├─ application/
│  ├─ port/in/                  use cases (PlaceOrderUseCase, SearchProductsQuery, ...)
│  ├─ port/out/                 what the module needs (ProductRepository, PasswordHasher, TokenIssuer, ...)
│  └─ service/                  use-case implementations, transactions
└─ adapter/
   ├─ in/web/                   REST controllers, request and response records
   └─ out/persistence|security/ Spring Data repositories and other out-port implementations
```

Rules enforced by ArchUnit: no cycles between modules; a module uses only another module's in-ports and domain types; controllers call only in-ports; `application` does not depend on `adapter`; Spring Data repositories live only in persistence adapters; the domain has no Spring web, security or Spring Data types.

The frontend is organized by feature (`src/features/auth|catalog|cart|orders`), with one RTK Query API (`src/api`) whose axios `baseQuery` adds the bearer token and turns every error into the backend's `ProblemDetail` shape.

## Domain model

```mermaid
classDiagram
  class User {
    <<abstract>>
    publicId: UUID
    email
    passwordHash
    fullName
  }
  class Customer {
    shippingAddress
    phone
  }
  class Admin
  class Category {
    name
  }
  class Product {
    name
    description
    price: decimal
    stock
    imageUrl
    active
    version
  }
  class Order {
    publicId: UUID
    status
    total: decimal
    idempotencyKey
    requestHash
  }
  class OrderItem {
    quantity
    productName
    unitPrice
    subtotal
  }
  User <|-- Customer
  User <|-- Admin
  Customer "1" --> "*" Order : places
  Order "1" *-- "1..*" OrderItem : items
  OrderItem "*" --> "1" Product
  Product "*" --> "1" Category
```

- **Inheritance**: `User` is abstract with `SINGLE_TABLE` inheritance (`Customer`, `Admin`, discriminator column `role`). The subclasses differ by two nullable columns, so one table avoids joins on every login, and the role used for authorization is the discriminator itself. `JOINED` would add a join for one or two fields. All entities also share a `@MappedSuperclass` (`BaseEntity`: id, `createdAt`, `updatedAt`).
- **Order ↔ Product** is many-to-many through `OrderItem`, an entity rather than a join table, because each line has its own data: quantity, and the product name and unit price at purchase time. A later price change does not rewrite past orders.
- **Money** is `BigDecimal` / `numeric(12,2)`, never floating point.
- Schema changes go only through Flyway migrations (`ddl-auto=validate`). Constraints live in the database too: `price >= 0`, `stock >= 0`, unique email, unique `(customer_id, idempotency_key)`.

## Design decisions and trade-offs

**Modular monolith with hexagonal modules, not microservices.** One deployable is enough for this scope and keeps transactions local (placing an order and reserving stock commit together). The module boundaries are enforced, so `catalog` could later become its own service: stock reservation would turn into a saga with an outbox and a message broker. The one pragmatic shortcut: JPA annotations stay on the domain entities, because a separate persistence model would duplicate every entity and the JPA modeling (inheritance, relationships, versioning) is part of the requirements.

**Repository pattern as an out-port.** `ProductRepository` is a plain interface in `catalog/application/port/out`; the persistence adapter implements it by delegating to a Spring Data `JpaRepository`. Services never see Spring Data, and unit tests mock the port. More in [docs/theory.md](docs/theory.md).

**Stock: one atomic conditional update.** `UPDATE products SET stock = stock - :q, version = version + 1 WHERE id = :id AND stock >= :q`. If it updates no row, there was not enough stock (409). It holds the row lock for a single statement, needs no retries and cannot oversell. Lines are processed in ascending product id order, so two orders with the same products cannot deadlock. Optimistic locking (`@Version`) would make concurrent buyers of a popular product fail and retry; a pessimistic `SELECT ... FOR UPDATE` holds the lock for the whole transaction. The update also increments `version`, so an admin edit based on a stale read fails with 409 instead of overwriting units already sold.

**Idempotent checkout.** The `Idempotency-Key` is stored on the order with a unique constraint per customer, together with a SHA-512 hash of the request body. A retry with the same key and body returns the first order; the same key with another body is a 409. When two requests with the same key arrive at the same time, the loser hits the unique constraint, its transaction rolls back, and it reads the winner's order in a new transaction. That is why the service uses `TransactionTemplate` instead of `@Transactional`: the second read needs a fresh transaction. A test fires 16 concurrent requests with one key and asserts a single order. On the frontend, the key is generated per checkout attempt and stored with the cart: a retry after a timeout or a page reload sends the same key, and any change to the cart drops it. The "Place order" button is disabled while the request runs, but the server-side constraint is what guarantees one order.

**Public UUIDs for users and orders.** Sequential ids in URLs and tokens reveal volume and invite enumeration. The bigint primary key stays internal; users and orders get a random UUID for the API. Products keep their numeric id: the catalog is public anyway.

**Ownership in the query.** An order is read with `customer public id + order id`, so another customer's order is simply not found (404, not 403, which would confirm it exists).

**Stateless JWT, short-lived, no refresh token.** Tokens last 15 minutes and are validated by Spring Security's resource server (signature, `exp`, `iss`, `aud`, algorithm fixed to HS512). Refresh tokens were left out to keep the scope honest: done right they need rotation, reuse detection and server-side storage. After expiry the user signs in again; the cart is kept.

**Token in `localStorage`.** Simple and works with a stateless API, but readable by any script on the page. Mitigations: React escapes output, an ESLint rule forbids `dangerouslySetInnerHTML`, a strict CSP blocks inline and third-party scripts, and the token is short-lived. The stronger option, a refresh token in an `httpOnly`, `SameSite=Strict` cookie with the access token only in memory, is listed under what would come next.

**Spring MVC on virtual threads, not WebFlux.** JPA/Hibernate and JDBC are blocking, and the tests use MockMvc. Virtual threads give the same scalability with imperative code; the real limit is the database connection pool, which is sized explicitly. WebFlux would make sense in a gateway or for streaming.

**Catalog search with JPA Specifications.** Each filter is a `Specification` combined only when present; parameters are always bound, so there is no string-built SQL. Sort fields come from an allow-list, the page size has a maximum, and the filtered and sorted columns are indexed.

**Frontend state.** Server data lives in RTK Query (caching, loading and error states, invalidation by tags); only the session and the cart are Redux slices. The catalog filters live in the URL, not in Redux, so the URL is the single source of truth. The cart stores only product id and quantity; prices and stock are re-read from the server and validated again when the order is placed. Route guards are user experience only: authorization is always enforced by the server.

**Demo data as repeatable migrations.** The demo catalog and users are Flyway repeatable migrations in `db/demo`, added to the migration path only by the `dev` and `docker` profiles. Production never loads them.

## Security (OWASP Top 10:2025)

| Risk | What the application does |
|---|---|
| A01 Broken Access Control | Deny by default; role checks on the server (`ADMIN` for product writes, `CUSTOMER` for orders); ownership enforced in the query; random UUIDs instead of sequential ids; CORS allow-list; request DTOs never carry `role`, `id`, prices or `customerId` |
| A02 Security Misconfiguration | `ProblemDetail` without stack traces or internal messages; actuator exposes only `health`; Swagger UI off in `prod`; security headers (CSP, `X-Content-Type-Options`, `Referrer-Policy`, `frame-ancestors 'none'`) from Spring Security and nginx; non-root containers |
| A03 Software Supply Chain Failures | Lockfiles, pinned Maven Wrapper and base images, Dependabot for Maven, npm, Docker and GitHub Actions, `npm audit` in CI |
| A04 Cryptographic Failures | BCrypt (strength 12); HS512 with a ≥ 512-bit secret from the environment, checked at startup in `prod`; TLS 1.3 only with hybrid post-quantum key exchange |
| A05 Injection | JPA parameters and Specifications only; Bean Validation on every input; sort allow-list; React escaping and no `dangerouslySetInnerHTML`; CSP without inline scripts |
| A06 Insecure Design | Prices and totals computed on the server; atomic stock decrement; idempotent checkout; limits on quantity (1–100), lines per order (50) and page size (100) |
| A07 Authentication Failures | Rate limit per IP on login and registration; one generic message for bad credentials and a decoy BCrypt check for unknown emails (same response time, no account enumeration); password length 8–72 (the BCrypt limit); short-lived tokens |
| A08 Software or Data Integrity Failures | Signed JWTs verified on every request; no Java deserialization of client data; unknown JSON properties rejected; CI builds from lockfiles |
| A09 Logging and Alerting Failures | Request ID (`X-Request-Id`) on every log line, JSON logs in `prod`; security events logged (failed login, 401, 403, rate limit); no passwords, tokens or full emails in logs |
| A10 Mishandling of Exceptional Conditions | One global exception handler; unknown errors are a generic 500 with a `traceId`; transactions roll back on any exception; connection, lock and statement timeouts (503 with `Retry-After` instead of hanging threads) |

The rate limit is per instance (Bucket4j with a bounded Caffeine cache). Behind nginx, the backend sees the real client IP: nginx replaces `X-Forwarded-For` with the connecting address, so a forged header cannot bypass the limit, and Tomcat trusts the header only from internal addresses.

## Cryptography inventory

| Use | Algorithm | Quantum status |
|---|---|---|
| Browser ↔ server | TLS 1.3 only at nginx (OpenSSL 3.5), key exchange `X25519MLKEM768`, `SecP384r1MLKEM1024`, classical `X25519` as fallback | Hybrid post-quantum: recorded traffic cannot be decrypted later by a quantum computer ("harvest now, decrypt later"), and X25519 still protects it if ML-KEM were broken |
| JWT signature | HMAC-SHA-512 (HS512), 512-bit secret, `kid` header | Symmetric: Grover's algorithm only halves the security level, so 512 bits stays well above the 256-bit bar |
| Passwords at rest | BCrypt, strength 12 | Hash-based, not broken by known quantum algorithms |
| Idempotency request hash | SHA-512 | Hash function |
| TLS certificate | ECDSA P-384 (self-signed for local use) | Classical: browsers do not accept ML-DSA certificates yet. Signatures matter only during the handshake, so recorded traffic is not exposed. The next migration step |

The CI checks the negotiated group with `openssl s_client -groups X25519MLKEM768` against the running stack. Algorithms and keys are set in one configuration class per use and tokens carry a `kid`, so rotating keys or moving the JWT to a post-quantum signature changes configuration, not callers.

## Scalability and load tests

In the code:
- Stateless backend (JWT, no HTTP session): any instance can serve any request.
- Short transactions: `open-in-view` off, no remote calls inside a transaction, explicit pool size, connection, lock and statement timeouts.
- Virtual threads for request handling; the database pool is the explicit limit.
- No N+1 queries: entity graphs and batch fetching, checked by tests that count SQL statements.
- Every list is paginated with a maximum page size; filtered and sorted columns are indexed.
- `ETag` and `Cache-Control` on the public catalog, Caffeine cache for categories.
- Graceful shutdown, liveness and readiness probes, response compression.

Per-instance state, documented: the auth rate limit and the categories cache live in each instance's memory. With several instances, the limit becomes "N per instance"; Redis would make it global.

Load tests with k6 against the Compose stack, through nginx over HTTPS. Details and how to run them: [load-tests/README.md](load-tests/README.md). Measured on 2026-12-13 on a laptop (Intel Core Ultra 5 125H, 32 GB RAM, Docker Desktop), with k6, nginx, the backend and PostgreSQL on the same machine, so these numbers show the behaviour, not a production capacity:

| Test | Result |
|---|---|
| Catalog browsing, 50 virtual users | 2 038 req/s, p95 40 ms, 0 % errors |
| 1 500 checkouts of one product with stock 1 000, 50 virtual users | exactly 1 000 orders and 500 "sold out" (409), stock ends at 0, p95 418 ms |

The order test is the worst case on purpose: every request updates the same row. CI runs a shorter version of it as a correctness check.

Documented, not implemented: read replicas for the catalog, PgBouncer, Redis for the rate limit and caches, a CDN for the frontend, autoscaling, an outbox and a queue for work after an order is placed.

## Challenges

- **Concurrent requests with the same idempotency key.** Checking "does this key exist?" before inserting is not enough: two requests can both see no order and both insert. The unique constraint decides, but after the violation the losing transaction is marked for rollback and cannot read anything. So the service runs the attempt with `TransactionTemplate` and, on the violation, reads the winner's order in a new transaction. A 16-thread test proves a single order.
- **CORS 403 behind nginx.** Login from the browser failed with "Invalid CORS request" in the Docker stack, while the curl-based checks passed. nginx forwarded `Host` without the port and `X-Forwarded-Proto: https`, so Spring computed its own origin as `https://localhost` and treated the browser's `Origin: https://localhost:3443` as cross-origin. Fixed by forwarding `X-Forwarded-Port`. The smoke test now sends an `Origin` header and also checks that another origin is still rejected. Lesson: the tests did not send the header a browser sends.
- **Spring Boot 4 configuration changes.** `server.error.*` is deprecated at error level in Boot 4 and no longer bound, so the settings that keep internals out of `/error` responses were silently ignored. They moved to `spring.web.error.*`, and `ConfigurationFilesTest` fails the build if any configuration file uses a deprecated property.
- **Post-quantum TLS in CI.** The CI runner's OpenSSL 3.0 does not implement ML-KEM, so the handshake check runs the `openssl s_client` that ships in the nginx image (OpenSSL 3.5).
- **Content Security Policy and demo images.** The demo catalog uses photos from Unsplash, but production should not allow third-party images. The nginx CSP takes an extra `img-src` from an environment variable: empty in the image, set only by Docker Compose, which loads the demo data.
- **Updating data that already exists.** The first demo catalog used random placeholder photos. Replacing them in a repeatable migration needed an `UPDATE`, because the inserts skip existing rows; it changes only the placeholder URLs (an admin's own image is kept) and increments `version`, so a stale admin edit cannot bring the old image back.

## Screenshots

The complete flow, from the Docker Compose stack:

| | |
|---|---|
| ![Registration](docs/screenshots/01-register.png) Registration | ![Login](docs/screenshots/02-login.png) Login |
| ![Catalog](docs/screenshots/03-catalog.png) Catalog | ![Search and filters](docs/screenshots/04-search.png) Search and filters |
| ![Product detail](docs/screenshots/05-product.png) Product detail | ![Cart](docs/screenshots/06-cart.png) Cart |
| ![Order placed](docs/screenshots/07-order-placed.png) Order placed | ![Order history](docs/screenshots/08-order-history.png) Order history |
| ![Mobile catalog](docs/screenshots/09-mobile-catalog.png) Catalog at 375 px | ![Swagger UI](docs/screenshots/10-swagger.png) Swagger UI |

## How this project was built

The project was built with the help of Claude Code, an AI coding assistant. I planned the work in [docs/PLAN.md](docs/PLAN.md) (one branch and one pull request per feature, with acceptance criteria) and reviewed every diff before committing it. Each feature was checked with the full test suite, the coverage gates and the CI workflows, and tried by hand in the browser, including the responsive layout. That manual check is how the CORS problem described in "Challenges" was found.

## What would come next

- Refresh tokens in an `httpOnly`, `SameSite=Strict` cookie with the access token only in memory; token revocation; key rotation with several keys selected by `kid`.
- An admin page for products in the frontend (today product management is done through the API and Swagger UI), reactivating products and listing inactive ones.
- Order cancellation (the `CANCELLED` status exists, there is no endpoint yet) and expiry of old idempotency keys (they are kept forever today).
- A batch endpoint for the products in the cart (the cart page makes one cached request per line) and cart synchronization between browser tabs.
- Redis for a global rate limit and shared caches; read replicas and PgBouncer for the database.
- Rejecting the development JWT secret explicitly in `prod` (today only its length is checked).
- An ML-DSA certificate and post-quantum JWT signatures once browsers and the JOSE libraries support them.
