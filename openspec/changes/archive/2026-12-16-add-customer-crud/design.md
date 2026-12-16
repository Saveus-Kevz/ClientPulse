# Design

## Context

See `proposal.md` for motivation and `specs/customer-management/spec.md` for the behavior contract.

The codebase already has a stateless JWT filter that populates an `AuthenticatedUser` principal and a `ROLE_<role>` authority, but `SecurityConfig` has no method security and there is no domain code beyond `User`. `GlobalExceptionHandler` maps validation errors, duplicate user email, bad credentials, missing static resources, and unexpected failures to RFC 9457 problem details. H2 runs with `ddl-auto=create-drop` in dev/test. Conventions from `AGENTS.md`: Lombok on entities, records for DTOs, constructor injection, `ResponseEntity<>` controllers, and `@Valid` request bodies.

## Goals / Non-Goals

**Goals:**

- One coherent company-customer model with a stable JSON contract.
- Create, searchable/paginated list, read, full replace, and role-gated delete.
- Case-insensitive duplicate-email protection that survives concurrent requests.
- Predictable `400`/`403`/`404`/`409` behavior through the existing problem-detail contract.

**Non-Goals:**

- Contacts/people at a company, deals, notes search, import/export.
- Account ownership by an internal sales rep, or per-user visibility.
- Soft delete, audit history, or a production migration tool.
- A UI; this change is API-only.

## Decisions

### Customer is a company account, without contacts or an owner

`Customer` has `name` (company name), optional `email` (company inbox), optional `phone`, `status`, optional `notes`, and timestamps. The earlier `company` field is dropped because it would duplicate `name` once the record is understood as a company. There is no `owner_id`: the book is shared, and roles only gate deletion.

Alternatives: model a contact person plus a company (two entities or two fields) was rejected as unnecessary for the current scope; a per-user owner column was rejected because `AGENTS.md` describes a role rule, not ownership, and the spec is explicitly shared. Contacts and ownership can be added later without changing this table's meaning.

### Persistence: `customers` table with a nullable, unique email

`Customer` is a Lombok entity mapped to `customers`:

- `id` UUID, generated.
- `name` not null, length 120.
- `email` nullable, unique, length 255.
- `phone` nullable, length 30.
- `status` enum stored as `STRING`, not null, length 16, default `LEAD`.
- `notes` nullable, length 2000.
- `createdAt` not null and not updatable; `updatedAt` not null.

H2 (like most databases) allows multiple `NULL`s in a unique column, so optional email and uniqueness coexist. Email is stored trimmed and lowercased, which makes the database constraint case-insensitive in practice.

Normalization lives in the entity's `@PrePersist`/`@PreUpdate` hooks: trim `name`, trim/lowercase email, trim phone/notes, blank optional values to `null`, default status, and set timestamps. Following the `User` pattern, the entity uses `@Data`, a protected no-args constructor for JPA, a private all-args constructor, and a `@Builder` on the editable-field constructor so callers cannot set id or timestamps.

Alternatives: a separate `phone_normalized` column was deferred (see risks); soft delete was rejected because it would conflict with email reuse; a database migration was rejected because the project deliberately uses Hibernate `ddl-auto` in dev/test only.

### Layering: controller -> service -> repository, with record DTOs

`CustomerController` handles HTTP mapping only and returns `ResponseEntity<>`. `CustomerService` owns normalization, uniqueness checks, pagination sanitation, entity-to-DTO mapping, and transactions. `CustomerRepository` is a `JpaRepository<Customer, UUID>` with the search query.

DTOs are records:

- `CustomerRequest(name, email, phone, status, notes)` with Bean Validation.
- `CustomerResponse(id, name, email, phone, status, notes, createdAt, updatedAt)`.
- `PageResponse<T>(content, page, size, totalElements, totalPages)`.

`Page` is not serialized directly: its JSON shape is Spring framework detail and has changed between Boot versions. `PageResponse` is a deliberate, stable contract.

Alternatives: returning entities was rejected by project convention and would leak persistence details; MapStruct was rejected as unnecessary for a handful of fields; a custom pagination wrapper was preferred over `PagedModel` for a simple, explicit payload.

### One request record for create and update

Both operations use `CustomerRequest`. Validation is identical. `status` is optional: on create, omitted means `LEAD`; on update, omitted keeps the existing status. On update, omitted or blank optional fields (`email`, `phone`, `notes`) clear the stored value, matching full-replacement semantics.

Alternatives: separate create/update records or validation groups would make validation stricter but add classes and duplication for little benefit at this size. PATCH was rejected because records cannot distinguish an absent field from an explicit `null` without extra machinery.

### Search: one optional term, escaped wildcards

`GET /api/customers?q=` runs a single JPQL query with optional predicates:

```text
(:status is null or c.status = :status)
and (:q is null or
     lower(c.name)  like lower(concat('%', :q, '%')) escape '!' or
     lower(c.email) like lower(concat('%', :q, '%')) escape '!' or
     lower(c.phone) like lower(concat('%', :q, '%')) escape '!')
```

