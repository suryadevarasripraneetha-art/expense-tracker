# Expense Tracker – Personal Finance API + Web App

A full-stack personal finance application built with **Java 21 and Spring Boot 4**: track income and expenses,
set weekly/monthly/custom budgets that warn you (**"Expenditure exceeded!"**) when you overspend, save towards goals,
and get weekly/monthly analysis with charts, plus a monthly summary email.

Built step by step as a learning project. See **[docs/LEARNING-NOTES.md](docs/LEARNING-NOTES.md)** for every concept,
the problems hit along the way, and interview questions per phase.

---

## Features

| Area | What you can do |
|---|---|
| **Accounts** | Sign up, log in with **remember me** (30 days), log out / log out everywhere, email verification, forgot & reset password, change password, activity log |
| **Security** | JWT access tokens (15 min) + rotating refresh tokens in HttpOnly cookies, BCrypt, account lockout after 5 failed logins, USER/ADMIN roles, rate limiting, Content-Security-Policy |
| **Money** | Income, expenses with categories (10 defaults + your own), filters, paging, CSV export, recurring expenses (rent, subscriptions) added automatically |
| **Budgets** | Weekly / monthly / custom-date limits per category or overall; warning at a threshold (default 80%) and an **"Expenditure exceeded!"** popup, notification and email |
| **Savings** | Goals with deposits/withdrawals, progress and "save X per month to reach it by the target date" |
| **Analysis** | Totals, savings rate, average daily spend, spending by category, trends by day/week/month, comparison with the previous period, monthly report with highlights |
| **Automation** | Daily recurring-expense job, monthly report email on the 1st, in-app notifications |
| **Admin** | User list, enable/disable accounts, audit log, app statistics, run jobs on demand |
| **Web app** | Dashboard, charts (Chart.js), notification bell, dark mode, works on phones |

## Tech stack

| Layer | Technology |
|---|---|
| Language / framework | Java 21 (virtual threads), Spring Boot 4.2, Spring Framework 7 |
| Web & API | Spring Web MVC, Bean Validation, Problem Details (RFC 9457), springdoc-openapi (Swagger UI) |
| Security | Spring Security 7, OAuth2 Resource Server (JWT, HS256), BCrypt |
| Relational data | PostgreSQL 16, Spring Data JPA / Hibernate 7, Flyway migrations |
| Document data | MongoDB 8 (notifications, audit log, saved reports), Spring Data MongoDB |
| Async & jobs | Spring events, `@TransactionalEventListener`, `@Async`, `@Scheduled` |
| Email | Spring Mail (JavaMail) → **Mailpit** locally |
| Caching | Spring Cache abstraction |
| Frontend | Plain HTML, CSS, ES modules, Chart.js – served by Spring Boot, no build step |
| Tests | JUnit 6, AssertJ, Mockito, MockMvcTester, `@DataJpaTest`, Awaitility – **154 tests**, no Docker |

## Architecture

```
 Browser (HTML/JS, Chart.js) ──HTTPS/JSON──►  Spring Boot app
                                             │
   Security filters: rate limit → JWT check → URL rules (USER / ADMIN)
                                             │
   Controllers  →  Services  →  Repositories ─┬─► PostgreSQL  (users, income, expenses, budgets, goals, tokens)
        │              │                       └─► MongoDB     (notifications, audit log, monthly reports)
        │              └─ events ─► (after commit, @Async) ─► emails (Mailpit) + notifications
        └─ Scheduled jobs: recurring expenses (daily 00:05), monthly report (1st, 08:00)
```

Code is organised **by feature** (`auth`, `user`, `category`, `income`, `expense`, `budget`, `savings`, `analysis`,
`recurring`, `notification`, `audit`, `report`, `mail`, `admin`) plus `config`, `security` and `common`.

## Running it locally (no Docker)

### Prerequisites
- JDK 21, Maven 3.9 (the Maven Wrapper `mvnw` also works)
- PostgreSQL 16 and MongoDB running locally (default ports 5432 / 27017)
- Optional: **Mailpit** (`mailpit.exe`) to see emails at http://localhost:8025

### First-time setup
1. Copy `.env.example` to `.env` and fill in values:
   - `DB_PASSWORD`: a password for the app's own database user
   - `JWT_SECRET`: a random 32-byte Base64 key. In PowerShell:
     `$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)`
   - `ADMIN_EMAIL` / `ADMIN_PASSWORD`: the first admin account, created automatically on startup
