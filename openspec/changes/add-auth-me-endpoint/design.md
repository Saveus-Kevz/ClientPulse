# Design

## Context

See `proposal.md` - Why.

Relevant current state:

- `JwtAuthenticationFilter.shouldNotFilter` skips every path starting with `/api/auth/`, so no security context is ever populated for an auth-prefixed route.
- `SecurityConfig` permits `/api/auth/**`, `/h2-console/**`, and `/error`, and requires authentication for everything else.
- A valid token produces an `AuthenticatedUser(id, email, role)` principal with a `ROLE_<role>` authority built purely from token claims; the filter never reads the `users` table.
- `UserResponse(id, email, role)` already exists and is what `AuthResponse.user` returns.
- `JsonAuthenticationEntryPoint` already renders `401 Unauthorized` with title `Unauthorized` and detail `Authentication required`.

## Goals / Non-Goals

**Goals:**

- Let any authenticated caller read the identity and role their current token carries.
- Keep the endpoint free of database work so it stays cheap and cannot disagree with authorization.
- Keep exactly two public endpoints: register and login.

**Non-Goals:**

- Role administration, admin bootstrap, or any way for a request body to influence a role.
- Reporting the stored role, or adding a "token is stale" flag.
- Token refresh, revocation, or logout.
- A `/api/users` resource namespace.

## Decisions

**1. Route `GET /api/auth/me`, and narrow the public surface to two exact endpoints.**

The path is where clients look for "who am I", and it groups with the auth docs. The cost is that the prefix-based skip in `JwtAuthenticationFilter` and the `permitAll` rule in `SecurityConfig` must both become explicit:

- both the filter and the filter chain treat only `POST` requests to `/api/auth/register` and `/api/auth/login` as public; other methods on those paths fall through to normal authentication.

Alternative considered: `GET /api/users/me`, which would leave the auth prefix untouched but introduces a resource namespace for a single endpoint and splits the documentation. Rejected.

**2. Report the token's claims, not the stored user row.**

`/me` answers "what can this token do", and authorization is derived only from claims. A database lookup would report `ADMIN` immediately after a console promotion while `DELETE /api/customers/{id}` still returned `403` - the exact confusion this change exists to remove. Reporting the token keeps `/me` and the `403` consistent, at the cost of requiring a re-login after a role change, which the docs state explicitly.

Alternatives considered: reading `UserRepository` (misleading, adds a query, disagrees with enforcement); returning both token and stored roles (two similar fields invite the same confusion, and the spec does not need it). Rejected.

**3. Reuse `UserResponse` as the response body.**

`GET /api/auth/me` returns `200 OK` with `{"id": ..., "email": ..., "role": ...}` - the same shape as `AuthResponse.user`. No new record, no duplicated mapping. A dedicated `MeResponse` was considered and rejected as an identical type with a different name.

**4. Read the principal with `@AuthenticationPrincipal`, no service call.**

The handler maps the injected `AuthenticatedUser` directly to `UserResponse`. `AuthService` is untouched, so registration, login, and their tests keep working unchanged. The handler returns `ResponseEntity<UserResponse>` per project convention.

**5. Reuse the existing 401 rendering.**

Because the filter chain now protects `/api/auth/me`, unauthenticated requests are rejected before the controller runs and `JsonAuthenticationEntryPoint` produces the standard problem body. No new exception handler is needed.

## Risks / Trade-offs

- **The filter skip list and the permit-all list can drift.** → Both are single, adjacent definitions; tests assert `/api/auth/me` returns `401` without a token and that register and login still succeed unauthenticated.
- **`GET /api/auth/register` now returns `401` instead of `405`.** → Those paths are public only for `POST`; an unauthenticated `GET` is indistinguishable from any other unknown protected route. Acceptable and worth one sentence in the docs.
- **A promoted user may still see `USER` from `/me`.** → Intended: the old token is still a `USER` token. `docs/auth-api.md` states that `/me` reflects the token and that a re-login is required after a role change.
- **`@AuthenticationPrincipal` is null only if the route stops being protected.** → The mapping is guarded by the filter chain; the security test would fail first if that regressed.

## Migration Plan

No schema or data migration. Register and login keep their contracts. The only externally visible tightening is that non-`POST` requests to `/api/auth/register` and `/api/auth/login` now require a token instead of reaching the dispatcher; rollback is reverting the three code changes and the docs.
