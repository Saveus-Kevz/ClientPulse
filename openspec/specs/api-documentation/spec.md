# api-documentation Specification

## Purpose

The system publishes a generated OpenAPI 3 document and Swagger UI so the HTTP contract is discoverable, machine-readable, and directly testable with a bearer token.

## Requirements

### Requirement: Generated OpenAPI document

The system SHALL publish an OpenAPI 3 document at `/v3/api-docs` that describes every API endpoint, its parameters, request and response schemas, and its authentication requirements. The document MUST be reachable without a bearer token and MUST be generated from the running application rather than a hand-maintained file.

#### Scenario: Every endpoint is described

- **WHEN** a caller requests `GET /v3/api-docs` without a token
- **THEN** the system responds `200 OK` with an OpenAPI 3 document whose paths cover the auth endpoints and the customer collection and item endpoints

#### Scenario: Schemas and errors are described

- **WHEN** the document is returned
- **THEN** it includes schemas for the auth and customer request/response bodies, the paged customer response, and the problem-detail error payload

#### Scenario: Document carries API metadata

- **WHEN** the document is returned
- **THEN** its `info` object contains a title, a version, and a description

### Requirement: Bearer security scheme

The OpenAPI document SHALL define an HTTP bearer JWT security scheme so that clients and the interactive UI can send `Authorization: Bearer <token>`. Operations that require authentication MUST reference that scheme, and the scheme MUST NOT be applied to public endpoints.

#### Scenario: Scheme is declared

- **WHEN** the document is returned
- **THEN** its components define an HTTP bearer security scheme using the JWT format

#### Scenario: Protected operations reference the scheme

- **WHEN** the document is returned
- **THEN** the customer operations and the current-account operation declare the bearer scheme as a security requirement

#### Scenario: Public operations are not marked protected

- **WHEN** the document is returned
- **THEN** registration and login do not declare a security requirement

#### Scenario: Documenting does not relax authorization

- **WHEN** a caller invokes a protected endpoint such as `DELETE /api/customers/{id}` without a token
- **THEN** the system still responds `401 Unauthorized`

### Requirement: Interactive documentation UI

The system SHALL serve the Swagger UI at `/swagger-ui/index.html` rendering the generated document, reachable without a bearer token. Requests to `/swagger-ui.html` MUST redirect to the UI rather than return an error.

#### Scenario: UI is reachable without a token

- **WHEN** a caller requests `GET /swagger-ui/index.html` without a token
- **THEN** the system responds `200 OK` with the documentation page

#### Scenario: Legacy UI path redirects

- **WHEN** a caller requests `GET /swagger-ui.html` without a token
- **THEN** the system redirects to the `/swagger-ui/index.html` location
