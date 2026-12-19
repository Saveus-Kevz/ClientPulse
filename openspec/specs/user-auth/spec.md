# user-auth Specification

## Purpose

Provides account registration, credential-based login, and JWT authentication so ClientPulse can identify users and protect every non-auth API endpoint.

## Requirements

### Requirement: Account registration

The system SHALL let a visitor create an account with an email address and password. The email MUST be valid, unique (compared case-insensitively), and at most 255 characters. The password MUST be at least 8 characters. On success the system SHALL persist the account with the default `USER` role and return `201 Created` with a JWT and non-sensitive account details.

#### Scenario: Successful registration

- **WHEN** a visitor posts a valid, unused email and a password of at least 8 characters to the registration endpoint
- **THEN** the system creates the account with role `USER` and responds `201 Created` with a JWT and the account's id, email, and role

#### Scenario: Duplicate email rejected

- **WHEN** a visitor registers with an email that already exists, differing only in letter case
- **THEN** the system responds `409 Conflict` with an error message and does not create a second account

#### Scenario: Invalid registration payload rejected

- **WHEN** a visitor submits a malformed email, a password shorter than 8 characters, or a missing required field
- **THEN** the system responds `400 Bad Request` with per-field validation errors and creates no account

#### Scenario: Password never exposed

- **WHEN** any registration response is returned
- **THEN** it contains no password, password hash, or other credential field

### Requirement: Credential login

The system SHALL authenticate registered users by email and password and return a JWT on success. Invalid credentials MUST produce a generic `401 Unauthorized` response that does not reveal whether the email exists.

#### Scenario: Successful login

- **WHEN** a registered user submits the correct email and password
- **THEN** the system responds `200 OK` with a JWT, its type, and its expiry

#### Scenario: Wrong password rejected

- **WHEN** a user submits a registered email with an incorrect password
- **THEN** the system responds `401 Unauthorized` with a generic error and issues no token

#### Scenario: Unknown email rejected

- **WHEN** a user submits an email that is not registered
- **THEN** the system responds `401 Unauthorized` with the same generic error used for a wrong password

### Requirement: Password protection

The system SHALL store passwords only as salted, adaptive hashes and MUST NOT store or return plaintext passwords. Password verification MUST use the same hashing scheme.

#### Scenario: Passwords hashed at rest

- **WHEN** an account is created or its password is checked
- **THEN** the stored value is a BCrypt hash that differs from the submitted password and is unique per account even for identical passwords

### Requirement: JWT issuance

The system SHALL issue JWTs signed with HS256 using `app.jwt.secret` and a configurable expiry. The secret MUST be at least 256 bits (32+ characters), supplied by the `JWT_SECRET` environment variable outside dev with a valid 32+ character local dev fallback, and startup MUST fail fast when it is shorter. Each token MUST identify the user, include the user's role, and carry issued-at and expiry timestamps.

#### Scenario: Token carries identity and expiry

- **WHEN** a token is issued after registration or login
- **THEN** it contains the user's identity and role, is signed with the configured secret, and expires after the configured lifetime

#### Scenario: Weak secret blocks startup

- **WHEN** the configured JWT secret is shorter than 32 characters
- **THEN** the application fails fast at startup with a configuration error identifying the secret length requirement and serves no requests

### Requirement: Bearer token protection

All API endpoints except `POST /api/auth/register`, `POST /api/auth/login`, and the OpenAPI/Swagger UI documentation paths (`/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`) SHALL require a valid `Authorization: Bearer <token>` header. The system MUST be stateless and MUST reject requests with missing, malformed, expired, or tampered tokens with `401 Unauthorized` before any controller runs.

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

#### Scenario: Documentation paths stay public

- **WHEN** a request to `/v3/api-docs` or `/swagger-ui/index.html` is made without a token
- **THEN** the system serves the OpenAPI document or the UI without requiring authentication

#### Scenario: Other auth-prefixed endpoints are protected

- **WHEN** a request to `GET /api/auth/me` is made without a token
- **THEN** the system responds `401 Unauthorized` and does not return an identity

#### Scenario: No server-side session created

- **WHEN** a user authenticates successfully
- **THEN** the system does not create or rely on an HTTP session for subsequent requests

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
