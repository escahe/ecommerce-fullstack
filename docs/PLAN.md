# Build plan

Deadline: delivery by **Monday 2026-12-14, 11:00 AM (UTC-5)**. Target: everything merged on `main` by Sunday night, Monday morning only for final review.

Each feature is one branch and one PR into `main`. Mark a feature done (`[x]`) only after it is merged. The workflow (review, suggested commit message, who commits) is in `CLAUDE.md`.

## Requirements checklist (from the brief)

Backend
- [x] Entities User, Product, Order (JPA/Hibernate); User 1→N Order; Order N↔N Product (via OrderItem)
- [x] At least one entity inheritance example
- [x] Product CRUD + search by name, category and price range
- [x] User registration + login with credential validation
- [x] Create an order with one or more products; a user's order history
- [x] JWT authentication and authorization
- [x] Unit + integration tests, MockMvc for endpoints, **≥ 80 % coverage**

Frontend
- [x] Screens: login, registration, product list with filters (name, category, price), product detail, cart (add/remove), order history
- [x] Redux or Context API; fetch/axios; form validation; loading and error states
- [x] Material UI or Tailwind (valued)

Extras (valued)
- [x] Docker packaging
- [x] Swagger/OpenAPI
- [x] Frontend unit tests (React Testing Library)
- [x] Responsive design

Deliverables
- [x] Git repository (backend + frontend)
- [x] README: run locally, endpoint docs, design decisions and challenges
- [x] Automated backend tests (and frontend)
- [x] Demo video or screenshots: register/login, list + search, create order, order history
- [x] Separate document answering the theory questions (`docs/theory.md`)

## Versions

- Spring MVC on virtual threads (not WebFlux): JPA/Hibernate and MockMvc are part of the brief, and virtual threads give non-blocking scalability with imperative code.
- Java **21 LTS** everywhere: compiler release, local JDK, CI and the Docker runtime image (`eclipse-temurin:21`).
- Spring Boot **4.1.x** (4.1.3 at setup) with Spring Security 7, springdoc-openapi 3 and Jackson 3. The 3.5 line no longer receives open-source patches, which conflicts with A03.
- React **19** with TypeScript, Vite, MUI and Redux Toolkit.

## Cross-cutting quality goals

These apply to every branch. Each branch's handover says which items it implemented and which tests cover them.

### Security: OWASP Top 10:2025

Every risk in the OWASP Top 10:2025 is handled in the application. Rules:
- Each branch applies the mitigations of the risks it touches (table below).
- Every mitigation that can be tested has an automated test in the same branch: access control per role and per owner, validation and injection attempts, rate limiting, token tampering and expiry, error bodies without internals, security headers, concurrency on stock and idempotency.
- Mitigations that are configuration or process (Dependabot, pinned images) are verified in CI or documented in the README.

