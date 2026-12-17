# Docker

The repository ships a multi-stage `Dockerfile` and a `docker-compose.yml` that run the API and
PostgreSQL together.

## Prerequisites

- Docker Desktop (Linux containers) with Compose v2
- Verify with `docker --version` and `docker compose version`

## Configure

Secrets are not committed. Copy the example file and fill in the values:

```powershell
Copy-Item .env.example .env
```

```bash
# macOS / Linux
cp .env.example .env
```

Edit `.env`:

| Variable | Required | Notes |
| --- | --- | --- |
| `DB_PASSWORD` | Yes | PostgreSQL password shared by the `db` and `app` services. No default. |
| `JWT_SECRET` | Yes | HS256 signing key, at least 32 characters. No default. |
| `DB_USERNAME` | No | Defaults to `postgres`. |

`.env` is listed in `.gitignore` and must not be committed. `.env.example` contains placeholders
only.

## Run

```bash
docker compose up --build -d
docker compose ps
docker compose logs -f app
```

On the first start Flyway applies `src/main/resources/db/postgres/V1__init.sql` (`1 - init`), then
Hibernate validates the schema and the API starts with the `postgres` profile.

| Service | Address |
| --- | --- |
| API | `http://localhost:8080` |
| PostgreSQL | `localhost:5433` (user `postgres`, database `clientpulse`) |

Port `5433` is used on the host so the container database does not collide with a locally installed
PostgreSQL on `5432`. Inside the Compose network the app connects to `db:5432`.

## Verify the database

With `psql` installed:

```bash
psql -h localhost -p 5433 -U postgres -d clientpulse \
  -c "SELECT version, description, success FROM flyway_schema_history;"
psql -h localhost -p 5433 -U postgres -d clientpulse -c "\dt"
```

Expect the history row `1 | init | true` and the tables `users`, `customers`, and
`flyway_schema_history`. In pgAdmin, connect to host `localhost`, port `5433`, database
`clientpulse`.

## Data persistence

PostgreSQL data lives in the named volume `postgres-data`.

- `docker compose restart` keeps data.
- `docker compose down` keeps data; `docker compose up -d` reuses it.
- `docker compose down -v` removes the volume and resets the database; the next `up` migrates from
  scratch.

## Troubleshooting

- **Missing secret**: Compose stops before starting containers and names the missing variable. Check
  that `.env` exists and defines `DB_PASSWORD` and `JWT_SECRET`.
- **Port already in use**: stop the local server on `8080` or local PostgreSQL on `5432`, or edit the
  host side of the port mapping.
- **First build is slow**: the Maven dependencies are downloaded into the image build stage; later
  builds reuse Docker's layer cache.
- **Inspect environment**: `docker compose config` and `docker inspect` show the rendered values, so
  treat access to the Docker daemon as access to the secrets.
