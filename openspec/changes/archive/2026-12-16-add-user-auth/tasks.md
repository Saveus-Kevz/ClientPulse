# Tasks

## 1. Dependencies and Configuration

- [x] 1.1 Add `jjwt-api` (compile), `jjwt-impl` and `jjwt-jackson` (runtime, version `0.12.6`) to `pom.xml`; verify with `./mvnw -q dependency:resolve`
- [x] 1.2 Set common properties (`spring.profiles.default=dev`, `app.jwt.expiration=PT1H`, production `JWT_SECRET` reference requiring 32+ characters) and create `application-dev.properties` with the H2 in-memory datasource, `create-drop` schema, H2 console, and a valid 32+ character dev-only JWT secret fallback; verify the app starts with `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` and the H2 console loads at `/h2-console`
- [x] 1.3 Add `src/test/resources/application-test.properties` with isolated in-memory H2 and a 32+ character test secret; verify the existing context test still passes with `./mvnw test`

## 2. User Domain

- [x] 2.1 Create the `Role` enum (`USER`, `ADMIN`) and `User` entity mapped to `users` with UUID id, unique lowercase email, `passwordHash`, `role`, and `createdAt`; verify with a `@DataJpaTest` that saves and reloads a user
- [x] 2.2 Add `UserRepository` with `findByEmailIgnoreCase` and `existsByEmailIgnoreCase`; verify repository tests pass, including that a duplicate email violates the unique constraint

## 3. JWT and Security Foundation

- [x] 3.1 Implement `JwtService` to sign HS256 tokens (`sub` = user id, `email` and `role` claims, `iat`/`exp`) and parse/validate them from `app.jwt.secret` and `app.jwt.expiration`; verify unit tests cover round-trip claims, expiry, tampered signature, and a sub-256-bit secret rejected with a clear configuration error (JJWT `WeakKeyException`)
- [x] 3.2 Add an `AuthenticatedUser` principal record and `JwtAuthenticationFilter` that skips public auth paths, extracts the bearer token, populates the `SecurityContext`, and leaves malformed requests unauthenticated; verify unit tests cover valid-token principal/authority population, missing/malformed/expired tokens leaving the request unauthenticated, and auth paths being skipped
- [x] 3.3 Add `SecurityConfig` (stateless, CSRF/form/basic disabled, JWT filter before `UsernamePasswordAuthenticationFilter`, `permitAll` for `/api/auth/**`, `/h2-console/**`, `/error`, everything else authenticated, H2 frames allowed) plus JSON `401`/`403` handlers; verify `GET /api/does-not-exist` returns `401` without a token and passes security (`404`) with a valid token
- [x] 3.4 Add a minimal `CustomerController` exposing `GET /api/customers/ping` with a `ResponseEntity<>` identity payload; verify MockMvc tests assert `401 Unauthorized` without a token and `200 OK` with a valid JWT
- [x] 3.5 Add a `@RestControllerAdvice` returning RFC 9457 `ProblemDetail` for validation (`400` with a field-error map), duplicate email (`409`), bad credentials (`401`), and unexpected errors (`500`); verify handler tests assert each status and the `errors` property

## 4. Auth API and Documentation

- [x] 4.1 Add `RegisterRequest`, `LoginRequest`, `AuthResponse`, and `UserResponse` records with `@Valid` constraints (valid/unique-style email ≤ 255 chars, password 8–72 chars); verify request-validation tests reject malformed email, short password, and missing fields with `400`
- [x] 4.2 Implement `AuthService` with email normalization, BCrypt hashing, duplicate detection (including the unique-constraint race), and a generic invalid-credentials error using a dummy hash; verify service/integration tests cover register success, duplicate email, login success, wrong password, and unknown email
- [x] 4.3 Implement `AuthController` exposing `POST /api/auth/register` (`201`) and `POST /api/auth/login` (`200`) with `AuthResponse` bodies and no credential fields; verify MockMvc tests assert status codes, token fields, and absence of password data
- [x] 4.4 Document the auth API in `docs/auth-api.md` (endpoints, payloads, error shapes, bearer usage, token lifetime, and the protected `GET /api/customers/ping` smoke endpoint) and verify the documented `curl` examples work against a locally running dev instance

## 5. Integration Verification

- [x] 5.1 Run `./mvnw clean package -DskipTests` and `./mvnw test`; verify the build succeeds and all auth, repository, and security tests pass
- [x] 5.2 Smoke-test the running app: register, call `GET /api/customers/ping` with the returned token (expect `200 OK`), and call it again without the token (expect `401 Unauthorized`); verify behavior matches the spec scenarios

## Workflow follow-up

- Archive the change once review and implementation are complete.
- Verify the archived `user-auth` spec appears under `openspec/specs/`.
