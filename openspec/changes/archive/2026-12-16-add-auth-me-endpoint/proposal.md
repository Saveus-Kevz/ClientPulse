# Proposal

## Why

ClientPulse issues a role inside every JWT, but nothing exposes that role back to the caller. After registering, a user has no way to confirm which role their token carries, so a `403` from `DELETE /api/customers/{id}` looks like a bug instead of the expected `USER` restriction. Adding a self-introspection endpoint makes the effective role observable and removes the guesswork from both manual testing and client code.

## What Changes

- Add `GET /api/auth/me`, returning the authenticated caller's `id`, `email`, and `role` as carried by the presented token.
- Require a bearer token for `/api/auth/me`; only `POST /api/auth/register` and `POST /api/auth/login` stay public.
- Narrow the JWT filter's skip rule and the security filter chain's permit-all list from the whole `/api/auth/**` prefix to those two endpoints, so `/api/auth/me` is authenticated like any other API route.
- Return the same `401 Unauthorized` problem body as other protected endpoints when the token is missing, malformed, expired, or tampered with.
- Document the endpoint in `docs/auth-api.md` and add it to the README endpoint table, including the note that the role comes from the token and a promoted user must log in again.

No registration or login behavior changes, and no request accepts a role.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `user-auth`: adds current-account introspection, and narrows bearer-token protection from "everything outside `/api/auth/`" to "everything except register and login", since `/api/auth/me` is authenticated.

## Impact

- **Code**: `AuthController` gains a `GET /me` handler; `JwtAuthenticationFilter.shouldNotFilter` and `SecurityConfig` move from a path prefix to explicit public endpoints; a small response record reuses the existing `UserResponse`.
- **API**: one new authenticated endpoint. The public surface shrinks from all of `/api/auth/**` to two exact paths.
- **Database**: none.
- **Dependencies**: none added.
- **Tests**: controller coverage for the returned identity, the `401` without a token, and confirmation that register and login remain public; a filter/security test proving `/api/auth/me` is authenticated.
