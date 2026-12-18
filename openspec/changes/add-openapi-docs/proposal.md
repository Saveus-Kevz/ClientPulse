# Proposal

## Why

ClientPulse now exposes eight endpoints with real semantics - pagination, a combined search term, a status filter, role-gated deletion, and RFC 9457 errors - but the only contract is prose in `docs/auth-api.md` and `docs/customer-api.md`. Those files drift the moment a field or status code changes, and there is no machine-readable description a client or tool can consume. A generated OpenAPI document plus Swagger UI makes the contract executable: it is derived from the running code, and it can be exercised with a real bearer token without rebuilding a Postman collection.

## What Changes

- Add the `springdoc-openapi-starter-webmvc-ui` dependency (3.x line, which targets Spring Boot 4) to publish an OpenAPI 3 document.
- Serve the document at `/v3/api-docs` and the interactive UI at `/swagger-ui/index.html`, with `/swagger-ui.html` redirecting there.
- Make those documentation paths reachable without a bearer token while every API endpoint keeps its current protection; this is the only change to the authentication boundary.
- Declare a `bearer` JWT security scheme so Swagger UI's **Authorize** button sends `Authorization: Bearer <token>`, and mark the customer operations and `GET /api/auth/me` as requiring it; register and login remain unsecured.
- Add API metadata (title, version, description) and light per-operation summaries for the auth and customer controllers; rely on the existing records for schemas rather than annotating every field, and explicitly include the problem-detail schema if springdoc does not pick it up from the exception handlers.
- Hide the retired `GET /api/customers/ping` mapping so the generated document only describes live operations.
- Cover the contract with tests: the document is reachable unauthenticated and describes the customer and auth paths (without the retired ping path), the bearer scheme is present, and protected endpoints still return `401` without a token.
- Link Swagger UI from the README and from both API docs as the interactive companion to the written contracts, and update the existing "only register and login are public" statements in those docs to account for the public documentation paths.

## Capabilities

### New Capabilities

- `api-documentation`: the generated OpenAPI document, the interactive Swagger UI, its public reachability, and the bearer scheme that makes authenticated operations testable from the browser.

### Modified Capabilities

- `user-auth`: bearer-token protection currently exempts only `POST /api/auth/register` and `POST /api/auth/login`; the documentation endpoints become additional public paths, so that requirement must state the full exempt set.

## Impact

- **Code**: `pom.xml` gains one dependency; a small OpenAPI configuration bean; `SecurityConfig` gains public matchers for the documentation paths; `AuthController` and `CustomerController` gain summaries and security declarations; the retired `/api/customers/ping` mapping gains `@Hidden`.
- **API**: new public read-only documentation paths (`/v3/api-docs/**`, `/swagger-ui/**`, and the `/swagger-ui.html` redirect). No existing endpoint changes behavior or payload.
- **Security**: the schema becomes publicly readable, and Swagger UI can call protected endpoints with a token supplied by the user. No credentials are exposed, and authorization rules are unchanged.
- **Database**: none.
- **Dependencies**: `org.springdoc:springdoc-openapi-starter-webmvc-ui` 3.3.0 plus its transitive Swagger UI webjar.
- **Tests**: a new documentation test class; `SecurityConfigTest` gains coverage that documentation paths are public and API paths are not.
- **Docs**: README and `docs/auth-api.md` / `docs/customer-api.md` link the UI and correct their public-path wording; the written contracts remain the narrative reference.
