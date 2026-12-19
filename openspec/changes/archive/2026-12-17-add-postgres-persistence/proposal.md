# Proposal

## Why

ClientPulse only runs on an in-memory H2 database, which is wiped on every restart and cannot be used for deployment or realistic persistence testing. The project should support PostgreSQL as a first-class runtime database without changing the zero-setup H2 development and test experience.

## What Changes

- Add a `postgres` Spring profile configured by a new `application-postgres.properties` (the protected `application*.properties` files stay untouched). It uses `DB_URL` (default `jdbc:postgresql://localhost:5432/clientpulse`), `DB_USERNAME` (default `postgres`), and `DB_PASSWORD` (required, no default so no credential is committed), and requires `JWT_SECRET` because the dev fallback is not active.
- Add the PostgreSQL JDBC driver and Flyway (`spring-boot-starter-flyway` + `flyway-database-postgresql`) to `pom.xml`.
- Add a versioned baseline migration `src/main/resources/db/postgres/V1__init.sql` creating the `users` and `customers` tables to match the entities.
- Run Flyway only in the `postgres` profile: a Java configuration supplies a no-op `FlywayMigrationStrategy` outside `postgres`, since the dev and test property files cannot be edited. Under `postgres`, Hibernate runs with `ddl-auto=validate` and Flyway manages the schema.
- Keep all existing `dev` and `test` behavior on H2 and all API contracts unchanged.
- Document how to run against PostgreSQL and update README's database notes, tech stack, configuration, and project structure.

## Capabilities

### New Capabilities

- `postgres-persistence`: PostgreSQL runtime profile with Flyway-managed schema migrations, while H2 remains the default dev and test database.

### Modified Capabilities

None. The auth and customer behavior contracts are unchanged; this change adds a deployment option.

## Impact

- **Code**: `pom.xml` dependencies; new `application-postgres.properties`; new `db/postgres/V1__init.sql`; new Flyway configuration class; no changes to existing entities, repositories, services, or controllers.
- **API**: none.
- **Database**: new PostgreSQL schema created by Flyway migration `V1`; H2 dev/test schema generation unchanged.
- **Dependencies**: `spring-boot-starter-flyway`, `flyway-database-postgresql`, `org.postgresql:postgresql` (runtime).
- **Tests**: existing 89 tests stay green on H2; new tests verify the migration resource exists and that Flyway does not touch H2 in dev/test profiles.
