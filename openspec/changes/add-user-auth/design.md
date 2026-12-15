# Design

## Context

See `proposal.md` for motivation and `specs/user-auth/spec.md` for behavior. The codebase is a fresh Spring Boot 4.2 / Java 17 application (`com.example.ClientPulse`) with JPA, Security, Validation, H2, and Lombok on the classpath, but no domain code beyond the main class. `AGENTS.md` requires constructor injection, `ResponseEntity<>` controllers, record DTOs with `@Valid`, H2 under a `dev` profile, and JWT on every non-auth endpoint.

## Goals / Non-Goals

**Goals:**

- Self-contained account, login, and bearer-token authentication usable by all future CRM endpoints.
- Explicit separation between JPA entities and API records.
- Testable HTTP contract (status codes and problem bodies) without external infrastructure.

**Non-Goals:**

- Refresh tokens, logout/revocation, password reset, email verification, OAuth, and role-based endpoint rules.
- Database migrations for production; schema is created by Hibernate in the dev/test profiles only.
- A user-profile or admin-management API.

## Decisions

### JWT library: JJWT 0.12.x with a custom filter

Use `io.jsonwebtoken:jjwt-api` (compile), `jjwt-impl` (runtime), and `jjwt-jackson` (runtime), pinned to `0.12.6`. A custom `OncePerRequestFilter` parses the bearer token and populates the `SecurityContext`; the filter chain stays stateless.

Alternatives: Spring Security's OAuth2 Resource Server (Nimbus) is idiomatic but pulls in the full resource-server starter, whose Boot 4 artifact name and configuration surface add more moving parts than this change needs. A self-rolled HMAC/JWT implementation was rejected because signing and parsing crypto should not be hand-written.

### Entity: single `users` table with UUID id and lowercase email

`User` maps to `users` (`user` is reserved in H2). Fields: `id` (UUID, generated), `email` (unique, not null), `passwordHash`, `role` (`Role` enum stored as `STRING`, default `USER`), `createdAt`. Email is trimmed and lowercased before every read/write, and a database unique constraint backs the service-level duplicate check.

Alternatives: `Long` identity is simpler but enumerable; keeping role as a String avoids enum coupling in the DB but weakens type safety. A separate `roles` table is unnecessary for a single default role.

### Password hashing: BCrypt via `PasswordEncoder`

Define a `BCryptPasswordEncoder` bean. Registration enforces 8–72 characters because BCrypt only uses the first 72 bytes. Login verifies with `matches`, and performs a dummy hash check when the email is unknown so response timing does not reveal account existence.

Alternatives: Argon2id is stronger but requires the BouncyCastle provider; PBKDF2 is available in the JDK but less standard for Spring defaults.

### Authentication flow

`AuthService` handles register/login and returns an `AuthResponse` record: `accessToken`, `tokenType` (`Bearer`), `expiresInSeconds`, and a nested `UserResponse` (`id`, `email`, `role`). Registration responds `201`, login `200`. Tokens carry `sub` = user id, plus `email` and `role` claims, `iat`, and `exp`.

`JwtService` builds and parses tokens with `Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))`, using `app.jwt.secret` and `app.jwt.expiration` (`Duration`, default `PT1H`). The secret MUST be at least 256 bits (32+ characters) so JJWT 0.12.x does not throw `WeakKeyException`. It is supplied by the `JWT_SECRET` environment variable outside dev, while `application-dev.properties` provides a valid 32+ character local fallback. `JwtService` validates the length during construction and fails fast at startup with a clear configuration error rather than failing on the first token operation. The filter maps claims to an `AuthenticatedUser` principal record and a `ROLE_<role>` authority, so future controllers can read the principal without a database lookup.

Alternatives: putting email in `sub` is simpler but couples identity to a mutable field; a custom principal record keeps id/email/role together. Storing the token in an HttpOnly cookie was rejected because the spec and client contract use a bearer header.

### Security configuration

One `SecurityFilterChain`:

- `csrf` disabled (stateless API), `formLogin`/`httpBasic` disabled, `sessionManagement` = `STATELESS`.
- `permitAll` for `POST /api/auth/register`, `POST /api/auth/login`, `/h2-console/**`, and `/error`; `anyRequest().authenticated()`.
- JWT filter before `UsernamePasswordAuthenticationFilter`.
- Custom `AuthenticationEntryPoint` and `AccessDeniedHandler` return a JSON problem body with `401`/`403` instead of an empty response.
- `frameOptions().sameOrigin()` so the dev H2 console renders.

Alternatives: method-level security (`@PreAuthorize`) is unnecessary until role rules exist; permit-listing every future route is avoided by the single `anyRequest()` rule.

### Error contract: RFC 9457 `ProblemDetail`

Global `@RestControllerAdvice` returns `ProblemDetail` for validation (`400`, with an `errors` map of field → message), duplicate email (`409`), bad credentials (`401`), and unexpected errors (`500`). This keeps errors machine-readable and consistent with Spring's native support.

### Configuration split

- `application.properties`: app name, `spring.profiles.default=dev`, `app.jwt.expiration=PT1H`.
- `application-dev.properties`: H2 in-memory datasource (`jdbc:h2:mem:clientpulse;DB_CLOSE_DELAY=-1`), `ddl-auto=create-drop`, H2 console enabled, and a valid 32+ character dev-only JWT secret as the local fallback.
- Production: the `JWT_SECRET` environment variable supplies `app.jwt.secret` and MUST be at least 32 characters; no secret default exists outside dev, and startup fails with a clear error if it is missing or too short.
- `src/test/resources/application-test.properties`: isolated in-memory H2 plus a 32+ character test-only secret; auth tests run with `@ActiveProfiles("test")`.

### Package layout

`user` (entity, repository), `auth` (controller, service, DTO records), `security` (config, filter, JWT service, principal), and `common` (problem-detail advice). All collaborators are constructor-injected; controllers return `ResponseEntity<>`.

## Risks / Trade-offs

- **Weak/leaked JWT secret** → the dev fallback is clearly non-production; production requires `JWT_SECRET`, and startup fails fast with an explicit length error (JJWT `WeakKeyException`) when the signing key is under 256 bits / 32 characters.
- **No revocation** → stolen tokens remain valid until expiry; mitigated by a short default lifetime (1 hour) and documented as a follow-up capability.
- **BCrypt 72-byte truncation** → validation caps password length at 72 characters; a multi-byte edge case still truncates, which is acceptable for this scope.
- **Duplicate-email race** → unique constraint on the lowercased email converts a concurrent insert into a `DataIntegrityViolationException`, mapped to `409`.
- **H2 console exposure** → console is enabled and permitted only in the dev profile; production config does not enable it.
- **JJWT version drift with Boot 4** → pin `0.12.6`; the build compiles against the Java 17 target, catching API mismatches immediately.
- **Permitting `/error`** → needed so handled errors are not masked by security; it exposes no data beyond the error response.

## Migration Plan

1. Add the JJWT dependency and configuration properties.
2. Add the user/auth/security code; nothing existing is removed, so the app remains buildable at each step.
3. Create tables via Hibernate `ddl-auto` in dev/test; production schema management is deferred until a migration tool is introduced.
4. Rollback: delete the new packages and properties, revert the dependency, and drop the `users` table. No existing data or endpoints are affected.
