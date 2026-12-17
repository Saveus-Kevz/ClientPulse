# Tasks

## 1. Dependencies and PostgreSQL profile

- [x] 1.1 Add `spring-boot-starter-flyway`, `org.flywaydb:flyway-database-postgresql`, and `org.postgresql:postgresql` (runtime) to `pom.xml` without explicit versions; verify `.\mvnw.cmd -q -DskipTests compile` succeeds and `.\mvnw.cmd dependency:tree` shows Flyway 12.11.0 and the PostgreSQL driver 42.7.14.
- [x] 1.2 Add `src/main/resources/application-postgres.properties` with `DB_URL`/`DB_USERNAME` defaults and a `DB_PASSWORD` placeholder with no fallback (`${DB_PASSWORD:}`), `ddl-auto=validate`, `spring.flyway.locations=classpath:db/postgres`, and the H2 console disabled; verify a test that reads the classpath resource asserts those keys and values — including that the password property has no fallback credential — and that `dev`/`test` properties are untouched.
- [x] 1.3 Add a `@Configuration` with a `@Profile("!postgres")` no-op `FlywayMigrationStrategy` bean; verify a `test`-profile context test asserts no `flyway_schema_history` table exists in H2, proving migrations only run under `postgres`.

## 2. Schema migration

- [x] 2.1 Write `src/main/resources/db/postgres/V1__init.sql` creating `users` and `customers` with the exact column types, lengths, nullability, and unique email constraints the entities declare; verify a resource test asserts the script exists and contains both tables, the unique email constraints, and the `timestamp(6) with time zone` timestamp columns.

## 3. Documentation

- [x] 3.1 Add `docs/postgres.md` covering installing PostgreSQL, creating the `clientpulse` database, the three `DB_*` variables (`DB_URL` and `DB_USERNAME` defaults, `DB_PASSWORD` required with no default), the required `JWT_SECRET`, running with `--spring.profiles.active=postgres`, how Flyway applies `V1__init.sql`, and how to return to H2; verify every command is copy-paste runnable.
- [x] 3.2 Update `README.md`: intro and feature bullet, Tech stack database row (H2 for dev/test, PostgreSQL via the `postgres` profile), a short PostgreSQL pointer to `docs/postgres.md`, the Configuration table entries, and the project structure for the new properties, migration, and config class; verify links resolve and the quick start still works on the default profile.

## 4. Integration checks

- [x] 4.1 Run `.\mvnw test` and verify the full suite passes on H2 with no Flyway migration applied.
- [x] 4.2 With a local PostgreSQL installed, create the database, set `DB_PASSWORD` (no default) and `JWT_SECRET`, run the app with the `postgres` profile, and smoke-test register -> login -> `/api/auth/me` -> create/list/update customer -> ADMIN delete; verify startup validation passes, `flyway_schema_history` contains `V1`, and data survives an application restart.

## Workflow follow-up

- Archive the change once review requirements are satisfied.
