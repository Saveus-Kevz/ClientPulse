# Tasks

## 1. Domain model and repository

- [x] 1.1 Add `CustomerStatus` (`LEAD`, `ACTIVE`, `INACTIVE`) and the `Customer` entity with the `customers` table mapping, Lombok annotations, narrowed constructors, and `@PrePersist`/`@PreUpdate` normalization and timestamps; verify `./mvnw -q -DskipTests compile` succeeds.
- [x] 1.2 Add `CustomerRepository` with case-insensitive existence checks and the optional `q`/`status` search query; verify `CustomerRepositoryTest` passes and covers save/reload, blank-to-null normalization, unique-email violation, name/email/phone search, status filtering, and paging.

## 2. DTOs and service

- [x] 2.1 Add `CustomerRequest`, `CustomerResponse`, and `PageResponse` records with the validation annotations from the design; verify `CustomerRequestValidationTest` passes for a valid payload and for each invalid field (blank name, bad email, bad phone, over-long values).
- [x] 2.2 Add `CustomerNotFoundException`, `DuplicateCustomerEmailException`, and `InvalidCustomerQueryException`, then implement `CustomerService` with transactional create/get/update/delete/list, normalization, duplicate handling, wildcard escaping, page-size clamping, and sort whitelisting; verify `CustomerServiceTest` passes for defaults, cleared optional fields, retained status, duplicate collisions, not-found, wildcard escaping, and invalid sort.
- [x] 2.3 Wire the service to map entities to `CustomerResponse` and `PageResponse` without exposing entities; verify `CustomerServiceTest` asserts every response field and page metadata.

## 3. HTTP API and authorization

- [x] 3.1 Replace `CustomerController` with the `POST`, paged `GET`, item `GET`, `PUT`, and `DELETE` endpoints returning `ResponseEntity<>`, and remove the `ping` endpoint and record; verify `CustomerControllerTest` passes for `201` with `Location`, paged list, retrieval, replacement, and that a valid request to the retired ping path returns `404`.
- [x] 3.2 Add problem-detail handlers for customer not found, duplicate customer email, invalid query, type mismatch, and `AccessDeniedException`; verify controller tests for `400`, `404`, `409`, and `403` problem bodies.
- [x] 3.3 Enable method security and annotate `CustomerService.delete` with `@PreAuthorize("hasRole('ADMIN')")`; verify tests show `USER` receives `403` for both existing and unknown ids, while `ADMIN` receives `204` for an existing id and `404` for an unknown one.
- [x] 3.4 Add `docs/customer-api.md` with request, response, search/paging, and error examples plus the note on promoting a dev user to `ADMIN` and logging in again for an updated token; verify the examples match the controller tests.
- [x] 3.5 Update the README feature list, API table, and quick-start commands for the customer endpoints and the retired ping probe; verify every link and example command is accurate.

## 4. Integration verification

- [x] 4.1 Run `./mvnw test` and verify the full suite passes with no remaining references to the ping endpoint.
- [x] 4.2 Run the app with the dev profile and smoke-test register -> create -> list/search -> update -> promote to `ADMIN` -> re-login -> delete; verify status codes, `Location`, page metadata, and problem bodies match the spec.

## Workflow follow-up

- Archive the change after review and implementation are complete.
- Verify the archived capability at `openspec/specs/customer-management/spec.md`.