| Risk | Mitigation in this project | Branch |
|---|---|---|
| A01 Broken Access Control | Deny by default (`anyRequest().authenticated()`), role checks on the server (`ADMIN` for product writes, `CUSTOMER` for orders), ownership enforced in the query (`findByIdAndCustomerId` → 404), public random UUIDs for users and orders so responses and tokens never reveal internal sequential keys, strict CORS allow-list, no mass assignment (request DTOs never carry `role`, `id`, `price` of an order line or `customerId`). | 3, 4, 5 |
| A02 Security Misconfiguration | Stack traces and internal messages never returned (`ProblemDetail` only), actuator exposes only `health`, Swagger UI disabled in the `prod` profile, security headers (CSP, `X-Content-Type-Options`, `Referrer-Policy`, `frame-ancestors 'none'`) from Spring Security and nginx, non-root containers. | 1, 3, 9 |
| A03 Software Supply Chain Failures | Pinned versions and lockfiles (`package-lock.json`, Maven Wrapper pinned to one Maven version), Dependabot for Maven, npm, Docker and GitHub Actions (patch and minor updates; a new Spring Boot line or a PostgreSQL major is a planned upgrade, ignored in `dependabot.yml`), `npm audit --audit-level=high` in CI, base images pinned by tag. | 1, 6, 9 |
| A04 Cryptographic Failures | BCrypt for passwords (strength 12), HS512 JWT with a secret ≥ 512 bits from the environment; the app **refuses to start** in `prod` with a missing or short secret. TLS 1.3 only at the edge with hybrid post-quantum key exchange (see Post-quantum cryptography). | 1, 3, 9 |
| A05 Injection | JPA parameters and Criteria/Specifications only (no string-built queries), Bean Validation on every request DTO, sort fields restricted to an allow-list, React escapes output and `dangerouslySetInnerHTML` is not used, CSP blocks inline scripts. | 4, 6 |
| A06 Insecure Design | Prices and totals always computed on the server, atomic stock decrement, `Idempotency-Key` on order creation, limits on quantity, lines per order and page size, threat notes in the README. | 4, 5 |
| A07 Authentication Failures | Rate limit on `/api/auth/login` and `/api/auth/register` per IP (Bucket4j), generic "invalid credentials" message, password policy (8–72 chars: 72 is the BCrypt limit), short-lived tokens (15 min default) with `exp`, `iss` and `aud` validated and the algorithm fixed to HS512. Demo accounts are loaded only in the dev and Docker profiles, never in `prod`. | 2, 3 |
| A08 Software or Data Integrity Failures | Signed JWTs verified on every request, no Java deserialization of client data, Jackson fails on unknown properties for request DTOs, CI builds from lockfiles. | 3, CI |
| A09 Logging & Alerting Failures | Structured JSON logs with a correlation ID (`X-Request-Id`), security events logged (login failure, 401, 403, rate-limit hit), no passwords, tokens or full emails in logs. | 1, 3 |
| A10 Mishandling of Exceptional Conditions | One global exception handler, fail closed (an unknown error is a 500 with a generic body, never a partial success), transactions roll back on any exception, timeouts on DB connections and statements. | 1, 5 |

Token storage: the JWT is kept in `localStorage`, mitigated with a strict CSP and a short expiry. The alternative (refresh token in an `httpOnly`, `SameSite=Strict` cookie plus an in-memory access token) is documented in the README as a next step.

### Validation and exception handling

Validation (Jakarta Bean Validation):
- Every request body is a record DTO validated with `@Valid` (`@NotBlank`, `@Email`, `@Size`, `@Positive`, `@Digits(integer = 10, fraction = 2)` for money, `@Max` on quantities and list sizes).
- Query and path parameters are validated with `@Validated` on the controller (`@Min`, `@Max`, `@Positive`).
- Cross-field rules are custom constraints: `@ValidPriceRange` (`minPrice <= maxPrice`).
- Business rules that need the database (stock, active product, unique email) live in the service layer and throw domain exceptions; they are not Bean Validation constraints.
- Unknown JSON fields are rejected (`FAIL_ON_UNKNOWN_PROPERTIES`), and strings are trimmed and emails lower-cased before validation.
- The frontend uses the same rules in its Zod schemas and maps the backend's field errors onto the form fields.

Exception handling:
- A small domain exception hierarchy: `ResourceNotFoundException` (404), `ConflictException` (409) with subtypes `EmailAlreadyUsedException`, `InsufficientStockException` and `IdempotencyKeyReusedException`, and `BusinessRuleException` (422) for valid requests that break a rule (inactive product).
- One `@RestControllerAdvice` (extends `ResponseEntityExceptionHandler`) turns every exception into an RFC 9457 `ProblemDetail` with `type`, `title`, `status`, `detail`, `instance`, `traceId` and, for validation, `errors: [{ field, message }]`.
- Framework exceptions are mapped explicitly:
  - `MethodArgumentNotValidException` and `ConstraintViolationException` → 400 with field errors.
  - `HttpMessageNotReadableException` and `MethodArgumentTypeMismatchException` → 400 without parser internals.
  - `DataIntegrityViolationException` → 409, translated by constraint name.
  - `ObjectOptimisticLockingFailureException` → 409.
  - `NoResourceFoundException` → 404.
  - Rate limit → 429.
- 401 and 403 come from the security `AuthenticationEntryPoint` and `AccessDeniedHandler`, in the same `ProblemDetail` format.
- Anything unexpected → 500 with a generic message. The full exception is logged once with the `traceId`, which is also returned to the client so a support request can be matched to the log line.
- Tests: one MockMvc test per mapping (status, body shape, no stack trace or SQL in the body).

