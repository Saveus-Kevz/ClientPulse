# ClientPulse

A small CRM backend built with Spring Boot — JWT authentication, BCrypt password hashing,
paginated customer management, an in-memory H2 database for development and a PostgreSQL
runtime profile with Flyway migrations.

## How this is built

This project is my hands-on study of **spec-driven development**: features are planned as written
specifications *before* any code exists.

Each feature lives under `openspec/changes/` as a proposal, a design document, and a task list, with
its requirements written as testable `SHALL`/`MUST` statements. Code is then written to those specs.
The `openspec/` directory is committed intentionally — it is the record of how each feature was
reasoned about, not scaffolding.

`openspec/changes/archive/2026-12-16-add-user-auth/` is a completed example. The workflow is driven through
[OpenCode](https://opencode.ai) as a terminal coding agent.

## Features

- **Stateless JWT authentication** — signed HS256 tokens issued on register/login, validated per request
- **BCrypt password hashing** — only hashes are persisted, never plaintext
- **Bean Validation** on all request DTOs with field-level error messages
- **RFC 9457 problem details** for every error response (`application/problem+json`)
- **Role model** (`USER`, `ADMIN`) carried as a token claim, inspectable with `GET /api/auth/me`
- **Shared customer book** — company records with optional email, phone, status, and notes
- **Search and pagination** — one term over name, email, or phone, plus a status filter, 15 per page (max 100)
- **Role-gated deletion** — `ADMIN` only; `USER` receives `403`
- **Zero-setup H2 for dev and test** — in-memory database with the H2 console enabled
- **PostgreSQL runtime profile** — Flyway-managed schema migrations with Hibernate schema validation
- **Docker Compose stack** — one command starts the API and PostgreSQL with a persistent named volume
- **JUnit test suite** covering auth, JWT handling, security config, customer CRUD and persistence

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 4.2.0 (Web MVC, Security, Data JPA, Validation) |
| Auth | JJWT 0.12.6 |
| Database | H2 (in-memory) for dev/test; PostgreSQL with Flyway for the `postgres` profile |
| Boilerplate | Lombok |
| Build | Maven (wrapper included); Docker Compose for containers |

## Requirements

- JDK 17 or newer
- No Maven installation required — use the included wrapper (`mvnw` / `mvnw.cmd`)
- Optional for containers: Docker Desktop with Compose v2 — see [Docker](#docker)

## Quick start

```bash
# Windows
mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

The app starts on `http://localhost:8080` with the `dev` profile active by default (in-memory H2,
data resets on restart). To run against PostgreSQL instead, use the `postgres` profile — see
[PostgreSQL](#postgresql).

Register a user, check the role your token carries, then create and list customers:

```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"password123"}'

curl -s http://localhost:8080/api/auth/me \
  -H "Authorization: Bearer <accessToken>"

curl -s -X POST http://localhost:8080/api/customers \
  -H "Authorization: Bearer <accessToken>" \
  -H "Content-Type: application/json" \
  -d '{"name":"Acme Corp","email":"INFO@ACME.COM","status":"ACTIVE"}'

curl -s "http://localhost:8080/api/customers?q=acme&page=0&size=15" \
  -H "Authorization: Bearer <accessToken>"
```

## API

Only `POST /api/auth/register` and `POST /api/auth/login` are public API endpoints. Every other
API endpoint requires an `Authorization: Bearer <token>` header. The generated documentation
paths (`/v3/api-docs/**`, `/swagger-ui/**`, and the `/swagger-ui.html` redirect) are also public.

| Method | Path | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Create an account, returns a token |
| `POST` | `/api/auth/login` | Public | Exchange credentials for a token |
| `GET` | `/api/auth/me` | Authenticated | Show the caller's id, email, and role from the token |
| `POST` | `/api/customers` | Authenticated | Create a customer |
| `GET` | `/api/customers` | Authenticated | List and search customers (paged) |
| `GET` | `/api/customers/{id}` | Authenticated | Read a customer |
| `PUT` | `/api/customers/{id}` | Authenticated | Replace a customer |
| `DELETE` | `/api/customers/{id}` | `ADMIN` | Delete a customer |

Full request/response contracts and error examples: [`docs/auth-api.md`](docs/auth-api.md) and
[`docs/customer-api.md`](docs/customer-api.md).

### API documentation

The generated OpenAPI 3 document is served at
[`http://localhost:8080/v3/api-docs`](http://localhost:8080/v3/api-docs), and interactive
[Swagger UI](http://localhost:8080/swagger-ui/index.html) is at
`/swagger-ui/index.html` (`/swagger-ui.html` redirects there). Both are reachable without a token.
Register or log in, copy the `accessToken`, then use Swagger UI's **Authorize** button to try
protected customer and `/api/auth/me` operations.

### Roles

| Role | Capabilities |
| --- | --- |
| `USER` | Read and create/update customers; cannot delete |
| `ADMIN` | Full access, including delete |

New accounts are created with the `USER` role. The role is issued into the JWT and mapped to a
`ROLE_<role>` authority on every authenticated request. `GET /api/auth/me` reports the role carried
by the presented token, so after changing a user's stored role, log in again to get a token with the
new role.

Customer deletion is enforced with `@PreAuthorize("hasRole('ADMIN')")` on the service layer:
`USER` receives `403 Forbidden` on `DELETE /api/customers/{id}`; `ADMIN` can delete.

## Configuration

Configuration lives in `src/main/resources`. The `dev` profile is the default.

| Property | Default | Notes |
| --- | --- | --- |
| `server.port` | `8080` | |
| `app.jwt.secret` | `${JWT_SECRET:}` | Must be at least 32 characters for HS256. Dev profile falls back to a development-only key; **production and the `postgres` profile must set `JWT_SECRET`**. |
| `app.jwt.expiration` | `PT1H` | ISO-8601 duration |
| `DB_URL` | `jdbc:postgresql://localhost:5432/clientpulse` | `postgres` profile only |
| `DB_USERNAME` | `postgres` | `postgres` profile only |
| `DB_PASSWORD` | *(required, no default)* | `postgres` profile only; supply via the environment |

Override the signing key without touching any files:

```bash
# Windows (PowerShell)
$env:JWT_SECRET="your-32-character-or-longer-secret"; mvnw.cmd spring-boot:run

# macOS / Linux
JWT_SECRET="your-32-character-or-longer-secret" ./mvnw spring-boot:run
```

### H2 console (dev only)

Available at `http://localhost:8080/h2-console`:

- JDBC URL: `jdbc:h2:mem:clientpulse`
- User: `sa`
- Password: *(blank)*

## PostgreSQL

The `postgres` profile stores data in PostgreSQL and manages the schema with Flyway
(`src/main/resources/db/postgres/V1__init.sql`), with Hibernate set to validate rather than alter
the schema. The `dev` and `test` profiles are unchanged and keep using H2.

```powershell
$env:DB_PASSWORD="your-postgres-password"
$env:JWT_SECRET="your-32-character-or-longer-secret"
mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=postgres"
```

```bash
# macOS / Linux
DB_PASSWORD="your-postgres-password" JWT_SECRET="your-32-character-or-longer-secret" \
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Setup, environment variable defaults, verifying `flyway_schema_history`, troubleshooting and
schema-change notes are in [`docs/postgres.md`](docs/postgres.md).

## Docker

The API and PostgreSQL can run together with Docker Compose. Copy `.env.example` to `.env`, set
`DB_PASSWORD` and `JWT_SECRET`, then:

```bash
docker compose up --build -d
```

The API is served on `http://localhost:8080` and PostgreSQL is exposed on `localhost:5433`. Data is
kept in a named volume; `docker compose down -v` resets it. See [`docs/docker.md`](docs/docker.md)
for prerequisites, the environment variable table, persistence checks, and troubleshooting.

## Testing

```bash
# Windows
mvnw.cmd test

# macOS / Linux
./mvnw test
```

Tests run against an isolated in-memory database (`src/test/resources/application-test.properties`)
and use their own signing key, so they never touch dev data or configuration. The suite does not
require PostgreSQL, and Flyway migrations do not run under the `test` profile.

Build a runnable jar:

```bash
mvnw.cmd clean package
```

## Project structure

```
src/main/java/com/example/ClientPulse/
├── auth/       # Registration, login, current-account endpoint, response DTOs
├── config/     # Flyway profile wiring (migrations only under postgres)
├── customer/   # Customer entity, repository, service, CRUD endpoints
├── security/   # JWT filter, token service, security config, JSON 401/403 handlers
├── user/       # User entity, Role enum, repository
└── common/     # Global exception handler and domain exceptions
src/main/resources/
├── application.properties
├── application-dev.properties
├── application-postgres.properties   # postgres profile
└── db/postgres/V1__init.sql          # Flyway baseline schema
```

Conventions: constructor injection, records for all DTOs, Lombok on entities, DTOs at every API
boundary (entities are never exposed).

## License

Not yet specified.
