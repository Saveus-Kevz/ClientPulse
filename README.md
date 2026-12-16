# ClientPulse

A small CRM backend built with Spring Boot — JWT authentication, BCrypt password hashing and an
in-memory H2 database for development. Customer management endpoints are next on the roadmap.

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
- **Role model** (`USER`, `ADMIN`) carried as a token claim
- **H2 in-memory database** for dev, with the H2 console enabled
- **JUnit test suite** covering auth, JWT handling, security config and persistence

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 4.2.0 (Web MVC, Security, Data JPA, Validation) |
| Auth | JJWT 0.12.6 |
| Database | H2 (in-memory) |
| Boilerplate | Lombok |
| Build | Maven (wrapper included) |

## Requirements

- JDK 17 or newer
- No Maven installation required — use the included wrapper (`mvnw` / `mvnw.cmd`)

## Quick start

```bash
# Windows
mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

The app starts on `http://localhost:8080` with the `dev` profile active by default.

Register a user, then use the returned token on a protected endpoint:

```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"password123"}'

curl -s http://localhost:8080/api/customers/ping \
  -H "Authorization: Bearer <accessToken>"
```

## API

All endpoints except `/api/auth/**` require an `Authorization: Bearer <token>` header.

| Method | Path | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Create an account, returns a token |
| `POST` | `/api/auth/login` | Public | Exchange credentials for a token |
| `GET` | `/api/customers/ping` | Authenticated | Echoes the authenticated identity |

Full request/response contracts and error examples: [`docs/auth-api.md`](docs/auth-api.md).

### Roles

| Role | Capabilities |
| --- | --- |
| `USER` | Read and create/update customers; cannot delete |
| `ADMIN` | Full access, including delete |

New accounts are created with the `USER` role. The role is issued into the JWT and mapped to a
`ROLE_<role>` authority on every authenticated request.

> **Not yet enforced.** No endpoint currently requires a specific role, so `USER` and `ADMIN` have
> identical access today. The delete restriction lands together with the customer CRUD endpoints.

## Configuration

Configuration lives in `src/main/resources`. The `dev` profile is the default.

| Property | Default | Notes |
| --- | --- | --- |
| `server.port` | `8080` | |
| `app.jwt.secret` | `${JWT_SECRET:}` | Must be at least 32 characters for HS256. Dev profile falls back to a development-only key; **production must set `JWT_SECRET`**. |
| `app.jwt.expiration` | `PT1H` | ISO-8601 duration |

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

## Testing

```bash
# Windows
mvnw.cmd test

# macOS / Linux
./mvnw test
```

Tests run against an isolated in-memory database (`src/test/resources/application-test.properties`)
and use their own signing key, so they never touch dev data or configuration.

Build a runnable jar:

```bash
mvnw.cmd clean package
```

## Project structure

```
src/main/java/com/example/ClientPulse/
├── auth/       # Registration, login, token response DTOs
├── customer/   # Customer endpoints
├── security/   # JWT filter, token service, security config, JSON 401/403 handlers
├── user/       # User entity, Role enum, repository
└── common/     # Global exception handler and domain exceptions
```

Conventions: constructor injection, records for all DTOs, Lombok on entities, DTOs at every API
boundary (entities are never exposed).

## License

Not yet specified.