### Post-quantum cryptography

Every cryptographic use in the application is either quantum-resistant or protected by a hybrid post-quantum scheme, following the NSA CNSA 2.0 algorithm suite (ML-KEM, ML-DSA, AES-256, SHA-384/512).

| Use | Algorithm | Quantum status |
|---|---|---|
| Traffic between browser and server | TLS 1.3 only at nginx, hybrid key exchange `X25519MLKEM768` (supported by current browsers) and `SecP384r1MLKEM1024`, with classical `X25519` only as a fallback for old clients | Protected against "harvest now, decrypt later": recorded traffic cannot be decrypted later with a quantum computer |
| JWT signature | HMAC-SHA-512 (HS512) with a 512-bit secret | Symmetric: a quantum computer (Grover) only halves the security level, so 512 bits stays well above the 256-bit CNSA 2.0 bar |
| Passwords at rest | BCrypt | Hash function: not broken by known quantum algorithms |
| Idempotency request hash | SHA-512 | Hash function, CNSA 2.0 size |
| TLS certificate | ECDSA P-384 | Classical: browsers do not accept ML-DSA certificates yet. Signatures matter only at handshake time, so this does not expose recorded traffic. Documented as the next migration step |

Crypto-agility: algorithms and keys are set in one configuration class per use, and tokens carry a `kid` header, so moving the JWT to an asymmetric post-quantum signature (ML-DSA, once its JOSE registration is final and the libraries support it) or rotating keys changes configuration, not callers.

Tests: the TLS group negotiated by nginx is checked with `openssl s_client -groups X25519MLKEM768` in CI; JWT tests reject tokens signed with any other algorithm or a short key; a test asserts that the app does not start in `prod` with a secret under 512 bits.

### Scalability: high concurrency

The application is built to scale horizontally to high request volumes: the code removes the obstacles to running many instances, the load is measured with k6, and the infrastructure needed for production volumes is documented.

In the code:
- **Stateless backend**: JWT, no HTTP session, no in-memory state that must be shared. Any instance can serve any request, so the app tier scales horizontally behind a load balancer.
- **Short, predictable transactions**: `spring.jpa.open-in-view=false`, no remote calls inside a transaction, HikariCP pool sized explicitly, connection and statement timeouts.
- **Virtual threads** (`spring.threads.virtual.enabled=true`, Java 21) so blocking I/O does not tie up platform threads; the DB pool stays the explicit limit.
- **No N+1 queries**: fetch joins or `@EntityGraph` for order detail, DTO projections for lists, Hibernate statistics checked in tests for the main queries.
- **Bounded reads**: every list is paginated with a maximum page size; indexes on the columns that are filtered and sorted.
- **Stock under contention**: a single conditional statement (`UPDATE products SET stock = stock - :q WHERE id = :id AND stock >= :q`) with lines processed in `productId` order to avoid deadlocks. It holds the row lock for one statement, needs no retries and cannot oversell. `@Version` on Product still protects admin edits from lost updates.
- **Catalog caching**: `Cache-Control` and `ETag` on public `GET /api/products` and `/api/categories`, Caffeine cache for categories.
- **Operability**: graceful shutdown, liveness and readiness probes, response compression.

Measured: a k6 load test (run with Docker) for catalog search and order creation against the compose stack, with the real results and the machine described in the README (branch 9).

Documented, not implemented: PostgreSQL read replicas for the catalog, PgBouncer, Redis for distributed rate limiting and cache (the Bucket4j limit is per instance today), a CDN for the frontend, autoscaling on Kubernetes, an outbox and queue for post-order work.

## Architecture: modular monolith with hexagonal modules

One deployable Spring Boot application split into business modules, one top-level package per module, with the boundaries enforced by ArchUnit tests. Each module is organized as a hexagon (ports and adapters).

```
com.ecommerce
├─ shared/      BaseEntity, ProblemDetail handler, security and web config, request-ID filter (open module)
├─ identity/    users, registration, login, JWT
├─ catalog/     products, categories, search, stock
└─ orders/      orders, order items, idempotency, history
```

