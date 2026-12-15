# Proposal

## Why

ClientPulse currently has no user accounts or authentication, so any CRM data would be shared and unprotected. Every non-auth API endpoint must be secured behind a JWT before domain features are built, and the existing Spring Security starter currently blocks all requests by default with no usable login flow.

## What Changes

- Add a persistent `User` model (unique email, BCrypt password hash, role, created timestamp) with a Spring Data repository.
- Add public auth endpoints:
  - `POST /api/auth/register` - create an account and return a JWT.
  - `POST /api/auth/login` - exchange email/password for a JWT.
- Add JWT issuance and verification (HS256, configurable secret and expiry) and a stateless Spring Security filter chain.
- Protect every API endpoint except `/api/auth/**` with a valid `Authorization: Bearer <token>` header; respond `401` for missing/invalid/expired tokens.
- Add request/response DTO records with Jakarta Bean Validation (`@Valid`), so entities are never exposed or accepted directly.
- Configure a `dev` profile using the H2 in-memory database and H2 console.
- Add integration tests for registration, login, and protected-route access.

**Out of scope (assumptions):** refresh tokens, token revocation/logout, email verification, password reset, OAuth/social login, and role-based authorization beyond a single default `USER` role. These can be added as follow-up capabilities.

## Capabilities

### New Capabilities

- `user-auth`: account registration, credential login, password hashing, JWT issuance, and JWT-based authentication of protected API requests.

### Modified Capabilities

<!-- None: no existing specs. -->

## Impact

- **Dependencies:** add JJWT (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`); existing `spring-boot-starter-security`, `data-jpa`, and `validation` are reused.
- **New code:** `user` (entity, repository), `auth` (controller, service, DTOs), `security` (JWT service, auth filter, security configuration), and API exception handling.
- **Configuration:** `application.properties` plus a new `application-dev.properties` with H2 and dev JWT settings; production secret supplied via environment variable.
- **API surface:** two new public endpoints under `/api/auth`; all other endpoints (including future CRM endpoints) require a bearer token. A minimal protected `GET /api/customers/ping` endpoint is added as an end-to-end verification probe.
- **Testing:** new Spring Boot/MockMvc tests; existing context-load test must keep passing without requiring real credentials.
