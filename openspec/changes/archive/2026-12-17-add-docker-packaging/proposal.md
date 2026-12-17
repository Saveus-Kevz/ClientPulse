# Proposal

## Why

ClientPulse runs against PostgreSQL through the `postgres` profile, but starting it still requires a locally installed JDK, Maven, and PostgreSQL server with hand-set environment variables. Nothing in the repository describes how to package or deploy the app as a self-contained stack, and secrets are passed ad hoc from a shell. A container setup gives a reproducible local deployment: the app image and database start with one command, credentials stay out of the repository, and database data survives restarts.

## What Changes

- Add a multi-stage `Dockerfile` that builds the jar with the Maven wrapper and runs it on a Java 17 JRE as an unprivileged user; tests are skipped in the image build because they need a build-time runner only.
- Add `.dockerignore` to exclude `target/`, VCS metadata, IDE files, and `.env` from the build context.
- Add `docker-compose.yml` with two services:
  - `app` on port `8080`, built from the Dockerfile, running the `postgres` profile, pointed at the `db` service via `DB_URL`, and waiting for the database healthcheck before starting.
  - `db` using `postgres:17-alpine`, database `clientpulse`, user `postgres`, a `pg_isready` healthcheck, a named volume for data, and host port `5433` (to avoid colliding with a locally installed PostgreSQL on `5432`).
- Require `DB_PASSWORD` and `JWT_SECRET` from the host environment; fail `docker compose` configuration early with a clear message when either is unset. Commit `.env.example` with placeholders and ignore `.env` in `.gitignore`.
- Document the workflow in `docs/docker.md` and link it from `README.md`.

No API, schema, or application-profile behavior changes.

## Capabilities

### New Capabilities

- `container-packaging`: building the application image, running the app and PostgreSQL together with Compose, supplying secrets through the environment, waiting for database health, and persisting database data across container restarts and re-creation.

### Modified Capabilities

None.

## Impact

- **Code**: new `Dockerfile`, `.dockerignore`, `docker-compose.yml`, `.env.example`; `.gitignore` gains `.env`.
- **Deployment**: the stack is reachable at `http://localhost:8080`; PostgreSQL is reachable from the host at `localhost:5433` for inspection.
- **Dependencies**: Docker Desktop (or another Compose-capable Docker engine) becomes an optional development prerequisite; the Maven build and tests are unchanged.
- **Docs**: new `docs/docker.md`, README quick-start/Docker section and project structure.
- **Tests**: existing 98 tests unchanged; container verification is via `docker compose config`, `docker compose up --build`, API smoke checks, and a restart/persistence check.
