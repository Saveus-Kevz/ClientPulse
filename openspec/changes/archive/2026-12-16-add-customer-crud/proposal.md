# Proposal

## Why

ClientPulse currently authenticates users but stores no CRM data, so the product has nothing to manage beyond accounts. Customer management is the next roadmap item: a shared customer book gives every authenticated user a place to record the companies they work with, and it is the first feature that needs the existing `USER`/`ADMIN` roles to behave differently.

## What Changes

- Add a `Customer` entity representing a company account: name, optional email, phone, status (`LEAD`, `ACTIVE`, `INACTIVE`), notes, and created/updated timestamps.
- Add REST endpoints under `/api/customers`:
  - create a customer,
  - list customers with pagination (default 15 per page) and a single search term matched against name, email, and phone,
  - filter the list by status,
  - read one customer,
  - replace one customer,
  - delete one customer.
- Enforce `ADMIN`-only deletion with method security; authenticated `USER`s can read, create, and update but receive `403` on delete.
- Validate requests with Bean Validation, return `409` for a duplicate customer email, and return `404` for an unknown customer id, all through the existing RFC 9457 problem-detail contract.
- **BREAKING**: remove `GET /api/customers/ping`, the temporary bearer-token probe, now that a real customer endpoint exists.
- Document the new API in `docs/customer-api.md` and refresh the README endpoint table and quick start.

## Capabilities

### New Capabilities

- `customer-management`: company customer records, including creation, paginated search and status filtering, retrieval, full replacement, validation and duplicate-email handling, and role-gated deletion.

### Modified Capabilities

None. `user-auth` continues to describe registration, login, and bearer-token protection unchanged; the new role rule lives with the customer behavior it protects.

## Impact

- **Code**: new `customer` domain classes (entity, status enum, repository, service, controller, request/response/page records); additions to `common` for customer-specific exceptions and their problem-detail mappings; `SecurityConfig` gains method security; existing `CustomerController` is replaced.
- **API**: new `/api/customers` collection and item endpoints; `GET /api/customers/ping` is removed.
- **Database**: a new `customers` table, created by Hibernate under the existing dev/test `ddl-auto` settings. No migration tooling is introduced.
- **Dependencies**: none added; Spring Data JPA, Validation, Security, and the test starters already cover this feature.
- **Tests**: repository, service, controller/security, validation, search, pagination, and duplicate-email coverage; the existing ping test is retired.