Inside each module:

```
<module>/
├─ domain/                      entities, value objects, domain exceptions, domain rules
├─ application/
│  ├─ port/in/                  use-case interfaces (PlaceOrderUseCase, SearchProductsQuery…)
│  ├─ port/out/                 what the module needs from outside (ProductRepository, PasswordHasher, TokenIssuer, Clock)
│  └─ service/                  use-case implementations, transactions
└─ adapter/
   ├─ in/web/                   REST controllers, request/response records, DTO mapping
   └─ out/persistence|security/ Spring Data repositories and other implementations of the out ports
```

Rules (enforced by tests in `feature/backend-setup`, failing the build when broken):
- Module boundaries (ArchUnit): no cycles between modules, and a module only uses another module's in-ports and domain types, never its adapters, services or out-ports. Allowed directions: `orders → catalog`, `orders → identity`, `catalog → shared`, `identity → shared`.
- ArchUnit inside each module: `domain` depends on no other layer and on no Spring web, security or Spring Data type; `application` does not depend on `adapter`; controllers only call `port/in`; only adapters implement `port/out`.
- Modules talk through in-ports, not through each other's repositories. `orders` reserves stock through `catalog`'s `StockReservationPort`, inside the same transaction.

Pragmatic choices, documented in the README:
- **JPA annotations stay on the domain entities.** A separate persistence model would duplicate every entity and add mappers. The modeling with JPA/Hibernate (inheritance, relationships, versioning) is a requirement of the brief, so the domain entities are the JPA entities. The ArchUnit rule still keeps Spring Data, web and security types out of `domain`.
- **Repository pattern as an outbound port.** `ProductRepository` is a plain interface in `application/port/out`; the persistence adapter implements it by delegating to a Spring Data `JpaRepository`. Services never see Spring Data. This is also the answer to the "Repository pattern" theory question.
- **`OrderItem → Product` is the one entity reference that crosses a module boundary.** `catalog` allows other modules to use its domain types (`Product`) so the brief's "an Order contains many Products" stays a real JPA relationship. Extracting `catalog` into its own service would replace it with `productId` plus the name and price snapshot that `OrderItem` already stores.

Path to microservices (documented, not implemented): `catalog` goes first, because it has the most reads and scales differently from orders. It gets its own database; stock reservation becomes a saga with an outbox and a message broker; the gateway (Spring Cloud Gateway, reactive on WebFlux) validates the JWT. A first step inside the monolith would be domain events published through an outbox table.

## Domain model

```
BaseEntity (@MappedSuperclass): id (identity column), createdAt, updatedAt
User (abstract, @Inheritance SINGLE_TABLE, discriminator "role")
 ├─ Customer   (shippingAddress, phone?)       -- places orders
 └─ Admin      (no extra fields needed)        -- manages products
   fields: publicId (random UUID, the only user id outside the server), email (unique, lower-case), passwordHash (BCrypt), fullName
Category: id, name (unique)
Product: name, description, price numeric(12,2), stock, imageUrl, active, category (ManyToOne), @Version
Order ("orders" table): publicId (random UUID used in the API), customer (ManyToOne), status (PLACED, CANCELLED…), total, idempotencyKey (unique per customer, nullable), requestHash, items (OneToMany, cascade, orphanRemoval)
OrderItem: order (ManyToOne), product (ManyToOne), quantity, productName and unitPrice (snapshot at purchase time), subtotal
```

Why: OrderItem turns the N↔N into an entity that keeps quantity and the price at purchase time; SINGLE_TABLE inheritance on User is the inheritance example and also drives authorization (ADMIN vs CUSTOMER); `@Version` on Product protects admin edits from lost updates, while stock uses an atomic conditional update (see Scalability).

## API (target)

