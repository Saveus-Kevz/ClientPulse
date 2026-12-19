# postgres-persistence Specification

## Purpose

Lets ClientPulse run against a persistent PostgreSQL database selected by the `postgres` profile, with a versioned Flyway-managed schema, while keeping H2 as the zero-setup default for development and tests.

## Requirements

### Requirement: PostgreSQL runtime profile

The system SHALL provide a `postgres` Spring profile that connects to PostgreSQL using the `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` environment variables. `DB_URL` defaults to `jdbc:postgresql://localhost:5432/clientpulse` and `DB_USERNAME` to `postgres`; `DB_PASSWORD` MUST be supplied by the environment and MUST NOT have a committed default. It MUST require `JWT_SECRET` of at least 32 characters and MUST NOT enable the H2 console.

#### Scenario: No committed database password

- **WHEN** the `postgres` profile configuration is inspected
- **THEN** the password property resolves only from `DB_PASSWORD` and contains no fallback credential

#### Scenario: Application starts against PostgreSQL

- **WHEN** the application starts with the `postgres` profile, `JWT_SECRET` set, and a reachable PostgreSQL database with the migration applied
- **THEN** startup succeeds and the auth and customer endpoints operate against that database

#### Scenario: Missing JWT secret fails fast

- **WHEN** the application starts with the `postgres` profile and `JWT_SECRET` is absent or shorter than 32 characters
- **THEN** startup fails with a configuration error rather than serving requests with a weak secret

#### Scenario: H2 console stays disabled

- **WHEN** the application runs with the `postgres` profile
- **THEN** `/h2-console` is not available as a development database console

### Requirement: Flyway-managed schema migrations

The system SHALL create and evolve the PostgreSQL schema through Flyway migrations located in `classpath:db/postgres`, with a baseline `V1__init.sql` creating the `users` and `customers` tables. Under the `postgres` profile Hibernate MUST validate the schema rather than generate it.

#### Scenario: Fresh PostgreSQL database is migrated

- **WHEN** the application starts with the `postgres` profile against an empty PostgreSQL database
- **THEN** Flyway applies `V1__init.sql`, records it in the Flyway history table, and Hibernate validates the resulting schema

#### Scenario: Schema drift is detected

- **WHEN** the PostgreSQL schema does not match the entity mappings after migrations run
- **THEN** startup fails with a schema validation error instead of altering tables

#### Scenario: Duplicate email constraints are enforced

- **WHEN** two accounts or customers are inserted with the same email differing only in case after application normalization
- **THEN** PostgreSQL rejects the duplicate with a unique constraint violation

### Requirement: H2 remains the dev and test default

The system SHALL keep H2 in-memory as the database for the default `dev` profile and the `test` profile, and MUST NOT run PostgreSQL migrations against H2.

#### Scenario: Dev profile still starts without PostgreSQL

- **WHEN** the application starts with no explicit profile
- **THEN** it uses the H2 in-memory database, the H2 console works, and no Flyway migration is applied

#### Scenario: Test suite does not require PostgreSQL

- **WHEN** the test suite runs with the `test` profile and no PostgreSQL server available
- **THEN** all tests pass against H2 and no Flyway migration is applied
