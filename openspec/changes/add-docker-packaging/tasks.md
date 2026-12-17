# Tasks

## 1. Container image and build context

- [ ] 1.1 Install Docker Desktop (not on PATH yet) and verify `docker --version` and `docker compose version` both succeed; note that remaining runtime tasks need this.
- [x] 1.2 Add `.dockerignore` excluding `target/`, `.git/`, IDE folders, `docs/`, `openspec/`, markdown, and `.env` while keeping `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/`, and `src/`; verify `.env` is excluded and `src/` is not.
- [ ] 1.3 Add a multi-stage `Dockerfile` (Maven wrapper build → Java 17 JRE runtime, non-root `app` user, port 8080, `java -jar /app/app.jar`) that skips tests during the image build and copies only the built jar; verify `docker build -t clientpulse:local .` succeeds, the image runs as non-root, and `docker inspect` shows no `DB_PASSWORD`/`JWT_SECRET` values.
- [x] 1.4 Add `.env.example` with placeholders for `DB_PASSWORD` and `JWT_SECRET` and add `.env` to `.gitignore`; verify `git check-ignore -v .env` reports a match, `git check-ignore .env.example` does not, and `.env.example` contains no real values.

## 2. Compose stack

- [ ] 2.1 Add `docker-compose.yml` with a `db` service (`postgres:17-alpine`, database `clientpulse`, user `postgres`, `DB_PASSWORD` required via `${DB_PASSWORD:?…}`, `pg_isready` healthcheck, `5433:5432` port, named volume) and an `app` service (build `.`, `8080:8080`, depends on `db` healthy, `SPRING_PROFILES_ACTIVE=postgres`, `DB_URL=jdbc:postgresql://db:5432/clientpulse`, `DB_USERNAME`, `DB_PASSWORD` and `JWT_SECRET` required via `:?`); verify `docker compose config` renders both services when the variables are set, and fails naming the missing variable when either is unset.
- [ ] 2.2 Verify the full stack: copy `.env.example` to `.env`, fill values, run `docker compose up --build -d`, check `docker compose ps` / logs show PostgreSQL healthy, Flyway applying `1 - init`, and the app started; verify `GET http://localhost:8080/api/customers` returns `401`, register/login work, and `psql -h localhost -p 5433 -U postgres -d clientpulse` shows `users`, `customers`, and the `flyway_schema_history` row.
- [ ] 2.3 Verify persistence and reset: create a customer, run `docker compose restart` and confirm `GET` still returns it; run `docker compose down` (without `-v`) then `docker compose up -d` and confirm the data is still there; run `docker compose down -v` then `docker compose up -d` and confirm the database starts empty with Flyway re-applying `1 - init`.

## 3. Documentation

- [x] 3.1 Add `docs/docker.md` covering Docker Desktop prerequisite, copying `.env.example` to `.env` and filling values, `docker compose up --build`, ports (`8080` app, `5433` database), the environment variable table, logs, the restart/down/down -v persistence behavior, and troubleshooting (port conflicts, wrapper downloads); verify every command matches the committed files.
- [x] 3.2 Update `README.md` to mention the Docker stack and link `docs/docker.md`; verify links and that the default local quick start still works without Docker.

## 4. Final verification

- [x] 4.1 Run `./mvnw test` and verify the full 98-test suite still passes; verify `git status` does not list `.env`.
- [ ] 4.2 From a clean state, run the end-to-end Docker smoke: configure `.env`, `docker compose up --build -d`, register → login → `/api/auth/me` → create/list/update customer → ADMIN delete, confirm data survives `docker compose restart`, then `docker compose down -v` resets the database.

## Workflow follow-up

- Archive the change after review and merge.
