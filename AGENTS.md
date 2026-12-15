# Project: ClientPulse (Mini CRM)

## Build & Test Commands
- Build: `./mvnw clean package -DskipTests`
- Test: `./mvnw test`
- Run: `./mvnw spring-boot:run`

## Tech Stack & Database
- Spring Boot 3.x, Spring Security, Spring Data JPA.
- Use H2 in-memory database (profile: dev).
- JWT for authentication (JJWT library).
- Lombok for all JPA entities.
- Java Records for all DTOs.

## Code Conventions
- Use **constructor injection** (never use `@Autowired` on fields).
- Controllers must return `ResponseEntity<>`.
- Use **Lombok** for all JPA entities (`@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor`). Do not write manual getters/setters for entities.
- Use Java **records** for all DTOs (Requests and Responses). Do not use Lombok on records.
- Use `@Valid` for request body validation. Ensure DTO records have appropriate validation annotations (e.g., `@NotBlank`, `@Email`).
- Always use DTOs for API requests and responses. Never expose entity classes directly.
- Passwords must be hashed with BCrypt.
- RESTful API design: Use plural nouns for endpoints (e.g., `/api/customers`).

## Security & Roles
- All API endpoints (except `/api/auth/**`) require JWT authentication.
- Role-based access control:
    - `ADMIN` role has full access.
    - `USER` role can read and create/update, but CANNOT delete customers.

## Boundaries
- Never modify `application.yml` or `application-dev.properties` without explicit permission.
- Always run `./mvnw test` before considering a task complete.