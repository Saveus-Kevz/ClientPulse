# Design

## Context

See `proposal.md` - Why.

The application side is already container-ready in behavior:

- Spring Boot 4.2.0 on Java 17, packaged by `spring-boot-maven-plugin` as a runnable jar (`target/ClientPulse-0.0.1-SNAPSHOT.jar`).
- The `postgres` profile (`src/main/resources/application-postgres.properties`) reads `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (no default password) and `JWT_SECRET`, validates the Hibernate schema, and runs Flyway from `classpath:db/postgres`.
- The profile keeps the H2 console disabled and requires `JWT_SECRET` of at least 32 characters.

What is missing is packaging and orchestration: no `Dockerfile`, `.dockerignore`, Compose file, or `.env` ignore rule. The local machine does not have Docker on `PATH` yet, so Docker Desktop must be installed before verification. Existing ports in the developer setup: PostgreSQL on `5432`, dev server commonly on `8080`.

## Goals / Non-Goals

**Goals:**

- One multi-stage image that builds with the Maven wrapper and runs the API on Java 17 as a non-root user.
- One Compose command that starts PostgreSQL and the API, with the database migrated by Flyway and data persisted in a named volume.
- Secrets supplied only from the environment (or a gitignored `.env`), with missing values failing before containers start.
- No application source or profile property changes; 98 existing tests stay green.

**Non-Goals:**

- Kubernetes, production ingress/TLS, or image registry publishing.
- CI integration or multi-arch build matrix.
- Testcontainers or running the 98-test suite inside the Docker build.
- Acting as a production secrets manager; Compose env values are visible to local process inspection.
- Replacing the local `postgres` profile workflow.

## Decisions

**1. Multi-stage `Dockerfile` with Maven wrapper build and JRE runtime.**

- Build stage: `eclipse-temurin:17-jdk-jammy`, copy `mvnw`, `mvnw.cmd`, `.mvn/`, and `pom.xml`, run `./mvnw -B -DskipTests dependency:go-offline` to cache dependencies, then copy `src/` and run `./mvnw -B -DskipTests package`.
- Runtime stage: `eclipse-temurin:17-jre-jammy`, create a non-root user/group (`app`), copy the repackaged jar to `/app/app.jar`, `USER app`, `EXPOSE 8080`, entrypoint `["java", "-jar", "/app/app.jar"]`.
- Use an explicit jar path/wildcard for `target/*.jar` (Boot's `.jar.original` is not matched by `*.jar`).
- Tests are skipped in the image build because they run on H2 in local/CI verification; running them inside the build would require a database and double the image build time.
- Alpine runtime was considered and rejected in favor of the glibc Jammy image to avoid musl surprises; image size is secondary here.

**2. `.dockerignore` excludes non-build inputs.**

Ignore `target/`, `.git/`, `.idea/`, `.vscode/`, `openspec/`, `docs/`, `*.md`, `HELP.md`, `.env`, and IDE files. Do not ignore `mvnw`, `mvnw.cmd`, `.mvn/`, `pom.xml`, or `src/`. This keeps the build context small and ensures `.env` can never be baked into an image layer.

**3. `docker-compose.yml` runs `db` and `app` with fixed default ports.**

- `db`: `postgres:17-alpine`, `POSTGRES_DB=clientpulse`, `POSTGRES_USER=${DB_USERNAME:-postgres}`, `POSTGRES_PASSWORD=${DB_PASSWORD:?DB_PASSWORD must be set}`, ports `"5433:5432"`, volume `postgres-data:/var/lib/postgresql/data`, healthcheck `["CMD-SHELL", "pg_isready -U postgres -d clientpulse"]` with short interval/retries.
- `app`: `build: .`, ports `"8080:8080"`, `depends_on: db: condition: service_healthy`, environment `SPRING_PROFILES_ACTIVE=postgres`, `DB_URL=jdbc:postgresql://db:5432/clientpulse`, `DB_USERNAME=${DB_USERNAME:-postgres}`, `DB_PASSWORD=${DB_PASSWORD:?DB_PASSWORD must be set}`, `JWT_SECRET=${JWT_SECRET:?JWT_SECRET must be set}`.
- Top-level named volume `postgres-data`.
- Host port `5433` avoids clashing with the developer's local PostgreSQL on `5432`; the app still reaches the database on the Compose network at `db:5432`. Port `8080` is kept because it is the API's documented port; stop a locally running dev server before `compose up`.
- Pin `postgres:17-alpine` rather than an unpinned tag; PostgreSQL 18 changed its data directory layout, so pinning 17 keeps the volume path simple and predictable.
- No `version:` key (Compose v2 ignores it) and no app healthcheck to avoid adding actuator/curl to the image; startup logs and the API smoke test confirm readiness.

**4. Secrets come from host env or a gitignored `.env`.**

- Compose uses `${DB_PASSWORD:?...}` and `${JWT_SECRET:?...}` so `docker compose config`, `up`, and `run` fail immediately with the variable name and start no containers when either is unset or empty.
- Add `.env` to `.gitignore`; commit `.env.example` containing placeholder values and comments (never real secrets). `.env` is automatically read by Compose from the project directory.
- `DB_USERNAME` keeps its `postgres` default; `DB_URL` is set explicitly for the Compose network and is not a secret.
- Note in docs that Compose passes these values as container environment variables, visible to anyone who can inspect the local Docker daemon; this is acceptable for local/portfolio use and should be replaced by a secret manager in production.

**5. Named volume for persistence.**

- `postgres-data` stores `/var/lib/postgresql/data`; `docker compose restart` and `docker compose down` (without `-v`) preserve it, while `docker compose down -v` removes it and the next `up` starts with an empty database that Flyway migrates from `V1__init.sql`.
- Document the reset command and its destructive effect.

**6. Documentation and verification.**

- Add `docs/docker.md` covering prerequisites (Docker Desktop), `.env` setup, `docker compose up --build`, URLs/ports, logs, restart/persistence test, reset with `down -v`, and troubleshooting (port conflicts, missing variables, Postgres 17 volume path).
- Link it from README's quick start / project structure.
- Verification: `docker compose config` parses and rejects missing secrets; `docker compose up --build -d` reaches healthy; `/api/customers` returns `401` unauthenticated; register/login/customer CRUD smoke passes; `docker compose restart` keeps data; `down -v` resets. Until Docker Desktop is installed, only static checks can run and that limitation is reported.

## Risks / Trade-offs

- **Docker is not installed on the current machine.** → Install Docker Desktop first; implementation and image build verification depend on it. Static checks and file creation can proceed before installation.
- **Maven wrapper needs network access during image build** to download Maven/dependencies. → Layer caching with `dependency:go-offline`; docs mention first build downloads dependencies. If offline builds matter later, switch to a Maven base image or prewarmed cache.
- **Port `8080` conflict with an already running local app**, and possible `5433` conflict. → Docs instruct stopping the local server; override ports in compose if needed later.
- **`.env` accidentally committed.** → `.gitignore` includes `.env`; only `.env.example` is tracked; verification checks `git status` ignores a local `.env`.
- **Compose secrets are visible in `docker inspect`.** → Documented limitation; acceptable for local development, use a secret manager in production.
- **Volume removal loses data.** → `down -v` explicitly documented as reset; normal `down` keeps the volume.
- **Image builds on Linux containers only.** → Docker Desktop defaults to Linux containers; Windows containers are out of scope.

## Migration Plan

No application data or schema migration is needed beyond existing Flyway `V1__init.sql`. Developers without Docker are unaffected. To deploy: copy `.env.example` to `.env`, fill strong values, run `docker compose up --build -d`. Rollback is stopping the stack (`docker compose down`) and continuing with the existing local/H2 or `postgres` profile workflows; deleting the `postgres-data` volume resets container data if desired.

## Open Questions

None.
