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

---

## Phase 2 – Signup, login, remember me, roles

### What we built

| Area | Files | Purpose |
|---|---|---|
| Database | `V1__create_users.sql`, `V2__create_refresh_tokens.sql` | Users; refresh tokens (only SHA-256 hashes stored) |
| User | `user/User`, `Role`, `UserRepository` | Entity, USER/ADMIN enum, case-insensitive email lookup |
| Settings | `security/SecurityProperties`, `user/AdminProperties` | `app.security.*` / `app.admin.*` as typed, validated records |
| Validation | `common/validation/StrongPassword` (+ validator) | Custom constraint: 8–72 chars, letter + digit |
| Login plumbing | `security/AppUserDetails`, `AppUserDetailsService` | Teach Spring Security how to load our users |
| JWT | `security/JwtConfig`, `TokenService` | Sign (encode) and verify (decode) HS256 tokens |
| Auth API | `auth/AuthController`, `AuthService`, `dto/*` | `/api/auth/signup`, `/login`, `/refresh`, `/logout`, `/logout-all` |
| Refresh tokens | `auth/RefreshToken`, `RefreshTokenRepository`, `RefreshTokenService`, `RefreshTokenCookies` | Remember me, rotation, reuse detection, cookie flags |
| Profile API | `user/UserController`, `UserService` | `/api/users/me` (view, rename, change password) |
| Admin API | `user/AdminUserController` | `/api/admin/users` list + enable/disable (ADMIN only) |
| First admin | `user/AdminAccountInitializer` | Creates the admin from `.env` at startup |
| Lockout | `security/LoginAttemptService` | 5 wrong passwords → locked 15 minutes |
| Security rules | `config/SecurityConfig`, `security/Rest*` | Who may call what; 401/403 as JSON |
| Tests | 45 tests in total | Unit (Mockito), slice (`@DataJpaTest`), end-to-end (MockMvc) |

### How login works

```
 1. POST /api/auth/login {email, password, rememberMe}
      AuthenticationManager → AppUserDetailsService loads user by email
                            → locked? disabled? → compare BCrypt hash
      ✔ → access token (JWT, 15 min) in JSON  +  refresh token in HttpOnly cookie

 2. GET /api/users/me   Authorization: Bearer <JWT>
      BearerTokenAuthenticationFilter → JwtDecoder checks signature, exp, iss
      → role claim "USER" becomes authority ROLE_USER → controller runs

 3. Access token expired → POST /api/auth/refresh (browser sends cookie by itself)
      old refresh token revoked, new one issued (rotation) → new access token

 4. POST /api/auth/logout → refresh token revoked, cookie deleted (Max-Age=0)
```

### Try it yourself in Swagger

