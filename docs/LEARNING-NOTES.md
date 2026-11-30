# Learning notes

One section per phase: what was built, the concepts behind it, and questions
you should be able to answer in an interview.

---

## Phase 1 – Foundation

### What we built

| File | Purpose |
|---|---|
| `pom.xml` | Removed Testcontainers (needs Docker). Added `springdoc-openapi` (Swagger UI). |
| `application.yml` | Settings shared by every profile. Reads secrets from env variables / `.env`. |
| `application-dev.yml` | Local development overrides (debug logs, detailed health). Active by default. |
| `src/test/resources/application-test.yml` | Tests use separate `*_test` databases. |
| `.env` / `.env.example` | Local secrets (git-ignored) / template that *is* committed. |
| `db/setup-db.ps1`, `db/create-databases.sql` | One-time creation of the `expense_app` user and both databases. |
| `common/entity/BaseEntity` | `id`, `createdAt`, `updatedAt`, `version` for every table. |
| `config/JpaAuditingConfig` | Fills `createdAt` / `updatedAt` automatically. |
| `common/exception/*` | Custom exceptions + one global handler returning Problem Details JSON. |
| `config/SecurityConfig` | Temporary: public URLs open, everything else returns 401. |
| `config/OpenApiConfig` | Swagger UI title + "Authorize" button for JWTs (phase 2). |
| `common/aop/*` | `@LogExecutionTime` annotation + aspect that logs method duration. |
| `common/web/PublicInfoController` | `GET /api/public/info` – first endpoint. |
| tests | Unit test (no Spring) and integration tests (full Spring context). |

### Try it

```powershell
.\mvnw spring-boot:run
```

- http://localhost:8080/api/public/info – first endpoint
- http://localhost:8080/actuator/health – shows `db` and `mongo` status
- http://localhost:8080/swagger-ui.html – interactive API docs
- http://localhost:8080/api/expenses – returns 401 (security works)

### Concepts

**Spring Boot auto-configuration.** Boot looks at the jars on the classpath and
configures beans for you. PostgreSQL driver + `spring.datasource.*` → a
`DataSource` connection pool (HikariCP). `spring-boot-starter-security` → every
URL is locked until you define your own `SecurityFilterChain`.

**Starters.** A starter is a dependency that pulls in a group of libraries
(`spring-boot-starter-data-jpa` = Hibernate + Spring Data + HikariCP …).
The parent POM fixes compatible versions, which is why most dependencies
have no `<version>`.

**Profiles.** `application-{profile}.yml` overrides `application.yml` when that
profile is active. `spring.profiles.default: dev` is used when none is chosen;
tests use `@ActiveProfiles("test")`. In production you'd run with
`--spring.profiles.active=prod`.

**Externalized configuration.** Never hard-code secrets. `${DB_PASSWORD}` is read
from (highest priority first) command-line args → environment variables →
`.env` (imported via `spring.config.import`) → yml defaults like `${DB_HOST:localhost}`.

**Flyway vs `ddl-auto`.** Flyway runs versioned SQL scripts (`V1__...sql`) once each
and records them in `flyway_schema_history`. Hibernate's `ddl-auto: validate` only
checks entities match the tables. Never use `ddl-auto: update` in production – it
can't rename columns or migrate data, and isn't reviewable.

**Why a dedicated DB user.** The app connects as `expense_app`, not the `postgres`
superuser. If the app is compromised, the damage is limited to its own databases
(principle of least privilege).

**`@MappedSuperclass` and auditing.** `BaseEntity` has no table; its columns are
inherited by each entity. `@EnableJpaAuditing` + `AuditingEntityListener` set
`@CreatedDate` / `@LastModifiedDate` before insert/update.

**Optimistic locking (`@Version`).** Each update runs
`UPDATE ... SET version = 6 WHERE id = ? AND version = 5`. If another request
changed the row first, 0 rows match and Hibernate throws
`OptimisticLockException` instead of silently overwriting.

