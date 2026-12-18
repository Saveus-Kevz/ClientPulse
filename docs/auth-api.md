# Auth API

Base URL for a local dev instance: `http://localhost:8080`.

All request and response bodies are JSON (`Content-Type: application/json`).
Errors use [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details
(`application/problem+json`).

## Token

Successful registration and login return an `AuthResponse` containing a signed
HS256 JWT:

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresInSeconds": 3600,
  "user": {
    "id": "4f3c2a7e-0d1b-4a9c-9f6e-2b8d1c5a7e90",
    "email": "jane@example.com",
    "role": "USER"
  }
}
```

- `expiresInSeconds` is `3600` for the default `PT1H` lifetime.
- Send the token on protected endpoints as `Authorization: Bearer <accessToken>`.
- The token subject is the user id; it also carries `email` and `role` claims.
- Configure the signing secret with `JWT_SECRET` (at least 32 characters).
  The dev profile has a development-only fallback; production must set the
  environment variable.

## Register

`POST /api/auth/register` creates a user and returns `201 Created` with an
`AuthResponse`.

Request:

```json
{
  "email": "jane@example.com",
  "password": "password123"
}
```

Rules:

- `email` is required, must be a valid address, at most 255 characters, and is
  stored lowercase. Duplicate emails are rejected case-insensitively.
- `password` is required and must be 8-72 characters. Only a BCrypt hash is
  stored.

```bash
curl -i -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"password123"}'
```

Expected: `201 Created` and an `AuthResponse` body.

## Login

`POST /api/auth/login` verifies credentials and returns `200 OK` with an
`AuthResponse`.

Request:

```json
{
  "email": "jane@example.com",
  "password": "password123"
}
```

```bash
curl -i -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"password123"}'
```

Expected: `200 OK` and an `AuthResponse` body.

## Current account

`GET /api/auth/me` returns the identity and role carried by the token used for
the request.

```bash
curl -i http://localhost:8080/api/auth/me \
  -H "Authorization: Bearer $TOKEN"
```

Expected: `200 OK`:

```json
{
  "id": "4f3c2a7e-0d1b-4a9c-9f6e-2b8d1c5a7e90",
  "email": "jane@example.com",
  "role": "USER"
}
```

- A missing, malformed, expired, or tampered token returns `401 Unauthorized`.
- The role comes from the presented token, not from the database. If an
  account's stored role changes (for example promoted to `ADMIN` in the H2
  console), `/api/auth/me` keeps reporting the old role for the old token until
  the user logs in again. This mirrors what the token is actually allowed to do.

## Using the token

Only `POST /api/auth/register` and `POST /api/auth/login` are public API
endpoints. Every other API endpoint, including `GET /api/auth/me`, requires
`Authorization: Bearer <accessToken>`. The generated documentation paths
(`/v3/api-docs/**`, `/swagger-ui/**`, and `/swagger-ui.html`) are also public:
use [Swagger UI](http://localhost:8080/swagger-ui/index.html) for the
interactive contract or the generated OpenAPI document at
[`/v3/api-docs`](http://localhost:8080/v3/api-docs). The customer API is
documented in [`customer-api.md`](customer-api.md).

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"password123"}' \
  | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')

curl -i http://localhost:8080/api/customers \
  -H "Authorization: Bearer $TOKEN"
```

## Errors

### Validation failure - `400 Bad Request`

Returned when required fields are missing or constraints fail. `errors` maps
each invalid field to a message:

```json
{
  "type": "about:blank",
  "title": "Validation Failed",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/auth/register",
  "errors": {
    "email": "email must be a valid address",
    "password": "password must be between 8 and 72 characters"
  }
}
```

### Malformed JSON - `400 Bad Request`

A body that is not valid JSON returns:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Malformed JSON request",
  "instance": "/api/auth/register"
}
```

### Duplicate email - `409 Conflict`

```json
{
  "type": "about:blank",
  "title": "Email Already Registered",
  "status": 409,
  "detail": "Email already registered",
  "instance": "/api/auth/register"
}
```

### Invalid credentials - `401 Unauthorized`

Both a wrong password and an unknown email return the same generic detail so
account existence is not disclosed:

```json
{
  "type": "about:blank",
  "title": "Unauthorized",
  "status": 401,
  "detail": "Invalid email or password",
  "instance": "/api/auth/login"
}
```

### Missing or invalid token - `401 Unauthorized`

Protected endpoints return:

```json
{
  "type": "about:blank",
  "title": "Unauthorized",
  "status": 401,
  "detail": "Authentication required",
  "instance": "/api/customers"
}
```

## Dev H2 console

With the `dev` profile, the H2 console is available at
`http://localhost:8080/h2-console` using JDBC URL
`jdbc:h2:mem:clientpulse` and user `sa` with a blank password.