1. Run the app, open http://localhost:8080/swagger-ui.html
2. **Auth → POST /api/auth/signup** → *Try it out* → edit the example → *Execute* → **201**
3. **POST /api/auth/login** with the same email/password and `"rememberMe": true` → copy `accessToken`
4. Click **Authorize** (top right) → paste the token (no "Bearer " needed) → *Authorize*
5. **My account → GET /api/users/me** → **200** with your profile
6. **Admin → GET /api/admin/users** → **403** (you're a USER)
7. *Logout* in the Authorize dialog, log in as the admin from `.env`, authorize with that token → **200**
8. **POST /api/auth/refresh** → works without a token: the browser sent the cookie
9. Paste an access token into https://jwt.io to see its header and payload (never paste production tokens into websites)

### Concepts

**Authentication vs authorization.** Authentication = *who are you?* (login, JWT check → 401 if it fails).
Authorization = *what may you do?* (`hasRole('ADMIN')` → 403 if it fails).

**Spring Security filter chain.** Every request passes through a chain of servlet filters before
reaching a controller. Ours: `BearerTokenAuthenticationFilter` reads the JWT and sets the
`SecurityContext`; `AuthorizationFilter` applies the URL rules; `ExceptionTranslationFilter` turns
security exceptions into 401/403 via our `RestAuthenticationEntryPoint` / `RestAccessDeniedHandler`.
Errors there happen *before* any controller, which is why `@RestControllerAdvice` can't handle them.

**Sessions vs tokens (stateless).** A session stores "who is logged in" on the server and gives the browser
a session-id cookie. A JWT carries that information itself, signed. The server stores nothing, so any
server instance can verify it (easy to scale). Downside: a JWT can't be "taken back" before it expires.
That's why access tokens are short (15 min) and refresh tokens are stored and revocable.

**JWT structure.** `header.payload.signature`, each Base64URL-encoded. The payload is *readable by anyone*;
the signature only proves it wasn't changed. Claims we use: `iss`, `sub` (user id), `iat`, `exp`, `role`, `email`.

**HS256 vs RS256.** HS256 = one shared secret signs and verifies (good for one app). RS256 = private key
signs, public key verifies (good when other services must verify but not create tokens).

**BCrypt.** Slow on purpose (cost factor 10 ≈ 1024 rounds), with a random salt per password, so identical
passwords get different hashes and brute-forcing is expensive. Only the first 72 bytes count (hence our max length).
`DelegatingPasswordEncoder` stores `{bcrypt}…` so the algorithm can be upgraded later.

**Why SHA-256 is fine for refresh tokens but not passwords.** A refresh token is 256 random bits:
nothing to guess. Passwords are human-chosen and guessable, so they need a slow, salted hash.

**Cookie flags.** `HttpOnly` (JS can't read it → XSS can't steal it), `Secure` (HTTPS only),
`SameSite=Strict` (not sent from other sites → CSRF protection), `Path=/api/auth` (sent only where needed),
`Max-Age` (persistent "remember me" cookie) vs no Max-Age (session cookie, gone when the browser closes).

**CSRF and why it's disabled here.** CSRF tricks a browser into sending a request with cookies the browser
attaches automatically. Our API is authorized by the `Authorization` header, which browsers never attach
automatically, and our only cookie is SameSite=Strict. With session cookies, CSRF protection must stay on.

**XSS.** Injected JavaScript running in your page. It could read tokens from `localStorage`, but not HttpOnly cookies.
So: keep the access token in memory (JS variable), the refresh token in an HttpOnly cookie.

**Refresh token rotation + reuse detection.** Each refresh replaces the token. If a replaced token is used
again, either the user or an attacker has an old copy → revoke all sessions of that user.

**`@Transactional(noRollbackFor = …)`.** By default a RuntimeException rolls the transaction back.
On reuse detection we revoke everything *and* throw, so we tell Spring to commit anyway.

**Why login is NOT `@Transactional`.** The lockout counter is saved by an event listener during
`authenticate()`. If login ran in a transaction, the BadCredentialsException would roll that save back.

**Spring events.** `AuthenticationManager` publishes `AuthenticationFailureBadCredentialsEvent` /
`AuthenticationSuccessEvent`; `@EventListener` methods react. The publisher doesn't know the listeners
(loose coupling). Events are synchronous by default (same thread, same transaction rules).

**User enumeration.** "Wrong password" and "no such email" give the same 401 message, so attackers
can't discover which emails are registered.

**Dirty checking.** Inside a transaction, changing a managed entity (`user.setFullName(...)`) is enough.
Hibernate detects the change and writes it at commit. No `save()` call needed.

**`@ConfigurationProperties` (records).** YAML → typed, validated Java objects. Better than scattering
`@Value("${...}")`: one place, type-safe Durations ("15m"), startup fails fast if something's missing.

**`ApplicationRunner`.** Code that runs once after the app has started, here to create the first admin.

**`@PreAuthorize` + URL rules (defense in depth).** Admin endpoints are protected both by
`/api/admin/**` in `SecurityConfig` and by `@PreAuthorize("hasRole('ADMIN')")` on the controller.

**401 vs 403.** 401 Unauthorized: not authenticated (no or bad token). 403 Forbidden: authenticated but not allowed.
Also used: 409 Conflict (duplicate email), 423 Locked (too many failed logins).

**Test types used.**
- *Unit* (`AuthServiceTest`, `LoginAttemptServiceTest`, `StrongPasswordValidatorTest`): Mockito mocks, no Spring, milliseconds.
- *Slice* (`UserRepositoryTest`, `@DataJpaTest`): only JPA + DB, rolls back after each test.
- *End-to-end* (`AuthFlowIntegrationTest`, `@SpringBootTest` + MockMvc): everything incl. security; commits, so it cleans up before *and* after each test.
- *Parameterized* (`@ParameterizedTest @ValueSource`): one test, many inputs.

### Problems we hit in phase 2

| Symptom | Root cause | Fix |
|---|---|---|
| IntelliJ "Start Failed … DirectoryLock" | IntelliJ's `.port` socket file can't be deleted on this Windows build, so every restart was blocked | Start IntelliJ via `D:\DevTools\IntelliJ-launcher\Start-IntelliJ.ps1` (Desktop shortcut "IntelliJ (Expense Tracker)") |
| "release version 5 not supported" | IntelliJ CE 2025.2 can't import with the project's Maven Wrapper (3.10.1) → no libraries, Java 1.5 fallback | IntelliJ setting: Maven home = `D:\DevTools\Maven\apache-maven-3.9.16` |
| "Cannot resolve method getFullName" | IntelliJ CE 2025.2 ships without the Lombok plugin | Installed the Lombok plugin |
| "package … does not exist" though the file exists | IntelliJ's incremental build remembered old failed builds | Build → Rebuild Project |
| `UserRepositoryTest` failed after adding integration tests | Integration test left rows in the test DB | Clean up in `@BeforeEach` **and** `@AfterEach` |
| Signup with `"  Ana@x.com "` rejected | `@Email` validation runs before the service trims | Expected behaviour; the service still lowercases and trims valid emails |

### Interview questions

1. Explain the difference between authentication and authorization, and between 401 and 403.
2. Walk through what happens when a request with `Authorization: Bearer …` reaches the app.
3. What's inside a JWT? Is it encrypted? What can and can't you put in it?
4. Why use a short-lived access token plus a refresh token? Where should each be stored in a browser?
5. What do HttpOnly, Secure and SameSite do? Which attacks do they stop?
6. When do you need CSRF protection, and why could we disable it here?
7. Why BCrypt for passwords? What is a salt? Why not SHA-256?
8. What is refresh-token rotation and how does reuse detection work?
9. How would you log a user out of all devices with stateless JWTs?
10. How does Spring's `@EventListener` work? Sync or async? How do transactions interact with it?
11. What does `@Transactional(noRollbackFor = …)` do? Why does self-invocation bypass `@Transactional`?
12. `@PreAuthorize` vs URL-based rules: when do you use which?
13. How do you prevent brute-force login attempts? What is user enumeration?
14. `@Value` vs `@ConfigurationProperties`?
15. Unit vs slice vs integration tests: give an example of each from this project.

---

## Phase 3 – Income, categories, expenses

### What we built

| Area | Files | Purpose |
|---|---|---|
| Database | `V3__create_categories.sql`, `V4__create_incomes.sql`, `V5__create_expenses.sql` | Tables, CHECK constraints, indexes, 10 seeded default categories |
| Categories | `category/*` | Defaults (read-only, shared) + your own custom categories |
| Income | `income/*` | Record salary and other income; list with date filter + paging |
| Expenses | `expense/*` | Record spending; search with any combination of filters |
| Helpers | `security/CurrentUserId`, `common/Money`, `common/DateRanges`, `common/web/SortValidator` | Logged-in user id, money rounding/formatting, date defaults, safe sorting |
| Tests | `support/IntegrationTestSupport` + 3 integration test classes (16 tests) | Shared signup/login/cleanup helpers |

### Endpoints

| Method | URL | Notes |
|---|---|---|
| GET / POST | `/api/categories` | List defaults + mine / create mine |
| PUT / DELETE | `/api/categories/{id}` | Only my own; 403 for defaults; 409 if expenses use it |
| GET / POST | `/api/incomes` | `?from=&to=&page=&size=&sort=amount,desc` |
| GET / PUT / DELETE | `/api/incomes/{id}` | |
| GET / POST | `/api/expenses` | `?from=&to=&categoryId=&minAmount=&maxAmount=&paymentMethod=&q=` + paging |
| GET / PUT / DELETE | `/api/expenses/{id}` | |

### Try it in Swagger
1. Log in, **Authorize** with the token.
2. **Categories → GET** — note the id of "Food & Dining".
3. **Income → POST** `{"amount": 60000, "source": "Salary", "receivedOn": "2026-11-01"}`
4. **Expenses → POST** a few expenses with different categories, dates and amounts.
5. **Expenses → GET** with filters, e.g. `categoryId=1`, `from=2026-11-01`, `q=dinner`, `sort=amount,desc`.

### Concepts

**BigDecimal for money, never double.** `0.1 + 0.2` in double is `0.30000000000000004`. BigDecimal is exact.
Database type `NUMERIC(12,2)`; validation `@DecimalMin("0.01") @Digits(integer = 10, fraction = 2)`.

**`LocalDate` vs `Instant`.** An expense happens on a *calendar date* (no time zone) → `LocalDate` / SQL `DATE`.
"When was this row created" is an exact moment → `Instant` / `TIMESTAMPTZ`.

**Ownership checks (authorization on data).** Every query includes the user: `findByIdAndUserId(id, userId)`.
Someone else's id returns **404, not 403**, so attackers can't even learn that the record exists.
This prevents IDOR (Insecure Direct Object Reference), one of the most common API vulnerabilities.

**`@CurrentUserId` (meta-annotation).** A custom annotation carrying `@AuthenticationPrincipal(expression = …)`.
Spring Security finds it on the parameter and evaluates the SpEL against the JWT → the user id. One line, no duplication.

**JPA Specifications (dynamic queries).** Each filter is a small reusable predicate; only the filters the user sent
are combined with `Specification.allOf(...)`. Alternative approaches: Querydsl, Criteria API by hand, or many
`findByXAndY` methods (explodes combinatorially).

**N+1 problem and `@EntityGraph`.** Listing 20 expenses and reading each `getCategory().getName()` would run
1 + 20 queries with lazy loading. `@EntityGraph(attributePaths = "category")` fetches them with a JOIN in one query.

**`getReferenceById`.** Returns a lazy proxy with just the id, so linking an expense to its user needs no SELECT.

**Pagination.** `Pageable` from `?page=0&size=20&sort=amount,desc` → SQL `LIMIT/OFFSET` + a `COUNT(*)` query.
We return our own `PageResponse` (stable JSON) and cap `size` at 100. Sort fields are whitelisted:
an unknown field would otherwise cause a 500, and sorting by hidden columns can leak information.

**SQL LIKE escaping.** In `LIKE`, `%` and `_` are wildcards. User text is escaped so searching for "50%"
finds the literal text. Still a bound parameter → no SQL injection.

**Database constraints as the last line of defence.** `CHECK (amount > 0)`, a CHECK on payment methods,
foreign keys (`category_id` has no cascade, so a used category can't disappear), and a unique index
`(COALESCE(user_id, 0), LOWER(name))` (one name per owner, case-insensitive, with NULL owners treated as one).

**`ON DELETE CASCADE`.** Deleting a user deletes their categories, incomes and expenses in the database.
Tests rely on this for cleanup.

**Shared defaults vs per-user copies.** Default categories are rows with `user_id NULL` that everyone can read.
Alternative: copy the defaults for each user at signup (more rows, but users could then rename them).

### Problems we hit in phase 3

| Symptom | Root cause | Fix |
|---|---|---|
| Search for `50%` found nothing in a test | MockMvc encoded the hand-written `%25` a second time | Pass values as URI template variables: `uri("/api/expenses?q={q}", "50%")` |
| `"a_p"` test expected 0 results but got 1 | Test data mistake: "Pizz**a_p**arty" really contains it | Used `"ta_i"`, which matches "taxi" only if `_` were a wildcard |

### Interview questions

1. Why is BigDecimal used for money? How do you compare two BigDecimals (`equals` vs `compareTo`)?
2. `LocalDate`, `LocalDateTime`, `Instant`: when do you use each?
3. What is IDOR, and how does this project prevent it? Why 404 instead of 403?
4. What is the N+1 select problem? Name two ways to fix it.
5. How do JPA Specifications work? When would you choose them over derived query methods?
6. How does Spring Data pagination work in SQL? What's the problem with large OFFSETs?
7. Why whitelist sort fields?
8. What does `getReferenceById` return, and when is it useful?
9. Why put CHECK constraints in the database if Java already validates?
10. How do `%` and `_` behave in SQL LIKE, and how do you search for them literally?

---

## Phase 4 – Budgets and "Expenditure exceeded" alerts

### What we built

| Area | Files | Purpose |
|---|---|---|
| Database | `V6__create_budgets.sql` | Budgets with CHECK constraints (incl. a cross-column rule for CUSTOM dates) |
| Periods | `budget/BudgetPeriod`, `common/DateRange` | WEEKLY (Mon–Sun), MONTHLY (calendar month), CUSTOM (start–end) |
| Budgets API | `budget/BudgetController`, `BudgetService`, `dto/*` | CRUD + `/api/budgets/status` |
| Alerts | `BudgetService.alertsFor`, `dto/BudgetAlert`, `expense/dto/ExpenseSavedResponse` | Saving an expense returns `{expense, alerts}` |
| Time | `config/ClockConfig` | Injectable `Clock` for "today" |
| Tests | `BudgetPeriodTest` (unit, 14), `BudgetIntegrationTest` (8) | Period maths, alert levels, full API flows |

### How the alert works

```
POST /api/expenses  {amount: 1000, categoryId: Food, spentOn: 2026-11-20}
  1. save expense                                 (transaction starts)
  2. for each ACTIVE budget that covers this date + category:
       window = period.rangeFor(2026-11-20)  ->  01 Nov .. 30 Nov
       spent  = SUM(expenses in window [in category])   <- includes the new one (auto-flush)
       level  = spent > limit ? EXCEEDED : spent >= limit * threshold% ? WARNING : OK
  3. return { "expense": {...}, "alerts": [ only WARNING / EXCEEDED ] }   (commit)

  "Expenditure exceeded! 'Food budget' limit is 5,000.00 for 01 Nov 2026 – 30 Nov 2026,
   and you've spent 5,100.00 (102.0%)."
```

### Try it in Swagger
1. **Budgets → POST** `{"name": "Food budget", "amount": 5000, "categoryId": 1, "period": "MONTHLY"}`
2. **Expenses → POST** a 4,500 Food expense → `alerts[0].level = "WARNING"`
3. Another 1,000 → `"EXCEEDED"` with the message above
4. **Budgets → GET /status** (optionally `?date=2026-11-15`) → spent / remaining / percent per budget
5. Try a CUSTOM budget: `"period": "CUSTOM", "startDate": "2026-12-20", "endDate": "2027-01-05"`

### Concepts

**Enum with behaviour (strategy pattern).** Each `BudgetPeriod` constant overrides `rangeFor(...)`.
Adding a new period means adding one constant, not hunting down `if/switch` chains.

**`java.time` adjusters.** `previousOrSame(MONDAY)`, `lastDayOfMonth()` handle weeks across years and
28/29/30/31-day months (leap years included) correctly. Never do date maths by hand.

**Cross-field validation.** `@AssertTrue boolean isPeriodDatesValid()` in the request record checks rules that
involve several fields (CUSTOM needs start ≤ end). The database has the same rule as a CHECK constraint.

**Same-transaction read-your-writes.** The SUM query runs in the transaction that saved the expense.
Hibernate's flush mode AUTO writes pending changes before a query that touches the same table, so totals include it.

**Comparing exact amounts, not rounded percentages.** A unit test caught that 799.99 of 1,000 (79.999%) displays as
"80.0%". Decisions use `spent >= limit × threshold / 100` with BigDecimal; rounding is only for display.

**Synchronous result vs events.** The alert must be in the HTTP response (for the popup), so it's a direct call.
In phase 6 the same moment will also publish an event so notifications/emails happen without slowing the response.

**Injectable `Clock`.** `LocalDate.now(clock)` instead of `LocalDate.now()`: tests can control "today".

**Parameterized tests with `@CsvSource`.** One test method, many rows of input/expected output: perfect for edge cases
(Sunday vs Monday, leap years, exactly at the threshold, one cent over the limit).

**`left join fetch`.** Overall budgets have no category; an inner `join fetch` would silently drop them.

### Problems we hit in phase 4

| Symptom | Root cause | Fix |
|---|---|---|
| Unit test: 799.99 of 1,000 gave WARNING at an 80% threshold | Level was decided on the percentage *rounded* to one decimal (80.0) | Compare exact BigDecimal amounts; round only for display |

### Interview questions

1. How would you model "weekly / monthly / custom" periods? Why an enum with methods instead of `switch`?
2. How do you find the Monday of the week containing a date in Java? The last day of a month?
3. How do you validate rules that span multiple fields of a request?
4. Why is the new expense included in the SUM even though the transaction hasn't committed yet?
5. Why must money comparisons use exact values rather than rounded percentages?
6. When should a side effect be a synchronous call vs an application event?
7. Why inject a `Clock` instead of calling `LocalDate.now()`?
8. `join fetch` vs `left join fetch`: what's the difference in the result?

---

## Phase 5 – Savings goals and analysis

### What we built

| Area | Files | Purpose |
|---|---|---|
| Database | `V7__create_savings_goals.sql` | Goals with target, saved amount, optional deadline |
| Savings goals | `savings/*` | CRUD, deposits/withdrawals, progress %, monthly amount needed, overdue flag |
| Aggregate queries | `ExpenseRepository` / `IncomeRepository` + `common/DailyTotal`, `expense/CategoryTotal` | SUM / COUNT / GROUP BY done by PostgreSQL |
| Analysis | `analysis/AnalysisService`, `Granularity`, `dto/*` | Summary, by-category, trend (DAY/WEEK/MONTH) |
| Monthly report | `analysis/MonthlyReportService` | Summary vs previous month, categories, weekly trend, budgets, goals, highlights |
| Caching | `config/CacheConfig`, `@Cacheable` / `@CacheEvict` | Reports cached; cleared on every income/expense/category change |
| Tests | `AnalysisIntegrationTest` (8), `SavingsGoalIntegrationTest` (4) | Hand-calculated expected numbers |

### Endpoints

| Method | URL | Notes |
|---|---|---|
| GET / POST | `/api/savings-goals` | List with progress / create |
| GET / PUT / DELETE | `/api/savings-goals/{id}` | |
| POST | `/api/savings-goals/{id}/contributions` | `{"amount": 5000}` deposit, `{"amount": -2000}` withdraw |
| GET | `/api/analysis/summary?from=&to=` | Default: this month. Compared with the equally long period before |
| GET | `/api/analysis/by-category?from=&to=` | Biggest first, % of spending |
| GET | `/api/analysis/trend?from=&to=&granularity=WEEK` | DAY (max 366 days), WEEK, MONTH; empty buckets = 0 |
| GET | `/api/analysis/monthly-report?month=2026-11` | Everything for one month + highlights |

### Try it in Swagger
1. Add a few incomes and expenses across two months.
2. **Analysis → summary** with `from`/`to` → income, expenses, savings rate, top categories, % change.
3. **trend** with `granularity=WEEK` and `MONTH` → chart data (phase 7 draws it with Chart.js).
4. **monthly-report** with `month=2026-11` → read the `highlights`.
5. **Savings goals → POST** `{"name": "Emergency fund", "targetAmount": 100000, "targetDate": "2027-12-31"}`,
   then a contribution → see `progressPercent` and `monthlyNeeded`.

### Concepts

**Let the database aggregate.** `SUM`, `COUNT`, `GROUP BY` run in PostgreSQL, which returns one row per day/category
instead of every expense. Much less data over the wire, and it uses the `(user_id, spent_on)` index.

**DTO projections (JPQL constructor expressions).** `select new com.expensetracker.common.DailyTotal(e.spentOn, sum(e.amount))`
creates records directly from query results: no entities, no dirty checking, no lazy-loading surprises.

**`coalesce(sum(...), 0)`.** SUM over zero rows is NULL in SQL, not 0.

**Gap filling for charts.** The database only returns days that have data. Java walks every bucket
(day/week/month) and fills missing ones with 0, so a chart doesn't silently skip a week. `TreeMap.subMap(start, end)`
sums a bucket without scanning all days.

**Comparisons and percentages.** Change % = (current − previous) / previous × 100, `null` when previous is 0
(dividing by zero has no meaning; "infinite % increase" isn't useful). Savings rate is `null` without income.

**Spring Cache abstraction.** `@Cacheable(cacheNames = "analysis", key = "{'summary', #userId, #range, #previous}")`:
the first call runs the queries, later identical calls return the stored result. `@CacheEvict(allEntries = true)` on
every write clears it. The default provider is an in-memory map; Redis/Caffeine can be plugged in without code changes.
Keys must include the user id, or users would see each other's numbers.

**Cache trade-offs.** `allEntries = true` is simple but clears every user's entries on any change. Per-user eviction
or a short TTL (Caffeine) scale better. Cached values must be immutable (records + `toList()`) so nobody changes a shared result.

**Self-invocation (again).** `MonthlyReportService` is a separate bean. If it were a method in `AnalysisService`
calling `this.summary(...)`, the call wouldn't pass through the proxy and the cache would be skipped.

**Derived query methods.** `findByUserIdOrderByTargetDateAscNameAsc`: Spring Data builds the query from the method name.

**Consistent money scale.** Every amount leaves the API with 2 decimals (`Money.of`). A test caught `0` instead of `0.00`.

### Problems we hit in phase 5

| Symptom | Root cause | Fix |
|---|---|---|
| Completed goal returned `"remaining": 0` instead of `0.00` | `BigDecimal.ZERO` has scale 0 | Wrap in `Money.of(...)` so all money has 2 decimals |

### Interview questions

1. Why aggregate in SQL instead of loading all rows into Java?
2. What is a JPQL constructor expression? When would you use an interface projection instead?
3. What does `SUM` return for zero rows, and how do you handle it?
4. How would you produce a weekly chart that includes weeks with no data?
5. How does `@Cacheable` decide whether to use the cache? What must the key contain here?
6. What are the risks of caching (stale data, memory, multi-instance deployments)? How do Redis or a TTL help?
7. Why didn't we put the monthly report method inside `AnalysisService`?
8. How do you compute "amount needed per month to reach a goal by a date"? What edge cases exist?

---

## Phase 6 – Emails, notifications, audit log, recurring expenses, monthly report

### What we built

| Area | Files | Purpose |
|---|---|---|
| Database | `V8__email_verification_and_tokens.sql`, `V9__create_recurring_expenses.sql` | Verified flag, email preference, single-use tokens, recurring expenses |
| Mail | `mail/MailService`, `EmailTemplates`, `AppMailProperties` | HTML + text emails, sent `@Async`, failures logged |
| Account emails | `auth/UserTokenService`, `AccountEmailListener`, `event/AccountEvents` | Verify email, forgot/reset password, "password changed" notice |
| Notifications (MongoDB) | `notification/*` | Bell list, unread count, mark read, budget alerts (deduplicated), TTL 180 days |
| Audit log (MongoDB) | `audit/*` | Signups, logins, failures, lockouts, password events, IP + user agent, TTL 1 year |
| Recurring expenses | `recurring/*` | Weekly/monthly/yearly; daily job at 00:05 with catch-up |
| Monthly report | `report/*` | Job on the 1st at 08:00: saves report in MongoDB, notifies, emails (idempotent) |
| Infrastructure | `config/AsyncSchedulingConfig` | `@EnableAsync`, `@EnableScheduling` |
| Tests | 7 new classes (27 tests) + `support/TestMailbox` | Emails captured in memory; Awaitility waits for async work |

### Endpoints

| Method | URL | Notes |
|---|---|---|
| POST | `/api/auth/verify-email` | `{"token": "..."}` from the email link |
| POST | `/api/auth/resend-verification` | Logged in; older links stop working |
| POST | `/api/auth/forgot-password` | Always 202 with the same message |
| POST | `/api/auth/reset-password` | `{"token", "newPassword"}`; unlocks the account, logs out all devices |
| PUT | `/api/users/me/preferences` | `{"monthlyReportEmail": false}` |
| GET | `/api/users/me/activity` | My login/security history |
| GET | `/api/notifications` (`?unreadOnly=true`), `/unread-count` | |
| POST | `/api/notifications/{id}/read`, `/read-all` · DELETE `/{id}` | |
| GET/POST/PUT/DELETE | `/api/recurring-expenses` | |
| GET | `/api/reports`, `/api/reports/{month}` | Saved monthly reports |
| GET | `/api/admin/audit?userId=` | Admin |
| POST | `/api/admin/jobs/recurring-expenses?date=` · `/api/admin/jobs/monthly-reports?month=` | Admin: run a job now |

### Try it
1. Start **Mailpit**: `D:\DevTools\Mailpit\mailpit.exe`, then open **http://localhost:8025** (all app emails land here).
2. Sign up in Swagger → a "Confirm your email" email appears in Mailpit. Copy the token from the link,
   call **POST /api/auth/verify-email** → `GET /api/users/me` shows `emailVerified: true`.
3. **POST /api/auth/forgot-password** → reset email → **POST /api/auth/reset-password**.
4. Create a small budget and exceed it → a notification in **GET /api/notifications** + one "Budget exceeded" email.
5. **POST /api/recurring-expenses** with `"startDate"` = today → the expense appears immediately.
6. As admin: **POST /api/admin/jobs/monthly-reports?month=2026-11** → summary email + **GET /api/reports**.
7. **GET /api/users/me/activity** → your logins, with IP and browser.

### Concepts

**Application events.** `ApplicationEventPublisher.publishEvent(new PasswordChanged(userId))`. The publisher doesn't know
who listens. Listeners (`@EventListener`, `@TransactionalEventListener`) react. Adding "also send an SMS" means adding
a listener, not editing the service (open/closed principle, loose coupling).

**`@TransactionalEventListener` (AFTER_COMMIT).** Runs only if the transaction commits: no "confirm your email" for a signup
that rolled back. `fallbackExecution = true` also runs it when there was no transaction. Since Spring 6.1, a transactional
listener that is also `@Transactional` must use `REQUIRES_NEW` (the original transaction is already over).

**`@Async`.** Runs the method on a background thread (Boot's task executor; virtual threads here). The HTTP response doesn't
wait for the SMTP server. Exceptions don't reach the caller, so they're logged. Like `@Transactional`, it works through a proxy
(self-invocation doesn't go async).

**`@Scheduled(cron = "...")`.** Spring cron has 6 fields: second minute hour day month weekday. `"-"` disables a job (the test profile).
With several app instances every instance runs the job, so you'd add a distributed lock (ShedLock).

**Idempotent jobs.** Running the monthly job twice must not email twice: check "already done?" and back it with a unique index
`(userId, month)` in MongoDB, catching `DuplicateKeyException` for the race. The recurring job is idempotent because it tracks `nextRunDate`.

**Catch-up and per-item transactions.** If the app was off for three days, the next run creates all missed occurrences.
Each recurring item is processed in its own `REQUIRES_NEW` transaction, so one broken item doesn't roll back the others.

**Computing dates from the start.** The n-th monthly occurrence is `start.plusMonths(n)`, not "previous + 1 month",
otherwise 31 Jan → 28 Feb → 28 Mar drifts. `FrequencyTest` checks this, plus leap days.

**Single-use tokens.** Random 256-bit value in the link, only its SHA-256 hash in the database, an expiry (24 h / 30 min),
`used_at` to stop reuse, and older open tokens are invalidated when a new one is requested.

**No user enumeration in "forgot password".** Same response and timing for known and unknown emails. The email is sent asynchronously.

**Verification policy (trade-off).** Unverified users can log in; the API exposes `emailVerified`. Stricter option: refuse login
until verified (`UserDetails.isEnabled()` → false). Friendlier signup vs. guaranteed-valid emails.

**MongoDB vs PostgreSQL in one app (polyglot persistence).** Relational data with constraints and joins (money!) stays in PostgreSQL.
Append-heavy, schema-flexible, auto-expiring data (notifications, audit events, nested report snapshots) fits MongoDB.
Note: there are no transactions spanning both databases.

**TTL indexes.** `@Indexed(expireAfter = "180d")` on a date field: MongoDB deletes old documents by itself. No cleanup job needed.

**`MongoRepository` vs `MongoTemplate`.** Repositories for typical queries (derived from method names); `MongoTemplate` for
lower-level operations like `updateMulti` ("mark all as read" in one command).

**HTML email safety.** Email clients ignore `<style>`, so styles are inline. Every user value is HTML-escaped (`HtmlUtils.htmlEscape`),
otherwise a name like `<a href=evil>` would be injected into the email. Always include a plain-text part too.

**Audit logging.** Who did what, when, from where (IP, user agent). It must never break the action, so failures are swallowed and logged.
`X-Forwarded-For` should only be trusted from your own reverse proxy.

**Testing async code.** `TestMailbox` replaces the real mail sender (Boot backs off when a `JavaMailSender` bean exists) and
captures messages. Awaitility (`await().atMost(10s).until(...)`) waits for background work instead of `Thread.sleep` guessing.

### Problems we hit in phase 6

| Symptom | Root cause | Fix |
|---|---|---|
| Login without `"rememberMe"` returned 400 | **Jackson 3** (Spring Boot 4) fails on a missing value for a primitive `boolean` by default | `Boolean rememberMe` + `rememberMeOrFalse()` |
| Test mailbox showed `MimeMultipart@…` instead of text | Skipping the real send meant `saveChanges()` never ran, so the Content-Type header still said text/plain | Check for `Multipart` content before checking the MIME type |
| Recurring test expected tomorrow, app created one today | Test date maths: 31 Aug + 3 months = 30 Nov (today) | Use the 1st of the month in the test |
| `application.yml` would have had `spring.data:` twice | YAML forbids duplicate keys (Spring Boot fails to start) | Merged `data.web` and `data.mongodb` under one `data:` |

### Interview questions

1. `@EventListener` vs `@TransactionalEventListener`: when does each run? What happens if the transaction rolls back?
2. How does `@Async` work, which thread runs the method, and what happens to exceptions?
3. Why send emails after commit and asynchronously?
4. Write a cron expression for "08:00 on the 1st of every month". What problem appears with several app instances?
5. What makes a scheduled job idempotent? How did we make the monthly report idempotent?
6. How would you design password reset securely? (token entropy, hashing, expiry, single use, no enumeration)
7. Why store notifications and audit logs in MongoDB instead of PostgreSQL? What do you lose?
8. What is a TTL index?
9. How do you test code that runs on background threads?
10. Why must you escape user input in HTML emails?

---

## Phase 7 – The website (HTML, CSS, JavaScript, Chart.js)

### What we built

| Area | Files | Purpose |
|---|---|---|
| Pages | `static/*.html` | login, signup, forgot/reset password, verify email, dashboard, expenses, income, budgets, savings, recurring, analysis, settings, admin |
| Styles | `static/css/app.css` | One stylesheet, CSS variables, automatic dark mode, responsive grid |
| API client | `static/js/api.js` | fetch wrapper: JSON, access token, automatic refresh, error objects |
| UI helpers | `static/js/ui.js` | Safe element builder `el()`, modal, toast, budget-alert popup, money/date formatting |
| Layout | `static/js/layout.js` | Header, navigation, notification bell, logout, "verify your email" banner |
| Page scripts | `static/js/pages/*.js` | One ES module per page |
| Backend | `SecurityConfig`, `V10__refresh_token_rotated_at.sql`, `RefreshTokenService` | Public static files, Content-Security-Policy, refresh grace period |
| Tests | `StaticPagesIntegrationTest` (14) + 2 new auth tests | Pages public, CSP present, no inline scripts, grace period |

### Try it
Run the app, open **http://localhost:8080** → sign up → add income, a budget and expenses on the dashboard.
Go over a budget to see the **"Expenditure exceeded!"** popup. Open **Analysis** for the charts and use the bell for notifications.

### How the browser stays logged in

```
 login  ->  access token (15 min) saved in sessionStorage   +   refresh token in HttpOnly cookie
 every API call: Authorization: Bearer <access token>
 token missing/expired (new tab, 15 min passed) -> POST /api/auth/refresh (browser sends cookie)
                                                -> new access token (and a new cookie)
 refresh fails (logged out / cookie expired)    -> go to /login.html?next=<this page>
```
- **sessionStorage** (not localStorage): per tab, gone when the tab closes; the access token is short-lived anyway.
- JavaScript can never read the refresh token (HttpOnly), so an XSS bug can't steal the long-lived credential.
- Several requests that notice an expired token share **one** refresh call (a single in-flight promise).

### Concepts

**Server-rendered vs. single-page vs. static multi-page.** We serve plain static files from `src/main/resources/static`
(Spring Boot does this automatically) and every page loads its data from the REST API. No build step, no Node.js.
The same API could later serve a React app or a mobile app.

**ES modules.** `<script type="module">` + `import { api } from '../api.js'`: real modules in the browser, deferred
by default, no bundler needed.

**XSS prevention in the frontend.** User data is only inserted with `textContent` (our `el()` helper), never `innerHTML`.
The test expense `Concert <b>tickets</b>` shows the tags as text.

**Content-Security-Policy (CSP).** A response header telling the browser where scripts, styles and connections may come from:
`script-src 'self' https://cdn.jsdelivr.net; style-src 'self'; connect-src 'self'; frame-ancestors 'none'…`.
Inline scripts, `onclick=""` attributes and `style=""` attributes are blocked, so even an injected `<script>` wouldn't run.
That's why the pages have no inline code, and why widths and colours are set via `element.style` in JS (allowed).
`frame-ancestors 'none'` also prevents clickjacking. Swagger UI is excluded because it needs different rules.

**Open-redirect protection.** After login we go to `?next=…` only if it's a same-site path (`/…`, not `//evil.com`).

**Refresh token reuse grace period.** With rotation, two tabs refreshing at the same moment would look like theft and log
the user out everywhere. A token replaced by rotation less than 10 s ago may be used again (it gets its own new token);
a token revoked by *logout* never gets a grace period. This is the "reuse interval" used by Auth0 and others.

**Dates in the browser.** `new Date().toISOString()` gives the **UTC** date, which is yesterday in India between 00:00 and 05:30.
`today()` builds the date from local fields instead. Money uses `Intl.NumberFormat('en-IN')` → 1,00,000.00.

**Referrer policy.** Reset and verification links contain tokens. `<meta name="referrer" content="no-referrer">` makes sure
the token isn't sent to other sites in the `Referer` header.

**Downloading a protected file.** A plain `<a href>` can't send the `Authorization` header, so the CSV export is fetched with
the token and handed to the browser as a temporary `blob:` URL.

**Accessibility basics.** Real `<label for>`, buttons (not clickable divs), `aria-label` on icon buttons, `role="alert"` on errors,
`aria-current` on the active nav link, Escape closes modals.

### Problems we hit in phase 7

None at runtime: all tests passed on the first run, and the browser check (signup → dashboard → popup → charts →
notifications → XSS test) showed no console errors. The main design issue (parallel refreshes vs. token rotation) was
handled up front with the grace period.

### Interview questions

1. Where should a browser app store access and refresh tokens, and why?
2. What is XSS? How do `textContent` and a Content-Security-Policy each help?
3. What does `frame-ancestors 'none'` protect against?
4. Why can rotation + reuse detection log users out when they open two tabs, and how do you fix it?
5. What is an open redirect, and how do you prevent it in a `?next=` parameter?
6. Why is `toISOString()` a bug for "today's date" in India?
7. How do you download a file from an API that needs an `Authorization` header?
8. Static multi-page app vs. SPA vs. server-side rendering: trade-offs?

---

## Phase 8 – Final polish: CSV export, admin statistics, rate limiting, README

### What we built

| Area | Files | Purpose |
|---|---|---|
| CSV export | `common/CsvWriter`, `expense/ExpenseExportService`, `GET /api/expenses/export.csv` | Same filters as the list, Excel-friendly, safe against CSV injection |
| Admin statistics | `admin/AdminStatsController`, `GET /api/admin/stats` | Users, verified, new signups, expense volume (counts only) |
| Rate limiting | `security/RateLimitFilter` | Per-IP sliding window on login/signup/forgot/reset/verify → 429 + Retry-After |
| Docs | `README.md` | Features, stack, architecture, setup, API overview, configuration, troubleshooting |
| Tests | `CsvWriterTest`, `CsvExportIntegrationTest`, `AdminStatsIntegrationTest`, `RateLimitFilterTest`, `RateLimitIntegrationTest` | 16 new tests (154 total) |

### Concepts

**CSV / formula injection.** If a cell starts with `=`, `+`, `-` or `@`, Excel treats it as a formula. A description like
`=HYPERLINK("http://evil","Click")` in an export could trick the person opening it. Prefixing such text with `'` makes it plain text.
Also: quote fields containing commas/quotes/newlines and double the quotes (RFC 4180); add a UTF-8 BOM so Excel reads non-ASCII text correctly.

**`Content-Disposition: attachment; filename="expenses.csv"`.** Tells the browser to download instead of displaying.

**Bounded exports.** At most 10,000 rows per export, so one request can't load unlimited data into memory.
For huge exports you'd stream rows (a JPA `Stream` + `StreamingResponseBody`) or generate the file in a background job.

**Rate limiting.** A sliding-window log per (endpoint, IP): keep the request times of the last window; reject when full.
Answer **429 Too Many Requests** with **Retry-After**. In-memory works for one instance. Several instances need a shared store (Redis + Bucket4j)
or limits at the API gateway / reverse proxy. Related ideas: token bucket, fixed window (simpler, but bursty at window edges).
A servlet `Filter` running before Spring Security rejects abusive traffic cheaply.

**Separate test context for a feature switch.** Rate limiting is off in the test profile. `@TestPropertySource(properties = "app.rate-limit.enabled=true")`
gives that one test class its own Spring context, a trade-off between startup time and isolation.

**Unit-testing time-based logic.** `tryAcquire(rule, ip, nowMillis)` takes the time as a parameter, so tests pass explicit timestamps instead of sleeping.

**Derived count queries.** `countByEnabledTrue()`, `countByCreatedAtAfter(Instant)`: Spring Data writes the SQL from the method name.

### Problems we hit in phase 8

| Symptom | Root cause | Fix |
|---|---|---|
| `@CsvSource` test errored on `'=1+1` | `'` is JUnit's default quote character in `@CsvSource` | `quoteCharacter = '"'` |
| Admin stats test expected 2 new users, got 3 | The test admin itself was created recently (within 30 days) | Assert a range instead of an exact number |

### Interview questions

1. What is CSV injection and how do you prevent it?
2. How would you export a million rows without running out of memory?
3. Explain token bucket vs. sliding window rate limiting. How do you rate-limit across several servers?
4. What should a 429 response include?
5. How do you unit-test code that depends on the current time?

---

## Whole-project interview guide

### The 60-second pitch
"I built a personal finance web app with **Spring Boot 4 and Java 21**. Users record income and expenses, set weekly, monthly or custom
budgets, and get an **'Expenditure exceeded!'** popup, a notification and an email when they overspend. There are savings goals,
recurring expenses that are added automatically, and an analysis section with charts and a monthly report emailed on the 1st.
Security uses **JWT access tokens with rotating refresh tokens in HttpOnly cookies** ('remember me'), roles, lockout and rate limiting.
Money and core data live in **PostgreSQL** with Flyway migrations; notifications, the audit log and report snapshots in **MongoDB**.
Emails go out asynchronously after the transaction commits. It has **154 automated tests** and a plain HTML/JS frontend with Chart.js."

### Walk through one request (whiteboard question)
`POST /api/expenses` →
1. `RateLimitFilter` (not limited for this path) → Spring Security: `BearerTokenAuthenticationFilter` validates the JWT (signature, expiry, issuer) → `ROLE_USER`
2. `DispatcherServlet` → `ExpenseController.create(@CurrentUserId, @Valid ExpenseRequest)`: Bean Validation, 400 with field errors if invalid
3. `ExpenseService.create` (`@Transactional`, `@CacheEvict`): category ownership check, save via JPA
4. `BudgetService.alertsFor`: SUM query in the same transaction (auto-flush includes the new row) → WARNING / EXCEEDED
5. `BudgetAlertsRaised` event published → **after commit**, `@Async`: notification in MongoDB (deduplicated) + email
6. Response `201 {expense, alerts}` → the frontend shows the popup

### Design decisions you can defend
| Decision | Why | Alternative |
|---|---|---|
| JWT + refresh-token rotation | Stateless API, short-lived access tokens, revocable sessions, theft detection | Server sessions (simpler, stateful) |
| Refresh token in HttpOnly SameSite=Strict cookie | Not readable by JS (XSS), not sent cross-site (CSRF) | localStorage (XSS-exposed) |
| PostgreSQL + Flyway | Money needs constraints, transactions, joins; reviewable schema history | `ddl-auto=update` (unsafe) |
| MongoDB for notifications/audit/reports | Append-heavy, flexible, nested, auto-expiring (TTL) | A PostgreSQL table / JSONB column |
| BigDecimal + NUMERIC(12,2) | Exact money arithmetic | double (rounding errors) |
| Events + @TransactionalEventListener + @Async | No email for rolled-back data; fast responses; loose coupling | Calling MailService directly |
| Feature-based packages | Everything about budgets in one place | Layer packages (controller/, service/…) |
| Plain HTML/JS frontend | No build tooling; focus on the API; CSP-friendly | React/Angular SPA |

### Top 25 questions, and where the answer is
| # | Question | Phase |
|---|---|---|
| 1 | What does Spring Boot auto-configuration do? | 1 |
| 2 | Profiles and externalised configuration: how do you keep secrets out of code? | 1 |
| 3 | Flyway vs `ddl-auto`? | 1 |
| 4 | How does `@RestControllerAdvice` give consistent errors? | 1 |
| 5 | How does Spring AOP work, and what is the self-invocation problem? | 1, 5 |
| 6 | Authentication vs authorization; 401 vs 403 | 2 |
| 7 | JWT structure; where to store tokens in a browser | 2, 7 |
| 8 | Refresh token rotation, reuse detection and the grace period | 2, 7 |
| 9 | BCrypt vs SHA-256 | 2 |
| 10 | CSRF and XSS: what protects this app from each? | 2, 7 |
| 11 | `@Transactional`: propagation, rollback rules, `noRollbackFor` | 2, 6 |
| 12 | IDOR and ownership checks | 3 |
| 13 | N+1 problem and `@EntityGraph` | 3 |
| 14 | JPA Specifications / dynamic queries | 3 |
| 15 | Pagination and sorting safely | 3 |
| 16 | Why BigDecimal for money? `equals` vs `compareTo` | 3, 4 |
| 17 | Modelling weekly/monthly/custom periods with `java.time` | 4 |
| 18 | Aggregations in SQL vs Java; DTO projections | 5 |
| 19 | Caching with `@Cacheable` / `@CacheEvict`; cache invalidation | 5 |
| 20 | Application events, `@TransactionalEventListener`, `@Async` | 6 |
| 21 | Scheduled jobs: cron, idempotency, multiple instances | 6 |
| 22 | Designing a secure password reset | 6 |
| 23 | SQL vs NoSQL in one system (polyglot persistence) | 6 |
| 24 | Content-Security-Policy, CSV injection, rate limiting | 7, 8 |
| 25 | Unit vs slice vs integration tests; testing async code without Docker | 2, 5, 6 |
