# customer-management Specification

## Purpose

Gives every authenticated ClientPulse user a shared book of company customers, with creation, searchable pagination, retrieval, full replacement, and administrator-only deletion.

## Requirements

### Requirement: Shared customer book

The customer collection SHALL be shared across accounts: every authenticated user sees the same customer records, and records MUST NOT be scoped to the user who created them. Creating, reading, and updating customers SHALL be available to both the `USER` and `ADMIN` roles.

#### Scenario: One user sees another user's customer

- **WHEN** user A creates a customer and user B lists customers
- **THEN** user B's list includes the customer created by user A

#### Scenario: Customer records are not owner-scoped

- **WHEN** any authenticated user retrieves or updates a customer created by a different account
- **THEN** the operation succeeds and no ownership check is applied

### Requirement: Customer creation

The system SHALL let an authenticated user create a company customer. `name` is required and at most 120 characters. `email` (max 255), `phone` (max 30), and `notes` (max 2000) are optional. A provided email MUST be valid, trimmed, lowercased, and unique case-insensitively. A provided phone MUST use only digits, spaces, `+`, `-`, parentheses, and dots. `status` defaults to `LEAD`. Success returns `201 Created` with the record and a `Location` header.

#### Scenario: Create with the required field only

- **WHEN** a user posts a customer with only a name
- **THEN** the system responds `201 Created`, the customer has status `LEAD`, a generated id, timestamps, and the `Location` header points to the new customer

#### Scenario: Create with all fields

- **WHEN** a user posts a name, email, phone, status, and notes
- **THEN** the system responds `201 Created` and echoes every submitted value with the stored email lowercased

#### Scenario: Duplicate email rejected

- **WHEN** a user creates a customer with an email that already exists on another customer, differing only in letter case
- **THEN** the system responds `409 Conflict` with a problem detail and creates no customer

#### Scenario: Invalid customer payload rejected

- **WHEN** a user submits a blank name, an invalid email, a phone with unsupported characters, a value longer than its limit, or an unknown status
- **THEN** the system responds `400 Bad Request` with per-field validation errors and creates no customer

#### Scenario: Blank optional values stored as absent

- **WHEN** a user submits empty or whitespace-only email, phone, or notes
- **THEN** the system stores those fields as absent and returns them as `null`

### Requirement: Customer listing and search

The system SHALL return customers in a paginated collection, 15 per page by default and at most 100. An optional `q` MUST match case-insensitive substrings of name, email, or phone. An optional `status` MUST filter exact status, and an unknown status value MUST return `400`. `sort` defaults to name ascending and MUST reject unsupported fields with `400`. The response SHALL include content, page, size, totalElements, and totalPages.

#### Scenario: Default page size

- **WHEN** a user lists 20 customers without paging parameters
- **THEN** the response contains 15 customers, page `0`, size `15`, totalElements `20`, and totalPages `2`

#### Scenario: Page size is capped

- **WHEN** a user requests a page size greater than 100
- **THEN** the response uses a page size of 100

#### Scenario: Search matches a name substring

- **WHEN** a user searches for `acme` and a customer is named `Acme Corp`
- **THEN** the response includes that customer

#### Scenario: Search matches an email substring

- **WHEN** a user searches for `info@` and a customer email is `info@acme.com`
- **THEN** the response includes that customer

#### Scenario: Search matches a phone substring

- **WHEN** a user searches for `555` and a customer phone contains `555`
- **THEN** the response includes that customer

#### Scenario: Search is case-insensitive and trimmed

- **WHEN** a user searches for `  ACME  `
- **THEN** the system trims the term and matches `Acme Corp`

#### Scenario: Blank search lists everything

- **WHEN** a user supplies an empty or whitespace-only `q`
- **THEN** the response is the unfiltered customer page

#### Scenario: Status filter applies

- **WHEN** a user filters by `status=ACTIVE`
- **THEN** the response contains only customers whose status is `ACTIVE`

#### Scenario: Unknown status rejected

- **WHEN** a user supplies `status=UNKNOWN`
- **THEN** the system responds `400 Bad Request`

#### Scenario: Unsupported sort rejected

- **WHEN** a user supplies a sort field the API does not support
- **THEN** the system responds `400 Bad Request`

#### Scenario: No matches returns an empty page

- **WHEN** a search or status filter matches no customers
- **THEN** the response contains an empty content list and totalElements `0`

### Requirement: Customer retrieval

The system SHALL return a single customer by id to any authenticated user. An unknown id MUST return `404 Not Found` with a problem detail.

#### Scenario: Existing customer retrieved

- **WHEN** a user requests an existing customer id
- **THEN** the system responds `200 OK` with that customer's fields

#### Scenario: Unknown customer id

- **WHEN** a user requests an id that does not exist
- **THEN** the system responds `404 Not Found` with a problem detail

### Requirement: Customer update

The system SHALL replace all editable fields of an existing customer on `PUT`. The same validation and case-insensitive email uniqueness SHALL apply, excluding the customer being updated. Optional fields omitted or blank MUST be cleared. An omitted `status` MUST keep the current status. Success returns `200 OK` with the updated record and a later `updatedAt`; an unknown id returns `404 Not Found`.

#### Scenario: Full replacement

- **WHEN** a user puts a new name, email, phone, status, and notes for an existing customer
- **THEN** the system responds `200 OK`, stores every new value, and refreshes `updatedAt`

#### Scenario: Optional field cleared by omission

- **WHEN** a user puts a customer without a phone or notes that previously had values
- **THEN** the stored phone and notes become absent

#### Scenario: Omitted status keeps the current status

- **WHEN** a user puts a customer without a status
- **THEN** the customer keeps its existing status

#### Scenario: Update email collision rejected

- **WHEN** a user puts an email already used by a different customer, differing only in letter case
- **THEN** the system responds `409 Conflict` and leaves both customers unchanged

#### Scenario: Keep the same email on update

- **WHEN** a user puts a customer with its own existing email
- **THEN** the update succeeds and no duplicate conflict is reported

#### Scenario: Invalid update payload rejected

- **WHEN** a user puts a blank name, an invalid email, an over-long value, or an unknown status
- **THEN** the system responds `400 Bad Request` with per-field validation errors and changes nothing

#### Scenario: Update unknown customer

- **WHEN** a user puts a customer id that does not exist
- **THEN** the system responds `404 Not Found`

### Requirement: Customer deletion restricted to administrators

Deleting a customer SHALL require the `ADMIN` role. An `ADMIN` delete MUST return `204 No Content` and remove the record. A `USER` request MUST return `403 Forbidden` without deleting, even when the id does not exist. An `ADMIN` deleting an unknown id MUST return `404 Not Found`. Deleting a customer SHALL free its email for reuse.

#### Scenario: Administrator deletes a customer

- **WHEN** an `ADMIN` deletes an existing customer
- **THEN** the system responds `204 No Content` and the customer no longer appears in lists or retrieval

#### Scenario: User cannot delete

- **WHEN** a `USER` deletes an existing customer
- **THEN** the system responds `403 Forbidden` and the customer remains

#### Scenario: User cannot probe ids through delete

- **WHEN** a `USER` deletes an id that does not exist
- **THEN** the system responds `403 Forbidden` rather than revealing whether the id exists

#### Scenario: Administrator deletes an unknown id

- **WHEN** an `ADMIN` deletes an id that does not exist
- **THEN** the system responds `404 Not Found`

#### Scenario: Deleted email can be reused

- **WHEN** an `ADMIN` deletes a customer and a user creates a new customer with the same email
- **THEN** the creation succeeds
