# PostgreSQL

The default `dev` profile and the `test` profile use an in-memory H2 database,
so local development and the test suite need no database server. Use the
`postgres` profile when you want data to persist across restarts or when
running against a real PostgreSQL instance.

The `postgres` profile:

- connects with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`;
- runs Flyway migrations from `classpath:db/postgres` (`V1__init.sql` creates
  `users` and `customers`);
- lets Hibernate validate the schema (`ddl-auto=validate`) without changing it;
- disables the H2 console.

## Prerequisites

A running PostgreSQL server and an empty database. The defaults expect a
local server on port `5432` with superuser `postgres` and a database named
`clientpulse`.

Create the database once with pgAdmin's Query Tool or `psql`:

```sql
CREATE DATABASE clientpulse;
```

```bash
psql -U postgres -c "CREATE DATABASE clientpulse;"
```

## Environment variables

| Variable | Required | Default | Purpose |
| --- | --- | --- | --- |
| `DB_PASSWORD` | Yes | none | Password for `DB_USERNAME`. No password is committed, so this must be set. |
| `JWT_SECRET` | Yes | none | HS256 signing secret, at least 32 characters. The dev fallback is only in the `dev` profile. |
| `DB_URL` | No | `jdbc:postgresql://localhost:5432/clientpulse` | JDBC URL. |
| `DB_USERNAME` | No | `postgres` | Database user. |

The profile reads `spring.datasource.password=${DB_PASSWORD:}`, so leaving
`DB_PASSWORD` unset fails at connection time rather than falling back to a
credential in the repository.

## Run with PostgreSQL

PowerShell:

```powershell
$env:DB_PASSWORD = 'your-postgres-password'
$env:JWT_SECRET = 'a-secret-of-at-least-32-characters-long'
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=postgres"
```

Bash:

```bash
DB_PASSWORD='your-postgres-password' \
JWT_SECRET='a-secret-of-at-least-32-characters-long' \
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Alternatively set `SPRING_PROFILES_ACTIVE=postgres` and run
`.\mvnw.cmd spring-boot:run` without the Maven profile argument.

To point at another database or user:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/otherdb'
$env:DB_USERNAME = 'otheruser'
```

## What happens on startup

1. Flyway applies pending migrations in `src/main/resources/db/postgres` and
   records them in `flyway_schema_history`.
2. Hibernate validates the entities against the migrated schema and fails
   startup if they do not match.
3. The API starts on `http://localhost:8080`; the H2 console is unavailable.

Confirm the baseline migration ran in pgAdmin or `psql`:

```sql
SELECT version, description, success
FROM flyway_schema_history;
```

You should see `1`, `init`, and `true`. Data written through the API now
survives restarts.

## Schema changes

`ddl-auto` is `validate`, not `update`: Flyway owns the schema. To change a
table, add a new migration such as `V2__add_customer_tag.sql` in
`src/main/resources/db/postgres`, then restart with the `postgres` profile.
Never edit a migration that has already been applied; Flyway records checksums
in `flyway_schema_history`.

Flyway only migrates under the `postgres` profile. Outside it, a no-op
`FlywayMigrationStrategy` (`config/FlywayConfig.java`) keeps H2 dev and test
runs free of migration history.

## Troubleshooting

- `password authentication failed for user "postgres"` - `DB_PASSWORD` is
  missing or wrong.
- `database "clientpulse" does not exist` - create the database first.
- `Connection refused` - the PostgreSQL service is not running or is on a
  different port.
- Startup fails on the JWT secret - `JWT_SECRET` must be at least 32
  characters and is not defaulted outside the `dev` profile.
- `Schema-validation` error - the entities and the migrations disagree; add a
  migration instead of switching to `ddl-auto=update`.
- `/h2-console` returns 404 - expected; the console is disabled for this
  profile.

## Back to H2

Stop the app and run the default dev profile:

```powershell
.\mvnw.cmd spring-boot:run
```

`DB_*` and `JWT_SECRET` variables can stay set; the `dev` profile ignores the
database variables and uses its own H2 fallback secret.