| Method | Path | Auth | Notes |
|---|---|---|---|
| POST | `/api/auth/register` | public, rate-limited | creates a Customer and returns the same body as login (201); 409 if email exists |
| POST | `/api/auth/login` | public, rate-limited | returns `{ accessToken, tokenType, expiresIn, user }`; 401 on bad credentials |
| GET | `/api/auth/me` | user | current user |
| GET | `/api/products` | public | `?name=&categoryId=&minPrice=&maxPrice=&page=&size=&sort=` (JPA Specifications, sort allow-list, max size 100) |
| GET | `/api/products/{id}` | public | |
| POST/PUT/DELETE | `/api/products[/{id}]` | ADMIN | DELETE = soft delete (`active=false`) so past orders keep their product |
| GET | `/api/categories` | public | |
| POST | `/api/orders` | CUSTOMER | body `{ items: [{productId, quantity}] }`, optional `Idempotency-Key` header; validates stock, decrements it, computes total in one transaction |
| GET | `/api/orders` | CUSTOMER | current user's history, newest first, paginated |
| GET | `/api/orders/{id}` | CUSTOMER | 404 if it belongs to another user |

Errors: `ProblemDetail` with `errors` per field for validation (400), 401, 403, 404, 409 (conflicts: email taken, insufficient stock, idempotency key reused with a different body), 422 (business rule, e.g. inactive product), 429 (rate limit, with `Retry-After`). See "Validation and exception handling".

## Feature branches

### 1. `feature/backend-setup` — [x]
- Spring Boot 4.1.x project in `backend/` (Maven Wrapper, Java 21 release), dependencies from `CLAUDE.md`.
- `docker-compose.yml` with PostgreSQL only (for local dev); `application.yml` with env-based config, `dev` and `prod` profiles, and `.env.example`.
- Flyway baseline, `ddl-auto=validate`, `open-in-view=false`, virtual threads, HikariCP and timeouts, graceful shutdown, compression.
- Exception handling and validation foundation as described in "Validation and exception handling" (`ProblemDetail`, domain exception hierarchy, framework mappings), springdoc at `/swagger-ui.html` (off in `prod`), actuator with only `health` (liveness/readiness).
- Structured logging with a request-ID filter.
- JaCoCo configured with the 80 % gate (exclude config/DTO/main class only, and document the exclusions).
- Module skeleton (`shared`, `identity`, `catalog`, `orders`) with the hexagonal packages; ArchUnit tests for module boundaries and hexagonal layers.
- Testcontainers base class for integration tests; smoke test (context loads, health is UP) and tests that error bodies never expose stack traces or exception messages, and that actuator exposes only `health`.
- GitHub Actions CI (`./mvnw verify`) and Dependabot config.
- Done when: `./mvnw verify` passes and the app starts against the compose database.

### 2. `feature/data-model` — [x]
- Flyway migration(s) for users, categories, products, orders, order_items (constraints such as `price >= 0` and `stock >= 0`, indexes on product name/category/price, unique email, unique (customer_id, idempotency_key)).
- Entities as in the domain model, repository ports with Spring Data adapters, demo data as repeatable migrations in `db/demo` (categories, ~20 products, one admin and one customer with documented demo passwords), loaded only in the dev and Docker profiles.
- `@DataJpaTest` + Testcontainers tests for mappings, inheritance, database constraints, the main queries (statement counts for N+1), the atomic stock decrement under concurrency, and the demo data.

### 3. `feature/auth-jwt` — [x]
- Register and login, BCrypt, JWT issue (HS512 with a 512-bit secret, `kid` header, algorithm set in one configuration class, configurable expiry, claims: sub=user public UUID, email, role, iss, aud) and validation via resource server; roles mapped to authorities.
- Stateless security config, deny by default, CORS for the frontend origin, security headers, 401/403 as ProblemDetail, `/api/auth/me`.
- Rate limiting on the auth endpoints (429), security event logging, startup check of the secret in `prod`.
- Tests: service unit tests, MockMvc for register/login/me (valid, invalid credentials, duplicate email, validation errors, rate limit), protected endpoint without/with/expired/tampered token or wrong `alg`, security headers present, CORS rejects unknown origins, passwords and tokens absent from logs.

### 4. `feature/products` — [x]
- Product CRUD (ADMIN for writes), categories list, search with Specifications + pagination/sorting (allow-list, max page size), DTO validation.
- HTTP caching headers for the public catalog, Caffeine cache for categories.
- Tests: Specification/search integration tests (each filter and combinations), MockMvc for CRUD with roles (anonymous, customer 403, admin), not-found, validation and invalid-sort cases, injection payloads in filters treated as literals, unknown JSON fields rejected (no mass assignment).

