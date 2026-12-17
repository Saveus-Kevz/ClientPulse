# Spec Delta

## MODIFIED Requirements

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
