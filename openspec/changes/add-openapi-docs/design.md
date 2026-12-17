# Design

See `proposal.md` - Why and the delta specs for the required behavior.

## Context

- The app is Spring Boot 4.2.0 on Java 17 with `spring-boot-starter-webmvc`, Spring Security, Validation, and Spring Data JPA (`pom.xml`). No OpenAPI library is present today.
- `SecurityConfig` currently permits only `POST /api/auth/register` and `POST /api/auth/login`, plus `/h2-console/**` and `/error`; everything else requires authentication.
- `JwtAuthenticationFilter` skips the filter only for `POST` on the two public auth paths.
- `AuthController` holds register, login, and the current-account endpoint. `CustomerController` holds the five CRUD operations plus a retired `GET /api/customers/ping` mapping that always throws a 404; the retired mapping must be hidden so it does not appear as a live operation in the generated document. Request and response bodies are Java records, so their schemas can be derived without annotations.
- `AGENTS.md` forbids editing `application.properties`, `application-dev.properties`, or `application-test.properties`, so all documentation configuration must live in Java configuration classes.
- Latest springdoc artifact at time of writing is `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.0` from the 3.x line, which targets Spring Boot 4.

## Goals / Non-Goals

**Goals:**

- Publish a generated OpenAPI 3 document at the default `/v3/api-docs` path and Swagger UI at `/swagger-ui/index.html`.
- Make documentation paths public while leaving every existing API endpoint's authentication and authorization untouched.
- Let the UI's Authorize button attach `Authorization: Bearer <token>` to authenticated operations.

**Non-Goals:**

- Rewriting or replacing the narrative docs in `docs/*.md`.
- Exhaustive `@ApiResponse` documentation for every status code; summaries plus schemas are enough for a first pass.
- Gating the docs to a profile, versioned API paths, or use of the `grouped` (grouped OpenAPI) features.

## Decisions

**1. Add `springdoc-openapi-starter-webmvc-ui:3.3.0`.**

Springdoc derives the schema from the existing controllers and records. 3.x is required for Boot 4; an explicit version is used because the Boot parent does not manage springdoc. Alternative considered: springdoc 2.10.x (Boot 3 line - would bring an incompatible Spring Framework). Rejected.

**2. Permit documentation paths in `SecurityConfig` only.**

Add a `requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")` permit-all rule alongside the existing public matchers, keeping the `POST` register/login matcher first. Leave `JwtAuthenticationFilter` alone: it simply sees no token on these paths and leaves the request unauthenticated, which is now permitted. Alternative: teach the filter to skip docs paths too - unnecessary, since the filter already tolerates absent tokens, and keeping that list to public auth endpoints avoids a second place to maintain.

The pattern set is deliberate: `/swagger-ui/**` covers the page and its JS assets, `/v3/api-docs/**` covers the document and `/v3/api-docs/swagger-config`, and `/swagger-ui.html` covers the convenience redirect.

**3. Configure the scheme and metadata in a Java `OpenApiConfig`.**

One `@Bean OpenAPI` sets `info` (title `ClientPulse API`, a version, a short description) and registers a `SecurityScheme` named `bearerAuth` of type `HTTP`, scheme `bearer`, bearer format `JWT`, via `Components`. No global security requirement is added; requiring auth globally would mark register and login as protected and the UI would try to attach a token to them.

**4. Declare security requirements on the secured operations, not in configuration.**

- `CustomerController` gets a class-level `@SecurityRequirement(name = "bearerAuth")`.
- `AuthController.me` gets the same annotation on the method.
- Register and login get none.

This keeps the public operations clean in the generated document without a global security item plus per-method clearing. Each controller also gets a `@Tag` and each operation an `@Operation` summary/description. Records need no annotations. The retired `CustomerController.retiredPing()` mapping is annotated with `@Hidden` so class-level `@Tag` / `@SecurityRequirement` do not publish a 404-only endpoint.

**5. Verify the generated contract over HTTP in a new test class.**

`OpenApiDocumentationTest` uses `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` and asserts on the JSON body: OpenAPI version prefix, the expected paths (and that the retired `/api/customers/ping` path is absent), schemas (`CustomerRequest`, `CustomerResponse`, page response, problem detail), the `bearerAuth` scheme shape, presence of the security requirement on protected operations, and absence on register/login. If springdoc does not automatically include a `ProblemDetail` component (nothing in a controller signature references it directly), `OpenApiConfig` registers it explicitly in `Components`. It also requests `/swagger-ui/index.html` directly and follows the `/swagger-ui.html` redirect, asserting a `3xx` status and a `Location` containing `/swagger-ui/index.html` rather than an exact redirect code. `SecurityConfigTest` gains checks that docs paths are public and a protected customer operation still returns `401` without a token.

## Risks / Trade-offs

- **springdoc 3.3.0 may lag Boot 4.2.0.** → Verify by compiling, starting the test context, and fetching `/v3/api-docs` in the new test. If context startup fails, step the patch version down/up within 3.x and record the working version; the config and specs do not depend on the exact patch.
- **The API schema becomes public.** → It describes endpoints and types only, includes no user data, and every operation still enforces its own auth. Accepted for a portfolio/dev app; profile-gating remains a simple follow-up if this were ever exposed for production.
- **Swagger UI's redirect is a `302` and may vary.** → The test asserts the 3xx family plus the `Location` content, so a change between 302 and 307 does not break it.
- **Adding permit-all matchers can accidentally over-match.** → Matchers are exact path patterns, placed before `anyRequest().authenticated()`, and a test re-checks that `/api/customers` without a token is still `401`.
- **`/swagger-ui.html` may map differently in springdoc 3.x.** → If the redirect is missing in practice, the fallback is to drop that matcher and document `/swagger-ui/index.html` as the only URL; the mandatory `/swagger-ui/index.html` behavior is unaffected.
- **`ProblemDetail` may not be emitted automatically.** → It is only returned by `@RestControllerAdvice` handlers, not declared in controller signatures. If springdoc's generated components omit it, register the schema explicitly in `OpenApiConfig` rather than adding exhaustive `@ApiResponse` annotations.
- **The retired ping mapping could leak into the schema.** → Annotate `CustomerController.retiredPing()` with `@Hidden` and assert its path is absent in `OpenApiDocumentationTest`.
- **Stale public-path wording in docs.** → Update the "only register and login are public" statements in `README.md` and `docs/auth-api.md` when adding the UI links, since the documentation paths also become public.

## Migration Plan

No data or schema migration. Rollback removes the dependency, `OpenApiConfig`, the annotations (including `@Hidden` on the retired ping mapping), the three security matchers, the new test, and the doc links and wording updates. Existing endpoints are unchanged.