**`open-in-view: false`.** By default Spring keeps the DB session open until the
HTTP response is written, which hides lazy-loading bugs and holds connections
longer. Turning it off forces you to load what you need inside the service layer.

**Global exception handling.** `@RestControllerAdvice` + `@ExceptionHandler` methods
catch exceptions thrown by any controller. We return `ProblemDetail` (RFC 9457),
a standard error format. Security exceptions are re-thrown so Spring Security
still returns 401/403. The catch-all hides internal details from clients but logs them.

**AOP (Aspect-Oriented Programming).** Cross-cutting code (logging, timing,
transactions, security) lives in an *aspect* instead of every method.
Spring creates a **proxy** around the bean; `@Around` advice runs before/after
the real method. `@Transactional`, `@Cacheable` and `@PreAuthorize` all work this way.
Gotcha: calling `this.otherMethod()` inside the same class skips the proxy.

**Records.** `record InfoResponse(String app, String status, Instant serverTime)` is an
immutable class with constructor, accessors, `equals`, `hashCode`, `toString`.
Ideal for DTOs (data sent over the API).

**Virtual threads (Java 21).** `spring.threads.virtual.enabled: true` handles each
request on a lightweight virtual thread, so blocking I/O (DB calls) doesn't tie
up a scarce platform thread.

**Unit vs integration tests.**
`GlobalExceptionHandlerTest` builds MockMvc around one fake controller – no Spring
Boot, no database, runs in milliseconds. `PublicEndpointsIntegrationTest` starts the
whole app (`@SpringBootTest`) with the security filter chain and real databases.

### Spring Boot 4 notes (newer than most tutorials)

- Starters are more modular: `spring-boot-starter-webmvc` (was `-web`),
  and each starter has a matching `-test` starter.
- Mongo URI property: `spring.mongodb.uri` (was `spring.data.mongodb.uri`).
- Test annotations moved, e.g. `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`.
- `@MockBean` is gone – use `@MockitoBean`.
- Jackson 3 (`tools.jackson.*` packages) is the default JSON library.
- `MockMvcTester` gives AssertJ-style assertions for MockMvc.

### Problems we hit and how we fixed them

Real debugging stories are great interview answers ("Tell me about a bug you fixed").

| Symptom | Root cause | Fix |
|---|---|---|
| Maven: `PKIX path validation failed: validity check failed` | PC clock 12 h behind (Windows Time service disabled). The server's new TLS certificate looked "not valid yet". | Re-enabled Windows Time service + NTP sync. Lesson: TLS, JWT expiry and schedulers all depend on a correct clock. |
| Flyway: `permission denied for schema public` | `expense_tracker` already existed, owned by `postgres`; our script skipped creating it. In PostgreSQL 15+ only the DB owner can create tables in `public`. | `ALTER DATABASE expense_tracker OWNER TO expense_app` (now part of `create-databases.sql`, so re-running is safe). |
| `/actuator/health` returned 503 in tests | The mail health indicator tried to reach Mailpit (not running) → overall status DOWN. | `management.health.mail.enabled: false` until emails are added in phase 6. |
| `password authentication failed for user "postgres"` | Saved password was out of date. | Temporarily allowed localhost without a password (`pg_hba.conf` → `trust`), set a new password, restored `scram-sha-256`. |

### Interview questions

1. What does `@SpringBootApplication` combine? *(`@Configuration`, `@EnableAutoConfiguration`, `@ComponentScan`)*
2. How does auto-configuration decide what to configure? *(`@Conditional...` annotations: class on classpath, bean missing, property set)*
3. How would you keep a DB password out of source code?
4. Flyway vs `ddl-auto=update` – which in production and why?
5. What is optimistic locking? When would you choose pessimistic locking instead?
6. What is `open-in-view` and why disable it?
7. `@ControllerAdvice` vs `@RestControllerAdvice`?
8. How does Spring AOP work internally, and why doesn't self-invocation trigger an aspect?
9. Difference between a unit test and an integration test? When use each?
10. What are Java records and why are they good DTOs?
