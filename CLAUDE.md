# ecommerce-fullstack

Full-stack e-commerce application: products, users and orders. Spring Boot + PostgreSQL backend, React frontend.

The build plan, feature branches and acceptance criteria are in `docs/PLAN.md`. Read it first and continue from the first feature that is not done. The original brief is `docs/assignment.pdf` (gitignored).

## Workflow (team-style, mandatory)

- **Claude never commits, pushes, merges or opens PRs.** Esteban does all git write operations himself after reviewing.
- **One branch per feature**, created from an up-to-date `main` (`feature/<name>` for planned work, `bugfix/<name>` for fixes). The branch names are listed in `docs/PLAN.md`. Creating and switching branches is fine; commits are not.
- Work on one feature at a time. When it is done:
  1. Run the full checks (`./mvnw verify` for the backend; `npm run lint`, `npm test` and `npm run build` for the frontend) and report the real results.
  2. Stop and hand over for review: summary of what changed and why, the files touched, how to try it, and anything left out.
  3. Suggest a **commit message** in Conventional Commits format (`feat(orders): ...`), plus a PR title and a short PR description (What / Why / How to test).
  4. Wait for Esteban to review, commit, push and merge before starting the next feature branch.
- If review comments come back, fix them on the same branch and suggest a follow-up commit message.
- Keep changes scoped to the feature. If something unrelated needs fixing, note it instead of mixing it in.

## Stack

- Backend (`backend/`): Java 21 LTS (`--release 21`; build, test and run on a JDK 21: locally, in CI and in the Docker image), Spring Boot 4.1.x, Maven Wrapper (`./mvnw`; Maven is not installed globally), Spring Data JPA / Hibernate, PostgreSQL 16, Flyway, Spring Security with stateless JWT (`spring-boot-starter-oauth2-resource-server`, HS512 via Nimbus), Jakarta Validation, springdoc-openapi, ArchUnit (module boundaries and hexagonal layer rules), MapStruct (optional), Lombok only if it keeps entities readable.
- Tests: JUnit 5, Mockito, MockMvc (`@WebMvcTest` with security), `@SpringBootTest` + Testcontainers (PostgreSQL), JaCoCo with an **80 % line coverage gate** that fails `./mvnw verify`.
- Frontend (`frontend/`): React 19 + TypeScript + Vite, Redux Toolkit with RTK Query over an **axios** `baseQuery`, Material UI (responsive), React Router, React Hook Form + Zod, Vitest + React Testing Library.
- Infra: Docker Compose (PostgreSQL, backend, frontend served by nginx). `docker compose up --build` must start the whole app.

## Conventions

- English for code, comments, commits, docs and README.
- Database changes only through Flyway migrations; `spring.jpa.hibernate.ddl-auto=validate`.
- Money is `BigDecimal` (`numeric(12,2)`), never `double`.
- Errors: `@RestControllerAdvice` returning `ProblemDetail` (RFC 9457) with field errors for validation.
- Architecture: modular monolith (package-per-module, boundaries enforced with ArchUnit) with hexagonal modules, as described in `docs/PLAN.md`. Controllers call in-ports; services depend on out-ports; adapters implement them. Module and layer rules are enforced by tests.
- DTOs at the API boundary (Java records); entities never leave the application layer.
- Authorization is enforced on the server: customers only see their own orders; only admins manage products.
- No secrets in the repo: the JWT secret and DB credentials come from environment variables, with safe local defaults documented in `.env.example`.
- Security: every change follows the OWASP Top 10:2025 mitigations table in `docs/PLAN.md` (deny by default, validation on every input, no internals in error bodies, no secrets or tokens in logs). Every mitigation that can be tested has a test in the same branch. Each handover says which risks it covered and which tests prove it.
- Scalability: the backend stays stateless; transactions are short; every list is paginated with a maximum size; no N+1 queries; no in-memory state that would break with several instances (or it is documented as per-instance).
- Keep the README honest: it says the project was built with the help of Claude Code and how the output was reviewed and tested. Do not invent features, metrics or results.

## Commands (fill in as they are created)

- Backend: `cd backend && ./mvnw verify` (tests, architecture rules, coverage gate; needs Docker for Testcontainers). Run locally: `docker compose up -d db`, then `cd backend && ./mvnw spring-boot:run` (dev profile, http://localhost:8080, Swagger at /swagger-ui.html).
- Frontend: `cd frontend && npm run dev` (http://localhost:5173, proxies `/api` to `API_URL`, default http://localhost:8080), `npm run lint`, `npm test` (`npm run test:coverage` for the 80 % gate), `npm run build`. Node 24 (`.nvmrc`).
- Full stack: `docker compose up --build` (https://localhost:3443; self-signed certificate). Checks against the running stack: `bash scripts/smoke-test.sh`. Load tests: `docker compose --profile loadtest run --rm k6 run /scripts/catalog.js` (or `orders.js`), see `load-tests/README.md`.
