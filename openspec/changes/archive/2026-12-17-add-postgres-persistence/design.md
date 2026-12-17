# Design

## Context

See `proposal.md` - Why. Current state that shapes the approach:

- `spring.profiles.default=dev`, and `application-dev.properties` configures H2 in-memory with `ddl-auto=create-drop`. `application-test.properties` does the same for an isolated `testdb`.
- Those three property files (`application.properties`, `application-dev.properties`, `application-test.properties`) are protected by `AGENTS.md` and must not be edited.
- `User` and `Customer` map `UUID` ids and `Instant` timestamps, with `varchar` lengths declared per column (`email` 255, `password_hash` 100, `role` 16, `name` 120, `phone` 30, `status` 16, `notes` 2000).
- Boot 4.2.0 manages Flyway 12.11.0 and the PostgreSQL driver 42.7.14, and publishes `spring-boot-starter-flyway` with the `org.springframework.boot.flyway.autoconfigure` package.
- Flyway auto-configuration activates whenever `flyway-core` is on the classpath, which the starter guarantees - including under `dev` and `test`.

## Goals / Non-Goals

**Goals:**

- A `postgres` profile that runs the same application against a real PostgreSQL database.
- Schema owned by versioned SQL migrations, with Hibernate only validating it.
- Zero change to the `dev` and `test` experience: no PostgreSQL needed, no migrations applied to H2.

**Non-Goals:**

- Testcontainers or any Docker requirement.
- Migrating existing H2 data (it is in-memory and disposable).
- Connection pooling tuning, read replicas, or production secrets management.
- Making PostgreSQL the default profile.

## Decisions

**1. Add the three dependencies without versions, except the driver's scope.**

`spring-boot-starter-flyway`, `org.flywaydb:flyway-database-postgresql`, and `org.postgresql:postgresql` (runtime) all come from the Boot 4.2.0 BOM, so no version literals enter `pom.xml`. The starter brings Flyway auto-configuration; the database module is required because Flyway 12 keeps PostgreSQL support outside `flyway-core`. H2 support stays in `flyway-core`, so no H2 module is added.

**2. Keep H2 as the default and add a separate `postgres` profile file.**

`application-postgres.properties` is a new file, so the protected dev/test files stay untouched. It sets:

- `spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/clientpulse}`
- `spring.datasource.username=${DB_USERNAME:postgres}`
- `spring.datasource.password=${DB_PASSWORD:}`
- `spring.datasource.driver-class-name=org.postgresql.Driver`
- `spring.jpa.hibernate.ddl-auto=validate`
- `spring.jpa.open-in-view=false`
- `spring.flyway.locations=classpath:db/postgres`
- `spring.h2.console.enabled=false`

Hibernate detects the PostgreSQL dialect from the JDBC connection, so no `hibernate.dialect` is set. `show-sql` stays off, and Hikari keeps its defaults (overridable per environment with `SPRING_DATASOURCE_HIKARI_*` variables if a host caps connections).

Defaults target a local developer database; every value is overridable by environment variable. `spring.profiles.default=dev` is unchanged, so a plain `mvnw spring-boot:run` still uses H2.

Alternative considered: converting `dev` itself to PostgreSQL. Rejected - it breaks the zero-setup quick start and forces every contributor to install a database.

**3. Gate migrations with a profile-scoped no-op `FlywayMigrationStrategy`.**

Because the starter is on the classpath everywhere, Flyway would otherwise run on H2 too. A small `@Configuration` declares:

```java
@Bean
@Profile("!postgres")
FlywayMigrationStrategy noOpMigrationStrategy() {
    return flyway -> { };
}
```

`FlywayAutoConfiguration` uses a `FlywayMigrationStrategy` bean when present, so outside `postgres` the initializer calls the no-op instead of `migrate()`. Under `postgres` the bean is absent and the default `flyway.migrate()` runs. Migrations live only under `classpath:db/postgres`, so even an accidental default run would find nothing.

Alternatives considered: `spring.flyway.enabled=false` in dev/test (impossible without editing protected files); `spring.flyway.locations` pointing at a non-existent path for dev/test (still relies on Flyway tolerating a missing location, and would need the same property edits). The profile-gated bean is explicit and testable.

**4. Hand-write `V1__init.sql` to match the entity mappings exactly.**

`ddl-auto=validate` fails on any mismatch, so the migration mirrors the mappings:

- `users`: `id uuid` primary key, `email varchar(255) not null unique`, `password_hash varchar(100) not null`, `role varchar(16) not null`, `created_at timestamp(6) with time zone not null`.
- `customers`: `id uuid` primary key, `name varchar(120) not null`, `email varchar(255) unique`, `phone varchar(30)`, `status varchar(16) not null`, `notes varchar(2000)`, `created_at` and `updated_at timestamp(6) with time zone not null`.

`Instant` maps to `timestamp with time zone` under Hibernate 7, and ids are generated in the application, so no database defaults are needed. Case-insensitive email uniqueness keeps working because both entities lowercase emails before persisting, and the repository's `lower(...) like ... escape '!'` search is portable to PostgreSQL.

Alternative considered: generating the schema with `ddl-auto=update` and letting Flyway baseline later. Rejected - it leaves no reviewable schema and defeats validation.

**5. Test the parts that do not need a database, and keep the suite on H2.**

- A resource test asserts `db/postgres/V1__init.sql` is on the classpath and contains both table definitions plus the unique email constraint.
- A context test under the `test` profile asserts Flyway left no `flyway_schema_history` table in H2, proving the no-op strategy works.
- The existing 89 tests continue to run on H2 unchanged; no test requires a live PostgreSQL server.

Alternative considered: Testcontainers with a real PostgreSQL. Deferred - Docker is not installed on this machine, and the migration correctness is verified by the manual smoke test instead.

**6. Document PostgreSQL in `docs/postgres.md`, linked from the README.**

Setup has enough moving parts (install, create database, `JWT_SECRET`, profile flag, Flyway behavior) to deserve its own page, while the README keeps a short pointer and an updated tech-stack row.

## Risks / Trade-offs

- **`ddl-auto=validate` rejects the first migration over a type or length mismatch.** → The SQL mirrors the mappings column by column; the manual smoke test is the gate, and any mismatch surfaces at startup with the offending column.
- **Flyway could run against H2 and create a history table.** → Profile-gated no-op strategy plus a test asserting no `flyway_schema_history` in the `test` profile.
- **No password is committed, so `DB_PASSWORD` must be supplied.** → The property has an empty fallback, matching the project's other credential handling; a missing password fails at connection time instead of silently using a shared default, and `docs/postgres.md` states it as a required variable.
- **The `postgres` profile fails at startup when `JWT_SECRET` is unset.** → Intended fail-fast behavior already implemented by `JwtService`; the docs call it out as a required step.
- **Flyway 12's PostgreSQL module could be missed.** → The dependency is explicit and its absence fails at startup with Flyway's clear "unsupported database" error, not silently.

## Migration Plan

No data migration: H2 data is in-memory and disposable. To adopt PostgreSQL: create the `clientpulse` database, set `DB_PASSWORD` and `JWT_SECRET`, then run with `--spring.profiles.active=postgres`; Flyway applies `V1__init.sql` on first start and Hibernate validates afterwards. Rollback is starting with the `dev` profile again - no code changes required. Existing H2-based tests and the default developer workflow are unaffected.
