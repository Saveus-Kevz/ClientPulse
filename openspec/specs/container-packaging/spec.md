# container-packaging Specification

## Purpose

Packages ClientPulse and PostgreSQL into a self-contained Docker stack so the API can be built, started, configured, and persisted with a single Compose workflow.

## Requirements

### Requirement: Runnable application image

The system SHALL build a runnable Docker image that serves the API on port 8080 as a non-root user, using the project's Maven wrapper and a Java 17 runtime, with no host JDK or Maven required and no secrets baked into the image.

#### Scenario: Image builds and serves the API

- **WHEN** the image is built from the Dockerfile and the app container starts with valid environment variables
- **THEN** `POST /api/auth/register` on port 8080 responds `201 Created` with an access token

#### Scenario: Image contains no credentials

- **WHEN** the built image's environment and filesystem are inspected
- **THEN** it contains no `.env` file and no value for `DB_PASSWORD` or `JWT_SECRET`

#### Scenario: Container runs unprivileged

- **WHEN** the app container starts
- **THEN** its main process runs as a non-root user

### Requirement: Compose stack for app and PostgreSQL

Compose SHALL run the application and PostgreSQL 17 as separate services, with the app using the `postgres` profile, connecting to the `db` service rather than localhost, and becoming reachable only after PostgreSQL is healthy.

#### Scenario: Full stack starts with one command

- **WHEN** a developer runs `docker compose up --build` with required variables set
- **THEN** PostgreSQL passes its healthcheck, Flyway applies the schema, and the API responds on `http://localhost:8080`

#### Scenario: App waits for database health

- **WHEN** the stack starts and PostgreSQL is not yet ready
- **THEN** the app service does not start until the database healthcheck reports healthy

#### Scenario: PostgreSQL exposed on a non-conflicting host port

- **WHEN** the stack is running and a developer connects to PostgreSQL on `localhost:5433` as user `postgres` to database `clientpulse`
- **THEN** the connection succeeds and sees the migrated `users` and `customers` tables

### Requirement: Environment-supplied secrets

Compose SHALL read `DB_PASSWORD` and `JWT_SECRET` from the host environment or a gitignored `.env` file, MUST NOT provide defaults for either, and MUST fail before starting containers when either is missing. The repository MUST commit only an example file with placeholders.

#### Scenario: Missing secret fails early

- **WHEN** `DB_PASSWORD` or `JWT_SECRET` is unset and the stack is started
- **THEN** Compose exits with an error naming the missing variable and starts no containers

#### Scenario: Local secret file stays untracked

- **WHEN** a developer copies `.env.example` to `.env` and fills in values
- **THEN** git ignores `.env`, while `.env.example` remains tracked with placeholder values only

#### Scenario: Runtime receives the provided values

- **WHEN** the stack starts with `JWT_SECRET` set to a 32+ character value and `DB_PASSWORD` matching the database
- **THEN** the API signs tokens with that secret and Flyway connects using that password

### Requirement: Persistent database volume

Compose SHALL store PostgreSQL data in a named volume so customer and user records survive container restarts and recreation, and are removed only when the volume is explicitly deleted.

#### Scenario: Data survives a restart

- **WHEN** a customer is created through the API, the stack is restarted, and the customer is fetched again
- **THEN** the customer returns `200 OK` with the same data

#### Scenario: Data survives stack recreation

- **WHEN** the containers are stopped with `docker compose down` (without removing volumes) and started again
- **THEN** previously created users and customers are still present

#### Scenario: Explicit reset starts fresh

- **WHEN** the stack is stopped with `docker compose down -v` and started again
- **THEN** Flyway applies `V1__init.sql` to an empty database and earlier records are gone
