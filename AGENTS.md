# Project: ClientPulse (Mini CRM)

## Build & Test Commands
- Build: `./mvnw clean package -DskipTests`
- Test: `./mvnw test`
- Run: `./mvnw spring-boot:run`

On Windows PowerShell `./mvnw` resolves to `mvnw.cmd` via `PATHEXT`, so the commands above work as written. Use `.\mvnw.cmd` only if the shell cannot resolve them.

## Tech Stack & Database
- Spring Boot **4.2.0** on **Java 17**, using Spring Security, Spring Data JPA and Spring Web MVC (`spring-boot-starter-webmvc`).
- Use H2 in-memory database (profile: dev, the default profile).
- JWT for authentication (JJWT 0.12.6, HS256). Secret resolves from the `JWT_SECRET` environment variable.
- Lombok for all JPA entities.
- Java Records for all DTOs.

## Code Conventions
- Use **constructor injection** (never use `@Autowired` on fields).
- Controllers must return `ResponseEntity<>`.
- Use **Lombok** for all JPA entities (`@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor`). Do not write manual getters/setters for entities. Narrow constructor access where JPA or invariants require it — e.g. `User` uses `@NoArgsConstructor(access = AccessLevel.PROTECTED)` and `@AllArgsConstructor(access = AccessLevel.PRIVATE)` so entities can only be built through a `@Builder` constructor that normalizes fields. Exclude secret fields from `toString` (e.g. `@ToString(exclude = "passwordHash")`).
- Use Java **records** for all DTOs (Requests and Responses). Do not use Lombok on records.
- Use `@Valid` for request body validation. Ensure DTO records have appropriate validation annotations (e.g., `@NotBlank`, `@Email`).
- Always use DTOs for API requests and responses. Never expose entity classes directly.
- Passwords must be hashed with BCrypt.
- RESTful API design: Use plural nouns for endpoints (e.g., `/api/customers`).

## Security & Roles
- Authentication: every request requires a JWT **except** `/api/auth/**`, `/error`, and the dev-only `/h2-console/**`. The filter chain is stateless (no sessions, no form login, no HTTP Basic), and 401/403 responses are JSON problem details.
- New accounts are created with the `USER` role by default.
- Role-based access control is **deferred**. This change ships a single default `USER` role; the JWT already carries a `ROLE_<role>` authority (see `JwtAuthenticationFilter`), so enforcement only needs `@PreAuthorize` once a customer-delete endpoint exists. Out of scope here per `openspec/changes/add-user-auth/proposal.md` and `design.md`.
    - `ADMIN` role has full access.
    - `USER` role can read and create/update, but CANNOT delete customers.

  There are currently no `@PreAuthorize` annotations or role checks in `SecurityConfig`; access is authentication-only, so both roles behave identically today. When customer CRUD is added, enforce this rule with method security and cover both roles in tests.

## Boundaries
- Never modify `application.properties`, `application-dev.properties`, or `application-test.properties` without explicit permission.
- Always run `./mvnw test` before considering a task complete.