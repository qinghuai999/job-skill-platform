# Engineering Notes

Conventions shared by the three backend services. Read this before adding code.

## Stack

- Java 17, Spring Boot 4.0.x, Maven (use `./mvnw`; build with a JDK 17+).
- MySQL 8.4, Flyway migrations, Spring Data JPA (`ddl-auto=validate`).
- Redis only in job-service, only as a cache.
- Tests: JUnit 5, Mockito, MockMvc, Testcontainers (Docker must be running).

Spring Boot 4 moved several things compared with Boot 3:

| Boot 3 | Boot 4 |
| --- | --- |
| `spring-boot-starter-web` | `spring-boot-starter-webmvc` (tests: `spring-boot-starter-webmvc-test`) |
| `org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc` | `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` |
| `@MockBean` | `org.springframework.test.context.bean.override.mockito.MockitoBean` |
| Jackson 2 (`com.fasterxml.jackson.databind`) | Jackson 3 (`tools.jackson.databind`); annotations stay in `com.fasterxml.jackson.annotation` |
| `org.testcontainers.containers.MySQLContainer` | `org.testcontainers.mysql.MySQLContainer` (Testcontainers 2) |

When an import does not resolve, look in the jars under `~/.m2` rather than guessing.

## Package layout

```text
com.jobskill.<service>
├── controller/    HTTP only: parameters, status codes, DTOs. No business logic, no repositories.
├── service/       Business rules and transaction boundaries.
├── repository/    Spring Data repositories and queries. No business decisions.
├── entity/        JPA entities and enum converters. Never returned from a controller.
├── dto/request/   Request bodies with Bean Validation annotations.
├── dto/response/  Response bodies (records).
├── mapper/        Entity to DTO conversion.
├── client/        Calls to other services (interaction-service only).
├── config/        Framework and infrastructure configuration.
├── security/      JWT verification and authorisation rules (already written).
└── exception/     ErrorCode, ApiException, ApiError, GlobalExceptionHandler (already written).
```

## Rules

- Constructor injection only. No field `@Autowired`.
- Controllers return DTOs. Entities and the API contract evolve independently.
- Raise business failures as `new ApiException(ErrorCode.X, "message safe to show the caller")`.
  Add new codes to the service's `ErrorCode`; never build an error body by hand.
- Validate every request with Bean Validation (`@Valid` on bodies, constraints on parameters).
- Get the caller with `@AuthenticationPrincipal Jwt jwt` and `AuthenticatedUser.from(jwt)`.
  Never accept a user id from the request.
- Multi-step writes go in one `@Transactional` service method.
- Log with SLF4J. Never log passwords, tokens or secrets. No `System.out`.
- No configuration values in code: use `application.yml` with environment-variable placeholders,
  bound through `@ConfigurationProperties` records.
- Inject `java.time.Clock` wherever "now" or "today" matters so tests can fix the date. The
  `Clock` bean runs in the business time zone (`app.time-zone`, default `Australia/Brisbane`),
  so `LocalDate.now(clock)` is the Brisbane date on any host. Never call `LocalDate.now()`
  without the clock: in a container that is the UTC date.

## Enums stored as integers

Columns such as `users.role` and `job_postings.employment_type` hold an integer code.
The mapping is written in the column's SQL `COMMENT` and in `docs/PROJECT_SPEC.md` section 27.1.

- The Java enum carries the code explicitly: `FULL_TIME(0)`.
- A JPA `AttributeConverter` maps both ways and rejects unknown codes.
- Never use `Enum.ordinal()` or `@Enumerated(EnumType.ORDINAL)`: reordering the enum would
  silently change stored meaning.
- Changing a mapping means changing the enum, the converter, a new migration that updates the
  column comment, and the spec.

## Database

- Each service owns one schema and connects with an account that can access nothing else.
- Schema changes are new Flyway files (`V3__...sql`); never edit a migration that has been applied.
- No foreign keys and no repositories across schemas.
- Timestamps are `Instant` in Java and `TIMESTAMP` in MySQL. The JDBC session is pinned to UTC
  in the connection URL so the conversion is the same on every host. This is independent of the
  business time zone: an instant is the same moment in any zone, and the zone is applied only
  when a date is derived from it or when it is displayed. Do not set `hibernate.jdbc.time_zone`: it shifts `LocalDate` values by
  a day on hosts east of UTC.

## Tests

- `@IntegrationTest` (in `src/test/.../support`) starts the whole application with real security
  filters and a MySQL container. Contexts are cached, so the container starts once per run.
- `JwtTestSupport.bearer(userId, "ADMIN")` mints a real signed token for the `Authorization` header.
- Prefer a few tests of real behaviour (authorisation, uniqueness, transactions, calculations)
  over many tests of trivial code.

## Why the shared classes are copied, not shared

`security/` and `exception/` are nearly identical in the three services. They are deliberately
duplicated: each service must build and deploy on its own, and a shared library would couple
their release cycles for about ten small classes.