### 5. `feature/orders` — [x]
- Create order (one or more items, merge duplicate product lines, quantity 1–100, at most 50 lines, product active, enough stock), atomic conditional stock decrement in `productId` order, price snapshot, total; all in one transaction.
- `Idempotency-Key`: first request → 201; same key + same body (compared by request hash) → the existing order (200); same key + different body → 409. Two concurrent requests with the same key: the loser hits the unique constraint, its transaction rolls back, and it reads the winner's order in a new transaction and returns it.
- Order history (paginated, newest first) and order detail scoped to the current user, with no N+1. Orders are addressed by their public UUID (migration adding `orders.public_id`); the bigint key stays internal.
- Tests: service unit tests (stock, inactive product, idempotency), MockMvc (customer vs admin vs anonymous, another user's order → 404), integration tests for the full flow, **concurrent orders on the last units of stock (no overselling)** and **concurrent requests with the same idempotency key (one order)**.
- Check coverage ≥ 80 % here; the backend is functionally complete after this branch.

### 6. `feature/frontend-setup` — [x]
- Vite + React 19 + TS in `frontend/`, MUI theme, React Router layout (app bar with cart badge and user menu), Redux store, RTK Query API with an axios `baseQuery` that adds the Bearer token and handles 401 (logout) and 429.
- Auth: login and registration pages with React Hook Form + Zod (same rules as the backend), auth slice persisted in localStorage, protected routes.
- Vitest + RTL setup and tests for the forms (validation messages, submit, server error); frontend lint, test, build and `npm audit` added to CI.

### 7. `feature/frontend-catalog` — [x]
- Product list with filters (name with debounce, category select, min/max price), pagination, loading skeletons, empty and error states; product detail page with add-to-cart and quantity.
- Responsive grid. Tests for the filters and states.

### 8. `feature/frontend-cart-orders` — [x]
- Cart slice (add, remove, change quantity, persisted), cart page with totals and "Place order" (disabled while submitting, one idempotency key per checkout attempt, clear cart on success), order history and order detail pages.
- Tests for the cart reducer and the checkout flow (mocked API).
- Optional if time allows: a minimal admin page for products. Otherwise product CRUD is shown through Swagger and listed in "what would come next".

### 9. `feature/docker` — [x]
- Dockerfiles (backend multi-stage with the wrapper, non-root JRE image; frontend build served by nginx with the `/api` proxy and security headers/CSP), full `docker-compose.yml` (db, backend, frontend) with health checks.
- nginx serves HTTPS with TLS 1.3 only and hybrid post-quantum key exchange (OpenSSL 3.5+ in the image, groups `X25519MLKEM768:SecP384r1MLKEM1024:X25519`), a local self-signed ECDSA P-384 certificate generated at first start, and a CI check of the negotiated group.
- Ports: frontend (nginx) `https://localhost:3443` (`http://localhost:3000` redirects to it), backend `http://localhost:8080` (Swagger at `/swagger-ui.html`), PostgreSQL `5432`. In local dev, Vite runs on `5173` and proxies `/api` to `8080`.
- k6 load test scripts (`load-tests/`) run via Docker; results recorded in `load-tests/README.md` (linked from the README in branch 10).
- Done when `docker compose up --build` starts everything from a clean clone and the whole flow works at `https://localhost:3443`.

### 10. `feature/readme-and-theory` — [x]
- README: overview, stack, architecture diagram (Mermaid), how to run (Docker and local), demo users, endpoint table + link to Swagger, design decisions and trade-offs, OWASP Top 10:2025 mapping, cryptography inventory (post-quantum status of each use), scalability notes and measured load-test results, challenges, real coverage number, AI note (built with the help of Claude Code; every change reviewed and tested by Esteban), what would come next.
- `docs/theory.md`: Repository pattern in this project, JPA vs Hibernate, React advantages, 2-day plan (based on how this plan was actually executed). Esteban reviews the wording.
- Screenshots of the full flow in `docs/screenshots/` (headless Edge), linked from the README. Esteban records the short demo video.
- After merge: tag `v1.0.0`.
