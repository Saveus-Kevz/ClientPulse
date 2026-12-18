# Tasks

## 1. Dependency and OpenAPI configuration

- [x] 1.1 Add `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.0` to `pom.xml` and verify `./mvnw -q -DskipTests compile` succeeds and `./mvnw dependency:tree` resolves the dependency without conflicts.
- [x] 1.2 Add a Java `OpenApiConfig` defining the `OpenAPI` bean with title, version, and description plus a `bearerAuth` HTTP bearer/JWT `SecurityScheme`, with no global security requirement and no property-file changes; verify the application test context loads with the new config.

## 2. Public documentation paths

- [x] 2.1 Permit `/v3/api-docs/**`, `/swagger-ui/**`, and `/swagger-ui.html` in `SecurityConfig` while keeping the `POST` register/login rule first; verify `SecurityConfigTest` shows the documentation paths are reachable without a token while `/api/customers` still returns `401` and `POST /api/auth/login` stays public.

## 3. Annotations and generated contract

- [x] 3.1 Annotate `CustomerController` with a `@Tag`, an `@Operation` summary per endpoint, and class-level `@SecurityRequirement(name = "bearerAuth")`, hide the retired `retiredPing()` mapping with `@Hidden`, and annotate `AuthController` with tags, summaries, and the bearer requirement on `/me` only; verify a new `OpenApiDocumentationTest` sees the bearer requirement on customer operations and `/me`, none on register/login, and no `/api/customers/ping` path.
- [x] 3.2 Complete `OpenApiDocumentationTest` for `GET /v3/api-docs`; verify the response is `200` OpenAPI 3 JSON containing the auth and customer paths (and not the retired ping path), schemas for the request/response records and problem details (registering `ProblemDetail` explicitly in `OpenApiConfig` if springdoc does not include it automatically), `info` title/version/description, and `components.securitySchemes.bearerAuth` as HTTP bearer JWT.
- [x] 3.3 Verify the UI in `OpenApiDocumentationTest` by requesting `/swagger-ui/index.html` directly for `200` and `/swagger-ui.html` asserting a `3xx` whose `Location` contains `/swagger-ui/index.html`.

## 4. Documentation links

- [x] 4.1 Add a short API documentation section to the README and link Swagger UI from `docs/auth-api.md` and `docs/customer-api.md`; update the existing "only register and login are public" statements in the README and `docs/auth-api.md` to include the public documentation paths, and verify the URLs match the paths covered by the tests and that the written examples still agree with the controllers.

## 5. Integration checks

- [x] 5.1 Run `./mvnw test` and verify the full suite passes with no regressions in auth, security, or customer tests.
- [x] 5.2 Run the app on the dev profile and verify `GET /v3/api-docs` returns the document unauthenticated, `/swagger-ui/index.html` loads, `/api/customers` without a token still returns `401`, and the same call with a bearer token succeeds.

## Workflow follow-up

- Archive the change once review requirements are satisfied.