2. Create the database user and databases (you'll be asked for the `postgres` password):
   ```powershell
   powershell -ExecutionPolicy Bypass -File db\setup-db.ps1
   ```
3. Run the app. Flyway creates all tables on the first start:
   ```powershell
   mvn spring-boot:run
   ```

### Open
| URL | What |
|---|---|
| http://localhost:8080 | The web app |
| http://localhost:8080/swagger-ui.html | Interactive API documentation |
| http://localhost:8080/actuator/health | Health of the app, PostgreSQL and MongoDB |
| http://localhost:8025 | Mailpit inbox (all emails the app sends) |

### Tests
```powershell
mvn test
```
Tests use separate `expense_tracker_test` databases on the same local servers, and an in-memory mail sender.

## API overview

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/signup · login · refresh · logout · logout-all · verify-email · resend-verification · forgot-password · reset-password` |
| My account | `GET/PUT /api/users/me`, `PUT /api/users/me/password`, `PUT /api/users/me/preferences`, `GET /api/users/me/activity` |
| Categories | `GET/POST /api/categories`, `PUT/DELETE /api/categories/{id}` |
| Income | `GET/POST /api/incomes`, `GET/PUT/DELETE /api/incomes/{id}` |
| Expenses | `GET/POST /api/expenses` (filters + paging), `GET/PUT/DELETE /api/expenses/{id}`, `GET /api/expenses/export.csv` |
| Budgets | `GET/POST /api/budgets`, `GET /api/budgets/status`, `GET/PUT/DELETE /api/budgets/{id}` |
| Savings | `GET/POST /api/savings-goals`, `GET/PUT/DELETE /api/savings-goals/{id}`, `POST /api/savings-goals/{id}/contributions` |
| Recurring | `GET/POST /api/recurring-expenses`, `GET/PUT/DELETE /api/recurring-expenses/{id}` |
| Analysis | `GET /api/analysis/summary · by-category · trend · monthly-report` |
| Reports | `GET /api/reports`, `GET /api/reports/{month}` |
| Notifications | `GET /api/notifications`, `GET /unread-count`, `POST /{id}/read`, `POST /read-all`, `DELETE /{id}` |
| Admin | `GET /api/admin/users`, `PATCH /api/admin/users/{id}/status`, `GET /api/admin/audit`, `GET /api/admin/stats`, `POST /api/admin/jobs/*` |

Full details, with request/response examples, in Swagger UI.

## Configuration

Settings live in `src/main/resources/application.yml` (profiles: `dev` by default, `test` for tests).
Secrets come from environment variables or the git-ignored `.env` file.

| Setting | Default | Meaning |
|---|---|---|
| `app.security.jwt.access-token-ttl` | 15m | Access token lifetime |
| `app.security.refresh-token.remember-me-ttl` / `session-ttl` | 30d / 12h | Stay logged in with / without "remember me" |
| `app.security.lockout.max-attempts` / `duration` | 5 / 15m | Account lockout |
| `app.rate-limit.enabled` | true | Per-IP limits on login, signup, forgot/reset password |
| `app.tokens.verify-email-ttl` / `reset-password-ttl` | 24h / 30m | Email link lifetimes |
| `app.jobs.recurring-expenses-cron` / `monthly-report-cron` | 00:05 daily / 08:00 on the 1st | `"-"` disables a job |
| `app.mail.link-base-url` | http://localhost:8080 | Base URL for links in emails |

## Troubleshooting (things we actually hit)

| Problem | Fix |
|---|---|
| Maven: `PKIX path validation failed` | The PC clock was wrong. Sync Windows time. |
| `permission denied for schema public` | The database was owned by `postgres`. Re-run `db\setup-db.ps1` (it fixes ownership). |
| IntelliJ "release version 5 not supported" | IntelliJ CE 2025.2 can't import with Maven Wrapper 3.10. Set Maven home to a local Maven 3.9. |
| IntelliJ "Cannot resolve method getX" | Install the Lombok plugin. |
| IntelliJ "Start Failed … DirectoryLock" | A stale `.port` socket file (this Windows build). Use `D:\DevTools\IntelliJ-launcher\Start-IntelliJ.ps1`. |
| Health shows DOWN for mail | Mail health is disabled on purpose. Start Mailpit to actually receive emails. |

## Possible next steps
Deploy behind HTTPS (cookie `secure=true` in production), Redis for cache and rate limits across instances,
ShedLock for scheduled jobs on multiple instances, multi-currency support, bank-statement CSV import,
a React or mobile client on the same API, and CI (GitHub Actions) running the tests.
