# Spec Delta

## ADDED Requirements

### Requirement: Current account introspection

The system SHALL expose `GET /api/auth/me` to authenticated callers, returning their id, email, and role as carried by the token used for the request. It MUST NOT include password or other credential fields, and it MUST NOT accept a caller-supplied identity.

#### Scenario: Returns the caller's token identity

- **WHEN** an authenticated caller requests `GET /api/auth/me` with a valid bearer token
- **THEN** the system responds `200 OK` with the caller's id, email, and role matching the token's claims

#### Scenario: Role reflects the presented token

- **WHEN** a caller's stored role has changed since the presented token was issued
- **THEN** the system reports the role in the presented token, not the stored role, until the caller logs in again

#### Scenario: Missing or invalid token rejected

- **WHEN** a request to `GET /api/auth/me` has no bearer token, or one that is malformed, expired, or has an invalid signature
- **THEN** the system responds `401 Unauthorized` with the standard problem body and returns no identity

#### Scenario: No credentials exposed

- **WHEN** any `GET /api/auth/me` response is returned
- **THEN** it contains no password, password hash, or other credential field

## MODIFIED Requirements

### Requirement: Bearer token protection

All API endpoints except `POST /api/auth/register` and `POST /api/auth/login` SHALL require a valid `Authorization: Bearer <token>` header. The system MUST be stateless and MUST reject requests with missing, malformed, expired, or tampered tokens with `401 Unauthorized` before any controller runs.

#### Scenario: Protected endpoint without token

- **WHEN** a request without an `Authorization` header targets a non-auth API endpoint
- **THEN** the system responds `401 Unauthorized` and does not execute the endpoint

#### Scenario: Protected endpoint with valid token

- **WHEN** a request with a valid, unexpired bearer token targets a non-auth API endpoint
- **THEN** the system authenticates the user from the token and allows the endpoint to execute

#### Scenario: Expired or tampered token rejected

- **WHEN** a request presents an expired token or one whose signature does not verify
- **THEN** the system responds `401 Unauthorized` and treats the request as unauthenticated

#### Scenario: Auth endpoints stay public

- **WHEN** a request to `POST /api/auth/register` or `POST /api/auth/login` is made without a token
- **THEN** the system processes it without requiring authentication

#### Scenario: Other auth-prefixed endpoints are protected

- **WHEN** a request to `GET /api/auth/me` is made without a token
- **THEN** the system responds `401 Unauthorized` and does not return an identity

#### Scenario: No server-side session created

- **WHEN** a user authenticates successfully
- **THEN** the system does not create or rely on an HTTP session for subsequent requests