The service trims `q`, treats blank as `null`, and escapes `!`, `%`, and `_` before binding so user input cannot inject wildcards. `notes` is intentionally excluded to avoid noisy matches. Status is a separate exact filter because free-text `active` would collide with names, emails, and notes.

Alternatives: Spring Data Specifications would compose filters cleanly but add a second repository abstraction for only two optional predicates; derived query methods would need four branches for "q only / status only / both / neither"; native SQL was rejected to keep the query portable.

### Pagination: clamped size and a sort whitelist

The controller uses `@PageableDefault(size = 15, sort = "name", direction = ASC)`. The service clamps `size` to 1..100 and validates every requested sort property against `name`, `email`, `phone`, `status`, `createdAt`, and `updatedAt`; anything else becomes a `400` rather than a framework `500` or an arbitrary column sort.

Alternatives: relying on Spring's default maximum (2000) permits oversized responses; allowing arbitrary sort fields can produce `PropertyReferenceException` or expose fields unintentionally.

### Authorization: `@PreAuthorize` on the service delete

`SecurityConfig` gains `@EnableMethodSecurity`. `CustomerService.delete` is annotated `@PreAuthorize("hasRole('ADMIN')")`. Method security runs before the method body, so a `USER` deleting an unknown id receives `403` rather than a `404` that would confirm existence. The JWT filter already supplies `ROLE_USER`/`ROLE_ADMIN`.

One trap needs explicit handling: method security throws `AuthorizationDeniedException`, and the existing catch-all `@ExceptionHandler(Exception.class)` would turn it into a `500` before the security filter's `AccessDeniedHandler` sees it. `GlobalExceptionHandler` therefore gains an `AccessDeniedException` handler that returns the same `403` problem body as `JsonAccessDeniedHandler`.

Alternatives: a filter-chain matcher on `DELETE /api/customers/**` would work and would use the existing handler, but it duplicates endpoint knowledge in `SecurityConfig` and bypasses the service rule; the annotation keeps the rule with the operation and matches the `AGENTS.md` direction.

### Error mapping: specific exceptions, no accidental 500s

New exceptions and handlers:

- `CustomerNotFoundException` -> `404` problem detail.
- `DuplicateCustomerEmailException` -> `409` problem detail.
- `InvalidCustomerQueryException` -> `400` for an unsupported sort.
- `MethodArgumentTypeMismatchException` -> `400` for an unknown `status` value or a malformed UUID path.
- `AccessDeniedException` -> `403` as described above.

Create and update use `saveAndFlush` and translate a `DataIntegrityViolationException` into `DuplicateCustomerEmailException`, mirroring the user-registration race handling. Update checks `existsByEmailIgnoreCaseAndIdNot` first for a friendly message; the constraint remains the final authority.

Alternatives: letting exceptions fall through to the generic handler was rejected because it turns client mistakes and authorization failures into `500`s; `ResponseStatusException` was rejected to keep error shape centralized.

### Retire the ping probe

`GET /api/customers/ping` and its nested record are removed. It existed only to prove bearer authentication worked before any domain endpoint existed; `GET /api/customers` now covers that. Leaving it would also sit confusingly beside `GET /api/customers/{id}`.

## Risks / Trade-offs

- **Phone search misses differently formatted input** (stored `+1 (555) 010-0100`, searched `5550100`) -> Accept for now, document the limitation, and add a digits-only search column in a later change if phone lookup becomes a real workflow.
- **User-supplied `%`/`_` as wildcards** -> Escape with `!` in the service and cover it with a search test.
- **Method-security denials becoming `500`** -> Add the `AccessDeniedException` handler and test both roles, including `USER` deleting an unknown id.
- **Unsupported sort fields or status values becoming `500`** -> Whitelist sort properties, add the type-mismatch handler, and test both.
- **Duplicate-email race** -> Unique database constraint plus `DataIntegrityViolationException` translation, as in registration.
- **Unique email blocks re-adding a removed customer if soft delete is added later** -> This change uses hard delete and frees the email; `INACTIVE` is the archival path. Revisit the index if soft delete is introduced.
- **H2 vs a production database** -> JPQL only, no native queries; schema is created by Hibernate in dev/test.
- **`@Data` on a JPA entity** -> Entities are never used as map keys or in sets; API boundaries use DTOs.
- **Large lists** -> Default 15 and a hard cap of 100; add indexes when data volume justifies them.

## Migration Plan

1. Add `CustomerStatus`, `Customer`, and `CustomerRepository`; verify the repository tests against H2.
2. Add the DTO records and `CustomerService`, including normalization, search escaping, and duplicate handling.
3. Replace `CustomerController` with the CRUD endpoints and remove `ping`.
4. Enable method security and add the exception/handler changes.
5. Replace the ping tests with repository, service, and controller/security coverage.
6. Update `docs/customer-api.md` and the README.

Rollback: delete the `customer` domain additions, restore the ping endpoint and its test, remove method security from `SecurityConfig`, and drop the new handlers. H2 data is in-memory and disposable; no production migration or data repair is involved.
