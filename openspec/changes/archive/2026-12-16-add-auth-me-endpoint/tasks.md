# Tasks

## 1. Narrow the public surface

- [x] 1.1 Change `JwtAuthenticationFilter.shouldNotFilter` from the `/api/auth/` prefix to the exact servlet paths `/api/auth/register` and `/api/auth/login`; verify `JwtAuthenticationFilterTest` shows the filter still skips those two and now runs for `/api/auth/me`.
- [x] 1.2 Replace the `"/api/auth/**"` permit-all matcher in `SecurityConfig` with `requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login")`; verify `SecurityConfigTest` shows `GET /api/auth/me` returns `401` without a token while unauthenticated register and login still succeed.

## 2. Current account endpoint

- [x] 2.1 Add `GET /api/auth/me` to `AuthController`, returning `ResponseEntity<UserResponse>` built from the `@AuthenticationPrincipal AuthenticatedUser` with no service call; verify a controller test returns `200` with the token's id, email, and role.
- [x] 2.2 Cover the failure modes; verify `AuthControllerTest` shows `401` with title `Unauthorized` and detail `Authentication required` for a missing token, and `401` for a malformed or tampered token, with no identity in the body.
- [x] 2.3 Verify the token-role rule end to end; confirm in `AuthControllerTest` that a token minted with `Role.USER` reports `USER` and one minted with `Role.ADMIN` reports `ADMIN`, proving the response follows the token rather than stored state.

## 3. Documentation

- [x] 3.1 Add a `GET /api/auth/me` section to `docs/auth-api.md` with a sample request and response, the note that the role comes from the presented token, and the instruction to log in again after a role change; also correct the "public endpoints" wording so it names register and login only. Verify every example matches the controller tests.
- [x] 3.2 Add the endpoint to the README API table and mention the role check in the quick start; verify the table, links, and commands are accurate.

## 4. Integration checks

- [x] 4.1 Run `./mvnw test` and verify the full suite passes with no regressions in auth, security, or customer tests.
- [x] 4.2 Run the app on the dev profile and verify register -> `GET /api/auth/me` reports `USER` -> `DELETE /api/customers/{id}` returns `403` -> promote the user to `ADMIN` in the H2 console -> `/me` still reports `USER` with the old token -> log in again -> `/me` reports `ADMIN` -> delete returns `204`.

## Workflow follow-up

- Archive the change once review requirements are satisfied.
