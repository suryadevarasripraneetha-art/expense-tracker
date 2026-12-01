# The Complete Guide, Explained Simply

This guide explains the whole Expense Tracker project from the very beginning to the very end, as if you were learning it for the first time. Every chapter answers three questions: **what did we build**, **why did we build it that way**, and **how does it work**, with everyday examples. At the end you'll find a step-by-step manual for using the app, a glossary of every word, and a short interview guide.

Look out for these boxes:

> 🧒 **Simple picture:** an everyday comparison that makes the idea easy to see.

> 🌍 **Real life:** where you meet the same idea outside programming.

> 🛠️ **Try it:** something you can do yourself on your computer.

> ⚠️ **Watch out:** a mistake that's easy to make (we made some of them!).

## Part 1 – The big picture

### What is this app?

Expense Tracker is a website that helps one person look after their money. You tell it:

- how much money **comes in** (your salary, freelance work, gifts),
- how much money **goes out** and on what (rent, food, travel…),
- how much you **want** to spend at most (a budget),
- what you are **saving** for (a new laptop, an emergency fund).

In return it tells you where your money goes, warns you **before** you overspend, shouts **"Expenditure exceeded!"** when you do, draws charts, and emails you a summary every month.

### A day in the life of Riya

Let's follow an imaginary user called Riya through one month.

1. **1st of the month:** Riya's salary of 60,000 arrives. She records it as *income*.
2. Her **rent of 15,000** is added automatically, because she set it up once as a *recurring expense*.
3. She sets a **food budget of 5,000** for the month.
4. During the month she adds expenses: groceries 4,300 … the app shows a **yellow warning: "you've used 86%"**.
5. She has a dinner out for 900. The total for food is now 5,200: a **red popup: "Expenditure exceeded!"** appears, she gets a notification, and an email.
6. She puts 5,000 into her **"Emergency fund"** savings goal; the app says she needs about 5,357 per month to reach it by December next year.
7. **1st of next month:** she receives an email: *"Your November summary: you saved 39,500, which is 65.8% of your income. Biggest spending: Rent."*

Everything in this guide exists to make those seven moments work, safely and reliably.

### The app as a restaurant

> 🧒 **Simple picture:** Think of the app as a restaurant.
> - **You (the customer)** sit at a table: that's your **web browser**.
> - **The menu and the waiter** are the **web pages** (HTML, CSS, JavaScript). They show you options and carry your order to the kitchen.
> - **The kitchen window** where orders are passed in is the **API** (addresses like `/api/expenses`).
> - **The kitchen** is the **Spring Boot application** written in Java. It does the real work.
> - **The pantry with labelled shelves** is **PostgreSQL**, the main database where money records are kept.
> - **A box of sticky notes** is **MongoDB**, where we keep notifications and the activity diary.
> - **The doorman checking wristbands** is **Spring Security**: no wristband, no entry.
> - **The postman** is the **mail service**, and **Mailpit** is a pretend post office that catches every letter so we can read it while testing.

When Riya clicks "Add expense", this is the whole trip:

```
 Browser (Riya)                 Spring Boot app (kitchen)                    Storage
 ──────────────                 ─────────────────────────                    ───────
 fills the form  ──order──►  doorman checks the wristband (security)
                             waiter checks the order is valid (validation)
                             chef does the work (service)          ──save──►  PostgreSQL
                             checks the food budget                ──sum───►  PostgreSQL
                 ◄─reply──   "saved! and by the way: budget exceeded"
 popup appears               later, in the background: notification ────────► MongoDB
                                                       email ───────────────► Mailpit
```

### What we built, phase by phase

We built the project in **8 phases**, like building a house: foundation first, then walls, then rooms, then furniture.

| Phase | Name | In one sentence |
|---|---|---|
| 1 | Foundation | Settings, databases, error handling and the project skeleton |
| 2 | Login & security | Sign up, log in, remember me, roles, lockout |
| 3 | Money records | Income, categories and expenses with search filters |
| 4 | Budgets | Spending limits and the "Expenditure exceeded!" alert |
| 5 | Savings & analysis | Savings goals, reports, charts data, monthly report |
| 6 | Emails & automation | Emails, notifications, activity log, recurring expenses, monthly email |
| 7 | The website | All the pages, the popup, the charts |
| 8 | Polish | CSV download, admin statistics, rate limiting, README |

## Part 2 – The tools we used

Every craftsperson has a toolbox. Here's ours, and why each tool is in it.

### Java and the JDK

**Java** is the programming language we wrote the server in. The **JDK (Java Development Kit)** is the set of programs that turn Java code into something the computer can run, and run it. We used **Java 21**, a "long-term support" version, which means it gets security fixes for many years.

> 🧒 **Simple picture:** Java is the language (like English). The JDK is the dictionary, the grammar teacher and the printing press all in one: it checks your writing and turns it into a finished book.

### Spring Boot

**Spring Boot** is a framework: a huge collection of ready-made, well-tested parts for building server applications in Java. Instead of writing a web server, database connections and security from scratch, we plug in Spring's parts and write only what is special about *our* app.

> 🌍 **Real life:** Building a car from raw metal vs. buying an engine, wheels and seats from trusted suppliers and assembling them. Spring Boot gives us the engine and wheels; we design the car.

Spring Boot's best trick is **auto-configuration**: it looks at which libraries you added and sets them up automatically. Add the PostgreSQL driver and a database address, and Spring Boot creates a ready-to-use connection pool for you.

### Maven

**Maven** is the project's shopping list and delivery service. The file `pom.xml` lists every library we need (Spring Web, Security, JPA…). Maven downloads them from the internet, compiles our code, and runs the tests.

> 🧒 **Simple picture:** You write "eggs, flour, sugar" on a list; Maven drives to the shop, buys exactly the right brands and versions, and bakes the cake (compiles) and tastes it (runs tests).

### IntelliJ IDEA

**IntelliJ** is the workshop where you read and write code. It colours the code, warns about mistakes as you type, runs the app with one click and has a built-in debugger to pause the program and look inside.

### Git

**Git** keeps a history of the project. Every **commit** is a saved snapshot with a message explaining what changed and why. **Branches** let you work on something new without disturbing the working version.

> 🌍 **Real life:** Save points in a video game. If something goes wrong, you can go back to any earlier save. Branches are like trying a risky level on a copy of your save file.

### PostgreSQL

**PostgreSQL** is a relational database: data lives in **tables** with **rows** and **columns**, and the database enforces **rules** ("an amount must be greater than 0", "an email can only be used once").

> 🧒 **Simple picture:** A very strict accountant's ledger. Every page has fixed columns, every entry must follow the rules, and the accountant refuses anything that doesn't.

### MongoDB

**MongoDB** is a document database: instead of rows in strict tables, it stores **documents** (like JSON objects) that can be nested and can differ from each other. We used it for notifications, the activity log and saved monthly reports.

> 🧒 **Simple picture:** A box of index cards or sticky notes. Each card can have a slightly different layout, and old cards can be thrown away automatically.

### Mailpit

**Mailpit** is a fake email server for development. The app sends real emails to it, but Mailpit never delivers them to anyone; it just shows them on a web page at http://localhost:8025. So we can test emails without spamming real inboxes.

### Swagger UI

**Swagger UI** is an automatic, interactive menu of our API at http://localhost:8080/swagger-ui.html. It lists every address, what to send, what comes back, and has a **"Try it out"** button to call the API from the browser.

### Chart.js

**Chart.js** is a small JavaScript library that draws the pie charts, bar charts and line charts on the Analysis page.

### No Docker

Many tutorials use **Docker** to run databases in containers. Your computer didn't have room for Docker, so we installed PostgreSQL, MongoDB and Mailpit directly on Windows, and wrote the tests to use real local databases instead of Docker containers (Spring Boot's default project used "Testcontainers", which needs Docker, so we removed it).

## Part 3 – Getting the computer ready (and the problems we solved)

Real projects always start with surprises. These were ours, and each one teaches something.

### Problem 1: the clock was 12 hours wrong

Maven refused to download libraries with the error *"PKIX path validation failed: validity check failed"*.

**Why:** websites prove who they are with a **certificate**, like an ID card with a "valid from" and "valid until" date. The download server had just received a new certificate, valid from 28 November. Your computer's clock said it was still 27 November (the Windows Time service was switched off), so Java thought the certificate was not valid **yet**.

**Fix:** we switched the Windows Time service back on and synchronised the clock with an internet time server.

> 🌍 **Real life:** A bus pass that starts on Monday. If the driver's calendar wrongly says it's Sunday, your perfectly good pass is refused.

**Lesson:** security features (certificates, login tokens that expire, scheduled jobs) all depend on a correct clock.

### Problem 2: the database password and ownership

We created a dedicated database user called **`expense_app`** and two databases: **`expense_tracker`** (your data) and **`expense_tracker_test`** (for automated tests). The app never uses the all-powerful `postgres` account.

> 🌍 **Real life:** A hotel gives the cleaning staff a key that opens guest rooms, not the safe or the manager's office. If the key is lost, the damage is limited. This is called the **principle of least privilege**.

Two hiccups: the saved `postgres` password was out of date (we reset it safely, switching password protection off for a few seconds and straight back on), and the `expense_tracker` database already existed but belonged to `postgres`, so our app couldn't create tables in it (we gave ownership to `expense_app`).

### Problem 3: secrets in a `.env` file

Passwords and secret keys must **never** be written in the code, because code gets shared (for example on GitHub). We keep them in a file called **`.env`** that Git is told to ignore, and the app reads them at startup. The file `.env.example` shows which settings exist, without real values.

> 🧒 **Simple picture:** The recipe book (code) is shared with everyone; the key to the safe (passwords) stays in your pocket.

### Problem 4: IntelliJ wouldn't start or understand the project

1. **"Start Failed"** every time: IntelliJ leaves a small "I'm running" file (`.port`) behind when it closes, and on this Windows version that file can't be deleted. We wrote a small **launcher** (the "IntelliJ (Expense Tracker)" desktop shortcut) that moves IntelliJ's cache files around that stuck file before starting.
2. **"release version 5 not supported":** the free IntelliJ version couldn't read the project with the newest Maven Wrapper, so it guessed "Java 5" and found no libraries. We told IntelliJ to use your installed Maven 3.9.16.
3. **"Cannot resolve method getFullName":** the Lombok plugin (which teaches IntelliJ about automatically generated getters) wasn't included, so we installed it.

**Lesson:** tools have bugs and quirks too. Reading error messages carefully, checking logs, and changing one thing at a time is how professionals debug.

## Part 4 – How a web app talks: the basics

Before the phases, a few ideas used everywhere.

### Requests and responses

The browser and the server talk in **requests** and **responses**, using a language called **HTTP**. A request has an **address** (URL), a **method** (what you want to do), sometimes a **body** (the data), and **headers** (extra information, like your login wristband).

### The four main methods

| Method | Meaning | Restaurant version | Example |
|---|---|---|---|
| **GET** | Read something | "Show me the menu" | `GET /api/expenses` |
| **POST** | Create something new | "Here's a new order" | `POST /api/expenses` |
| **PUT** | Replace / update | "Change my order to this" | `PUT /api/expenses/7` |
| **DELETE** | Remove | "Cancel that order" | `DELETE /api/expenses/7` |

### Status codes: the server's short answers

Every response comes with a 3-digit number. We use these:

| Code | Name | Meaning in plain words | When our app uses it |
|---|---|---|---|
| 200 | OK | "Here you go." | Reading data |
| 201 | Created | "Done, it's created." | New expense saved |
| 204 | No Content | "Done, nothing to show." | After deleting |
| 400 | Bad Request | "Your form has a mistake." | Negative amount, weak password |
| 401 | Unauthorized | "Who are you? Please log in." | No or expired login token |
| 403 | Forbidden | "I know who you are, but you're not allowed." | A normal user opening admin pages |
| 404 | Not Found | "That doesn't exist (for you)." | Someone else's expense |
| 409 | Conflict | "That clashes with something that exists." | Email already registered |
| 423 | Locked | "Your account is locked for a while." | After 5 wrong passwords |
| 429 | Too Many Requests | "Slow down!" | More than 10 logins a minute |
| 500 | Server Error | "Sorry, our fault." | A bug in the server |

> 🧒 **Simple picture:** 4xx codes mean *"the customer made a mistake"*, 5xx codes mean *"the kitchen made a mistake"*.

### JSON

Data travels as **JSON**, a simple text format that both humans and computers can read:

```
{
  "amount": 450.00,
  "categoryId": 1,
  "spentOn": "2026-11-05",
  "description": "Groceries"
}
```

### Layers inside the server

Our Java code is organised in layers, each with one job:

| Layer | Job | Restaurant role |
|---|---|---|
| **Controller** | Receives the HTTP request, checks the form, sends the reply | Waiter |
| **Service** | The business rules ("is the budget exceeded?") | Chef |
| **Repository** | Reads and writes the database | Pantry keeper |
| **Entity** | A Java class that matches a database table | A labelled shelf |
| **DTO** | The exact shape of data sent in or out | The order slip / the receipt |

> 🌍 **Real life:** A waiter never cooks and a chef never takes orders. Keeping jobs separate makes each part easier to understand, test and change.

We also grouped code **by feature** (`expense`, `budget`, `savings`…) instead of by layer, so everything about budgets lives in one folder.

## Part 5 – Phase 1: The foundation

### What we built
The empty skeleton every later feature stands on: settings files, the database connection, a standard "error answer", a stopwatch for slow code, the Swagger page, and the first tests. No money features yet.

### Settings and profiles
All settings live in `application.yml`. **Profiles** are different modes of the same app: `dev` (when you run it, with detailed logs) and `test` (when automated tests run, using the separate test database).

> 🌍 **Real life:** A phone has "normal", "silent" and "flight" modes. Same phone, different settings for different situations.

### Flyway: building instructions for the database
We never create tables by hand. Each change to the database is a numbered SQL file: `V1__create_users.sql`, `V2__create_refresh_tokens.sql`, … up to `V10`. When the app starts, **Flyway** runs every file it hasn't run yet, in order, and writes down which ones it has done in a table called `flyway_schema_history`.

> 🧒 **Simple picture:** LEGO instructions with numbered steps. Anyone following steps 1 to 10 builds exactly the same model, and you never go back and change step 3 once someone has built it: you add step 11 instead.

Hibernate (the tool that maps Java classes to tables) is set to **validate** only: it checks that our classes match the tables, but never changes them by itself.

### BaseEntity: what every row has
Every table gets the same four columns from one shared class: `id` (row number), `created_at`, `updated_at` (filled automatically), and `version`.

The `version` column prevents a sneaky problem called a **lost update**:

> 🌍 **Real life:** You and your sister both open the same shopping list on two phones. You add "milk" and save. She, still looking at the old list, adds "bread" and saves, wiping out your milk. With a version number, her save is refused ("someone changed this, please reload") instead of silently losing your change. This is **optimistic locking**.

### One complaints desk for all errors
Errors can happen anywhere (wrong input, missing record, a bug). Instead of every part of the code inventing its own error format, one class, `GlobalExceptionHandler`, catches them all and answers in one standard format called **Problem Details**:

```
{ "status": 404, "title": "Not Found", "detail": "Expense with id 9 not found" }
```

It never shows internal details (like stack traces) to users, but logs them for us.

> 🧒 **Simple picture:** A shop with one complaints desk. Whatever went wrong, you get a polite, clear answer in the same format, and the staff note the details privately.

### AOP: a stopwatch around methods
We created an annotation `@LogExecutionTime`. Put it on any method and its running time is logged, without changing the method. Spring does this by wrapping the object in a **proxy**: a middle-man that starts a timer, calls the real method, and stops the timer.

> 🌍 **Real life:** A personal assistant who notes the time you enter and leave every meeting. You don't do anything differently; the assistant stands at the door.

This "proxy" trick is how many famous Spring features work: `@Transactional`, `@Cacheable`, `@Async` and `@PreAuthorize` all work like this. (One catch: if a method calls another method **in the same class**, it doesn't go through the door, so the assistant doesn't notice. This is called **self-invocation**, and we designed around it twice.)

### Records
Many small data classes are Java **records**, e.g. `record InfoResponse(String app, String status, Instant serverTime)`: one line gives you a class with a constructor, getters, `equals` and `toString`. Perfect for data that is sent and received.

### Tests from day one
We wrote two kinds of tests immediately: a **unit test** (one class alone, very fast) and an **integration test** (the whole app started with the test database).

> 🛠️ **Try it:** Open http://localhost:8080/actuator/health while the app runs: it shows whether PostgreSQL and MongoDB are UP.

## Part 6 – Phase 2: Login, remember me and security

This is the most important and most difficult phase. Let's go slowly.

### Passwords are never stored
When you sign up, we don't save your password. We save a **hash** made by **BCrypt**.

> 🧒 **Simple picture:** A hash is like a smoothie. You can make a smoothie from fruit, but you can't turn a smoothie back into the exact fruit. To check a password, we blend the typed password the same way and compare the smoothies.

BCrypt is **deliberately slow** and adds a random **salt** (a pinch of a random ingredient) to every password, so two people with the same password get different hashes, and guessing millions of passwords takes far too long.

The password rule (8–72 characters, at least one letter and one number) is checked by a **custom validation annotation** we wrote, `@StrongPassword`. Why 72? BCrypt only looks at the first 72 bytes.

### Logging in: the theme-park wristband (JWT)
After you log in, the server gives you an **access token**, a **JWT** (JSON Web Token). Every later request shows it in a header: `Authorization: Bearer <token>`.

> 🌍 **Real life:** A theme park checks your ticket once at the entrance and gives you a wristband. Ride attendants just look at the wristband; they don't call the ticket office every time. The wristband is printed with a special seal so nobody can fake one, and it's only valid for today.

A JWT has three parts: `header.payload.signature`. The **payload** says who you are (your user id, email, role) and when it expires. The **signature** is made with a secret key that only the server knows. If anyone changes even one letter (say, `"role":"USER"` to `"role":"ADMIN"`), the signature no longer matches and the token is rejected.

> ⚠️ **Watch out:** The payload is only *encoded*, not *encrypted*: anyone can read it (try pasting a token into jwt.io). Never put secrets in a JWT.

Our access tokens live only **15 minutes**. Short life = small damage if one is stolen.

### Staying logged in: the refresh token and "Remember me"
Logging in every 15 minutes would be annoying. So at login you also get a **refresh token**, kept in a special **cookie**. When the access token expires, the website quietly asks `/api/auth/refresh` for a new one, and the browser sends the cookie automatically.

- **Remember me ticked:** the cookie lasts **30 days**, even if you close the browser.
- **Not ticked:** it's a "session cookie" that disappears when the browser closes.

The cookie has protective settings:

| Setting | What it does | Why |
|---|---|---|
| **HttpOnly** | JavaScript can't read the cookie | A malicious script can't steal it |
| **Secure** | Only sent over HTTPS (turned off for local testing) | Can't be read on the network |
| **SameSite=Strict** | Not sent when another website triggers the request | Blocks "CSRF" tricks |
| **Path=/api/auth** | Only sent to the login-related addresses | Less exposure |

In the database we store only a **hash** of each refresh token, so even a stolen copy of the database is useless.

### Rotation and theft detection
Every time a refresh token is used, it's **replaced** by a new one (rotation). If an **old, already-replaced** token is ever used again, that's suspicious: either you or a thief has an old copy. The app then **logs that user out everywhere**.

> 🌍 **Real life:** A hotel issues a new room key card every morning and deactivates yesterday's. If yesterday's card is used at the door, security knows something is wrong and changes all the locks.

(In phase 7 we added a 10-second "grace period" so that two browser tabs refreshing at the same moment don't trigger this by accident.)

### Lockout: the ATM that keeps your card
After **5 wrong passwords**, the account is locked for **15 minutes**, even if the 6th password is right. This stops attackers from guessing passwords. We built it with **Spring events**: Spring Security announces "login failed" or "login succeeded", and our `LoginAttemptService` listens and counts.

### Roles: USER and ADMIN
Everyone is a **USER**; the first account from your `.env` file is an **ADMIN** (created automatically at startup). Admin pages are protected twice: by a URL rule (`/api/admin/**` needs ADMIN) **and** by `@PreAuthorize("hasRole('ADMIN')")` on the code. This is **defense in depth**: if one lock fails, the other still holds.

> 🧒 **Simple picture:** **401** is *"Who are you? Show me your wristband."* **403** is *"I see your wristband, but this area is staff only."*

### Two famous attacks, simply
- **XSS (Cross-Site Scripting):** someone sneaks a script into a page (for example, an expense named `<script>…`). If it ran, it could steal things the page can read. Defences: never insert user text as HTML, and keep the important token in an HttpOnly cookie JavaScript can't read.
- **CSRF (Cross-Site Request Forgery):** a bad website makes your browser send a request to our site, hoping your cookie goes along. Defence: our API uses the `Authorization` header, which browsers never add by themselves, and the only cookie is `SameSite=Strict`.

> 🛠️ **Try it:** In Swagger, log in, copy the `accessToken`, click **Authorize**, paste it, and call `GET /api/users/me`. Then call it without authorizing: you get 401.

## Part 7 – Phase 3: Income, categories and expenses

### Categories
The app comes with **10 default categories** (Food & Dining, Rent & Housing, Transport…), shared by everyone and read-only. You can add your **own** categories (e.g. "Pets"), which nobody else can see. A category that still has expenses can't be deleted (the app answers 409 with a clear message).

### Money is BigDecimal, never double

> ⚠️ **Watch out:** In most programming languages, `0.1 + 0.2` gives `0.30000000000000004`. Computers store normal decimal numbers (double) in binary, which can't represent 0.1 exactly. For money, tiny errors add up and auditors hate them.

We use **BigDecimal** in Java and **NUMERIC(12,2)** in the database: exact numbers with 2 decimals, up to 9,999,999,999.99.

> 🌍 **Real life:** Banks count money in exact paise, not "roughly 0.1 rupees".

Dates of expenses use **LocalDate** (a calendar date, like "5 November"), while "when was this row created" uses **Instant** (an exact moment in time).

### Your data is only yours
Every database query includes "…and it belongs to this user". If Bob asks for Ana's expense number 7, he gets **404 Not Found**, not 403. That way Bob can't even learn that expense 7 exists. The attack we prevent is called **IDOR** (Insecure Direct Object Reference), one of the most common API mistakes.

> 🧒 **Simple picture:** A locker room. Your key only opens your locker; if you try another door, the lock behaves as if there's no locker there at all.

### Searching with filters (Specifications)
On the Expenses page you can combine filters: dates, category, min/max amount, payment method and text. Writing one query for every possible combination would mean hundreds of queries. Instead, each filter is a small reusable piece (a **Specification**), and the app snaps together only the pieces you used.

> 🌍 **Real life:** Online shopping filters: brand ✔, price under 2,000 ✔, size M ✔. The shop builds the search from just the boxes you ticked.

Searching for text like `50%` needed care: in database searches `%` and `_` are wildcards, so we "escape" them to mean the literal characters.

### Pages and sorting
Lists come in **pages** (`?page=0&size=20`), like pages of a book, so the app never loads 10,000 rows at once. You can sort (`sort=amount,desc`), but only by allowed fields; sorting by a hidden field like a password hash is refused.

### The N+1 problem
Showing 20 expenses with their category names could accidentally cost 21 database trips (1 for the list + 1 per category). We told the database to fetch the categories **in the same trip** (`@EntityGraph`).

> 🌍 **Real life:** Going to the shop 21 times for 21 items, versus taking one shopping list and going once.

### Indexes
We added database **indexes** on (user, date), because almost every question is "this user's expenses between two dates".

> 🧒 **Simple picture:** The index at the back of a book. Without it you read every page to find "budget"; with it you jump straight to page 214.

> 🛠️ **Try it:** On the Expenses page, add a few expenses, then filter by category and a date range, and sort by "Highest amount".

## Part 8 – Phase 4: Budgets and "Expenditure exceeded!"

### What a budget is
A budget is a spending **limit** for a **period**, for one category ("Food: 5,000 per month") or for everything ("All spending: 40,000 per month").

> 🌍 **Real life:** Pocket money. "You get 500 a week for snacks. If you've spent 400 by Thursday, slow down. If you spend 520, you've gone over."

### Three kinds of period
| Period | Window | Example |
|---|---|---|
| **WEEKLY** | Monday to Sunday of that week | Weekly coffee budget |
| **MONTHLY** | 1st to the last day of that month (28, 29, 30 or 31 days) | Monthly food budget |
| **CUSTOM** | Your own start and end dates | Holiday from 20 Dec to 5 Jan |

Calculating weeks and month-ends correctly is tricky (weeks crossing New Year, leap years), so we used Java's `java.time` helpers like `previousOrSame(MONDAY)` and `lastDayOfMonth()`, and wrote tests for the tricky days.

### Warning and exceeded
Each budget has a **warning threshold** (default 80%).

- Spent **below** 80% → **OK** (green).
- **80% or more**, but not above the limit → **WARNING** (yellow): *"Heads up: 'Food budget' is at 86%."*
- **More** than the limit → **EXCEEDED** (red): *"Expenditure exceeded! 'Food budget' limit is 5,000.00 for 01 Nov – 30 Nov, and you've spent 5,200.00 (104%)."*

### How the alert reaches you
When you save an expense, the app (in the same database transaction):

1. saves the expense,
2. finds every active budget that covers this date and category,
3. adds up the spending in that budget's window (the new expense is included),
4. returns the expense **plus a list of alerts** to the website,
5. and the website shows the **popup**.

> 🧒 **Simple picture:** A shop assistant who, while ringing up your item, glances at your spending card and says "by the way, you're now over your snack limit!" Not a letter next week: right there at the till.

### A real bug the tests caught
At first, the app rounded the percentage **before** deciding the level: spending 799.99 of 1,000 is 79.999%, which rounds to "80.0%", so it wrongly warned. The fix: compare the **exact money amounts** (`spent ≥ limit × 80 / 100`) and only round the number shown to humans.

> ⚠️ **Watch out:** Round for **display**, never for **decisions**.

> 🛠️ **Try it:** Create a Food budget of 1,000 on the Budgets page, then add a Food expense of 850 (warning), then 200 more (red popup).

## Part 9 – Phase 5: Savings goals and analysis

### Savings goals
A goal has a name, a **target amount** and optionally a **target date**. You add money (deposit) or take some out (withdraw, never below 0). The app shows progress and, if there's a date, **how much to save each month** to make it.

> 🌍 **Real life:** A piggy bank with a sticker: "Bicycle: 8,000 by June". If you have 2,000 and there are 6 months left, you need 1,000 a month.

Our maths: remaining amount ÷ months left (rounded **up**, so you never fall short). A past date with the goal not reached shows **overdue**.

### Analysis: your money report card
For any date range the app calculates:

- total income, total expenses, **net savings** (income − expenses),
- **savings rate** (what % of income you kept),
- **average daily spend**,
- **top categories** and each category's **share** of spending,
- a comparison with the **previous period** ("spending is down 8.9% compared with October").

> 🧒 **Simple picture:** A school report card for your money: marks per subject (categories), the total, and "better or worse than last term".

### Let the database do the adding up
We ask PostgreSQL to **sum** and **group** (`SUM`, `GROUP BY`), so it sends back one row per day or per category instead of every single expense.

> 🌍 **Real life:** Asking a cashier for "the total of today's sales" instead of asking for every receipt and adding them up yourself.

> ⚠️ **Watch out:** In SQL, the SUM of *no rows* is not 0, it's NULL ("nothing"). We wrote `coalesce(sum(...), 0)` to turn "nothing" into 0.

### Trends and the missing weeks
For charts, the app splits a range into **days, weeks or months**. The database only returns periods that have data, so the app **fills empty weeks with 0**, otherwise a chart would silently skip a week and look wrong.

### The monthly report
One response with everything about a month: the summary (compared with the **previous calendar month**), categories, a week-by-week trend, budget results, savings goals, and **highlights**, which are plain sentences such as *"Biggest spending: Rent & Housing, 15,000.00 (70.1% of spending)."* This is what the monthly email (phase 6) sends.

### Caching: remembering answers
Analysis can be heavy, so results are **cached** (remembered). The second time you ask the same question, you get the stored answer instantly. When you add, change or delete income or an expense, the cache is **cleared**, so you never see stale numbers.

> 🧒 **Simple picture:** A student who has solved a long maths problem writes the answer on a sticky note. Asked again, they read the note. But if the teacher changes a number in the problem, they throw the note away and solve it again.

The cache key includes your user id, so one person can never be shown another person's cached numbers.

> 🛠️ **Try it:** Open the **Analysis** page, change the month, then try the "Custom analysis" with Group by Day, Week and Month.

## Part 10 – Phase 6: Emails, notifications and automation

### Events: announcements instead of phone calls
When something important happens (a user signs up, a password changes, a budget is exceeded), the code **publishes an event**: a small message like "PasswordChanged(user 5)". Other parts of the app **listen** and react: one sends an email, another creates a notification. The part that announces doesn't need to know who's listening.

> 🌍 **Real life:** A school bell. The bell doesn't know which classes start, which teachers move or who goes to lunch. Everyone who cares reacts to it. Adding a new reaction doesn't change the bell.

### "After commit" and "in the background"
Emails are sent **only after** the database has really saved the change (`@TransactionalEventListener`), and **in the background** (`@Async`) so the page doesn't wait.

> 🌍 **Real life:** Don't send party invitations until the venue booking is confirmed (after commit). And when you post a letter, you drop it in the post box and walk away; you don't stand there until it's delivered (async).

If the mail server is down, the email fails quietly (it's logged), and signing up or saving an expense still works.

### Email verification and forgot password
- **At signup** you receive "Confirm your email address" with a link. Clicking it opens the website's verify page, which confirms the account.
- **Forgot password:** you enter your email and receive a link valid for **30 minutes**, usable **once**. The new password also unlocks a locked account and logs out all devices.
- The answer to "forgot password" is **always the same**, whether or not the email is registered, so nobody can use it to discover who has an account.

The tokens in these links are random 256-bit values; only their **hash** is stored, they **expire**, and asking for a new link cancels the old one.

> 🌍 **Real life:** A one-time OTP code: random, short-lived, works once.

### Notifications (MongoDB)
The bell 🔔 on every page shows notifications: budget warnings and exceeded alerts (only **once per budget per period**, to avoid spam), recurring expenses added, monthly report ready, password changed. They're kept in MongoDB and **deleted automatically after 180 days** using a **TTL index**.

> 🧒 **Simple picture:** Milk with an expiry date. The fridge (MongoDB) throws it out by itself when the date passes.

### Activity log (audit)
Security events are recorded: sign up, logins, failed logins, lockouts, password changes, admin actions, with time, IP address and browser. You see yours in **Settings**; an admin sees everyone's. They're deleted after **1 year**.

> 🌍 **Real life:** The visitor register at a building's reception, or a bank's list of "recent sign-ins to your account".

### Recurring expenses
Rent, subscriptions and insurance are set up once. A **scheduled job** runs every night at **00:05**, finds what's due and creates the real expenses (budget alerts included). If the computer was off for a few days, it **catches up**.

> 🌍 **Real life:** A standing instruction at the bank: "pay rent on the 1st of every month".

A clever detail: dates are counted **from the start date**, not from the previous payment. Starting on 31 January gives 28 February, then **31 March** (not 28 March). Counting from the previous date would slowly "drift" to the 28th forever.

### The monthly report email
Another scheduled job runs at **08:00 on the 1st** of every month. For every user with data last month, it builds the report, saves a copy in MongoDB, adds a notification and sends the summary email (unless you turned it off in Settings).

It is **idempotent**: running it twice for the same month does nothing the second time (a unique "user + month" rule in MongoDB guarantees it).

> 🌍 **Real life:** Pressing the lift button twice doesn't call two lifts.

> 🛠️ **Try it:** Start Mailpit, sign up with any email (e.g. `me@example.com`), and open http://localhost:8025: the confirmation email is there. Click its button to verify.

## Part 11 – Phase 7: The website

### Three languages of a web page
- **HTML**: the structure (headings, forms, tables).
- **CSS**: the looks (colours, spacing, dark mode, phone layout).
- **JavaScript**: the behaviour (fetching data, drawing charts, showing the popup).

> 🧒 **Simple picture:** HTML is the skeleton, CSS is the clothes, JavaScript is the muscles.

The pages are plain files in `src/main/resources/static`, served by Spring Boot itself: no extra build tools.

### The pages

| Page | What you do there |
|---|---|
| Login / Sign up | Create an account, log in, "Remember me for 30 days" |
| Forgot / Reset password, Verify email | The pages behind the email links |
| **Dashboard** | This month at a glance, quick "Add expense", budget bars, category chart, recent expenses, goals |
| **Expenses** | Full list with filters, paging, edit/delete, **Download CSV** |
| **Income** | Salary and other income |
| **Budgets** | Create limits, see green/yellow/red progress |
| **Savings** | Goals, add money, withdraw |
| **Recurring** | Rent, subscriptions |
| **Analysis** | Monthly report, highlights and charts (doughnut, weekly bars, 12-month line), custom ranges |
| **Settings** | Name, password, monthly email on/off, your categories, recent activity, log out everywhere |
| **Admin** (admins only) | Users, enable/disable, audit log, statistics, run jobs |

Every page shares a header with navigation, the **notification bell**, and a banner reminding you to confirm your email.

### How the website stays logged in
- The **access token** is kept in `sessionStorage` (per tab, forgotten when the tab closes).
- When it's missing or expired, the page asks `/api/auth/refresh`; the browser sends the HttpOnly cookie automatically.
- If that fails (you logged out, or the cookie expired), you're sent to the login page, and after logging in you return to the page you wanted.

### Keeping the website safe
1. **Text, never code:** user data is always inserted as text (`textContent`), never as HTML. We tested it with an expense called `Concert <b>tickets</b>`: it shows the tags as text and nothing turns bold.
2. **Content-Security-Policy (CSP):** a header that tells the browser *"only run scripts from our own site and from the Chart.js server; no inline scripts; never show this page inside another site's frame"*. Even if someone managed to inject a script, the browser would refuse to run it.
3. **Safe redirects:** after login we only go to pages on our own site, never to `//evil.com`.

> 🌍 **Real life:** A CSP is a guest list at the door. Even if a stranger sneaks an invitation into the house, the bouncer only lets in names on the list.

### The two-tabs problem
Remember token rotation (each refresh replaces the token, and reusing an old one means "theft")? If you open two tabs and both refresh at the very same moment, the second would look like a thief and log you out everywhere. So we added a **10-second grace period**: a token replaced less than 10 seconds ago can still be used once more. A token ended by **logging out** never gets this grace.

### Small details that matter
- Money is shown with Indian grouping: **1,00,000.00**.
- "Today" is computed from your **local** date. (`toISOString()` would give the UTC date, which is still *yesterday* in India between midnight and 5:30 am.)
- Reset and verify pages tell the browser not to send the secret link to other websites (`no-referrer`).
- Dark mode follows your computer's setting automatically.

> 🛠️ **Try it:** Open the website on your phone's browser size (make the window narrow): the layout rearranges itself.

## Part 12 – Phase 8: Final polish

### CSV export
The **Download CSV** button on the Expenses page saves your filtered expenses as a spreadsheet file that opens in Excel or Google Sheets.

> ⚠️ **Watch out (CSV injection):** Excel treats a cell starting with `=`, `+`, `-` or `@` as a **formula**. A description like `=HYPERLINK("http://evil","Click me")` could trick whoever opens the file. We put an apostrophe in front of such text, so it's shown as plain text. We also quote values with commas, and add a tiny marker (BOM) so Excel reads special characters correctly.

### Admin statistics
The Admin page shows counts: users, active, verified, new in the last 30 days, expenses, budgets, goals. Only numbers, no personal details.

### Rate limiting
Each computer (IP address) may try at most: **10 logins per minute**, 5 signups per 10 minutes, 5 "forgot password" emails per 15 minutes. After that: **429 Too Many Requests**, with a "try again in 59 seconds" hint.

> 🌍 **Real life:** A shopkeeper who answers your questions happily, but after the 10th question in a minute says "please wait a moment". It stops password-guessing robots and email spam.

### README
`README.md` is the front page of the project: what it does, the tools, how to set it up without Docker, the list of all API addresses, settings and troubleshooting. It's the first thing a recruiter sees on GitHub.

## Part 13 – Testing: how we know it works

### Why tests?
A test is a small program that uses our program and checks the answer. We have **154 tests**, and they run with one command (`mvn test`) in about 3 minutes.

> 🌍 **Real life:** Seat belts and crash tests. You hope you never need them, but they catch problems before real people get hurt. Every time we changed something, the whole suite checked that nothing old broke.

### Three kinds of test

| Kind | What it tests | Speed | Example |
|---|---|---|---|
| **Unit test** | One class alone; other parts replaced by fakes ("mocks") | Milliseconds | `BudgetPeriodTest`: is 31 Dec in the week starting 28 Dec? |
| **Slice test** | Just the database part | Fast | `UserRepositoryTest`: find a user by email ignoring capitals |
| **Integration test** | The whole app: HTTP, security, real test databases | Seconds | `AuthFlowIntegrationTest`: signup → login → refresh → logout |

> 🧒 **Simple picture:** Testing one LEGO brick for cracks (unit) vs. building the whole castle and shaking it (integration). A **mock** is a cardboard stand-in for a brick, so you can test the brick next to it without building everything.

### Testing without Docker
Tests use the separate `expense_tracker_test` databases, clean them before and after each test, and replace the mail server with an **in-memory mailbox** that captures emails so tests can read the links inside. Background work (emails, notifications) is awaited with a tool called **Awaitility** ("wait up to 10 seconds until the email arrives").

### Bugs the tests caught
- Budget warning fired at 79.999% (rounding before deciding).
- Login without `"rememberMe"` was rejected (Jackson 3 refuses missing values for `boolean`; we made it optional).
- `0` instead of `0.00` for money.
- Several mistakes **in the tests themselves** (wrong date maths, test data that really contained the searched text). Tests need checking too!

> 🛠️ **Try it:** In IntelliJ, right-click `src/test/java` → **Run 'All Tests'** and watch the green ticks.

## Part 14 – Git: the project's history

We used **one branch per phase**: `phase-1-foundation`, `phase-2-auth`, … `phase-8-polish`. Inside each, small commits ("Add budgets API with status and alert calculation"). When a phase worked, we **merged** it into `main`.

```
main ──●─────────●─────────●── … ──●   (always working)
        \       /  \       /
         phase-1    phase-2   …
```

> 🌍 **Real life:** Writing each chapter of a book in a separate draft notebook, and only copying it into the final book when it's finished and checked.

The result: **68 commits** on `main`, one clear merge per phase. Useful commands:

| Command | What it does |
|---|---|
| `git status` | What changed and isn't saved yet |
| `git log --oneline --graph` | The history as a graph |
| `git switch -c name` | Create a new branch and move onto it |
| `git add file` + `git commit -m "message"` | Save a snapshot |
| `git merge --no-ff branch` | Bring a finished branch into the current one |

## Part 15 – How to use the project, step by step

### A. Starting everything (every time)

1. **Databases:** PostgreSQL and MongoDB start automatically with Windows (they're Windows services). Nothing to do.
2. **Mailpit (optional, to see emails):** double-click `D:\DevTools\Mailpit\mailpit.exe` (or run it in a terminal). Keep its window open. Its inbox is at **http://localhost:8025**.
3. **IntelliJ:** open it with the **"IntelliJ (Expense Tracker)"** shortcut on your Desktop. (Not the old taskbar pin: that one can fail with "Start Failed".)
4. **Run the app:** open `src/main/java/com/expensetracker/ExpenseTrackerApplication.java` and click the green **▶** next to the class name. Wait for the line `Started ExpenseTrackerApplication in … seconds` in the Run window. *(Without IntelliJ: open PowerShell in `D:\Projects\expense-tracker` and run `mvn spring-boot:run`.)*
5. **Open the website:** **http://localhost:8080**.

> ⚠️ **Watch out:** Only one copy of the app can use port 8080. If you see "Port 8080 was already in use", stop the other copy first (red ■ in IntelliJ, or Ctrl+C in the terminal running it).

### B. Your first tour (about 10 minutes)

1. **Sign up:** on the login page click **Create an account**, enter your name, an email (any address, e.g. `me@example.com`, works with Mailpit) and a password with letters and numbers. You land on the **Dashboard**.
2. **Confirm your email:** open http://localhost:8025, open "Confirm your email address", click **Confirm email**. Back in the app, the yellow banner is gone.
3. **Add income:** **Income → + Add income** → amount 60000, source "Salary", today's date.
4. **Set a budget:** **Budgets → + New budget** → name "Food budget", limit 5000, category Food & Dining, period Monthly. Keep "Warn at" 80.
5. **Add expenses:** on the **Dashboard**, use **Add an expense**: 4300, Food & Dining, "Groceries". You'll see a **yellow "Budget warning"** popup (86%).
6. **Go over the limit:** add 900, Food & Dining, "Dinner out". The **red "Expenditure exceeded!"** popup appears. Check the **bell 🔔** (new notification) and Mailpit (a "Budget exceeded" email).
7. **Explore the list:** **Expenses**: filter by category, search "dinner", sort by highest amount, click **Download CSV**.
8. **See the analysis:** **Analysis**: totals, highlights, the category doughnut, week-by-week bars, the 12-month line. Try the **Custom analysis** at the bottom.
9. **Save for something:** **Savings → + New goal** → "Emergency fund", 100000, target date next year → **+ Add money** 5000. Read "save X per month".
10. **Automate rent:** **Recurring → + New recurring expense** → "Rent", 15000, Rent & Housing, Monthly, first date today. Today's rent appears immediately under Expenses; next month's will be added automatically.
11. **Settings:** add your own category (e.g. "Pets"), turn the monthly email on or off, look at **Recent account activity** (your logins with IP and browser).
12. **Remember me:** log out, log in again with **Remember me** ticked, close the browser completely, open http://localhost:8080 again: you're still logged in.

### C. Being the admin

1. Log in with the **ADMIN_EMAIL** and **ADMIN_PASSWORD** from your `.env` file.
2. Open **Admin** in the menu: statistics, the users list (enable/disable), the audit log.
3. Under **Run scheduled jobs now**, choose last month and click **Run** next to "Monthly reports for". If users had data last month, Mailpit receives "Your … summary" emails, and **GET /api/reports** shows the saved report.

### D. Using Swagger (the API menu)

1. Open **http://localhost:8080/swagger-ui.html**.
2. **Auth → POST /api/auth/login → Try it out** → enter your email and password → **Execute** → copy the `accessToken` from the response.
3. Click **Authorize** (top right), paste the token, **Authorize**, **Close**.
4. Now try any endpoint, e.g. **Analysis → GET /api/analysis/monthly-report** with `month` = this month.

### E. Looking inside the databases

- **PostgreSQL:** open **pgAdmin 4**, connect with the `postgres` password from `D:\DevTools\credentials\postgres.txt`, then **Databases → expense_tracker → Schemas → public → Tables**. Right-click `expenses` → **View/Edit Data → All Rows**.
- **MongoDB:** open **MongoDB Compass**, connect to `mongodb://localhost:27017`, open the `expense_tracker` database: collections `notifications`, `audit_events`, `monthly_reports`.

### F. Running the tests

- **IntelliJ:** right-click `src/test/java` → **Run 'All Tests'**.
- **Terminal:** `mvn test` in the project folder. Expect: `Tests run: 154, Failures: 0, Errors: 0`.

### G. Stopping everything

1. App: red **■** in IntelliJ's Run window (or Ctrl+C in the terminal).
2. Mailpit: close its window (or Ctrl+C).
3. IntelliJ: **File → Exit** (then use the Desktop shortcut next time).

### H. When something goes wrong

| What you see | What it means | What to do |
|---|---|---|
| Website says you must log in again | Your login expired or you logged out elsewhere | Log in; tick "Remember me" to stay logged in |
| "Account is temporarily locked" | 5 wrong passwords | Wait 15 minutes, or use "Forgot password?" |
| "Too many attempts. Please wait…" | Rate limit (more than 10 logins a minute) | Wait the number of seconds shown |
| No emails arrive | Mailpit isn't running | Start `mailpit.exe`, then repeat the action |
| "Port 8080 was already in use" | The app is already running somewhere | Stop the other copy |
| IntelliJ "Start Failed … DirectoryLock" | The leftover `.port` file | Start IntelliJ with the Desktop shortcut |
| Red code in IntelliJ after changing branches | Old build files | **Build → Rebuild Project** |
| Maven: "PKIX path validation failed" | The PC clock is wrong | Settings → Time & language → Date & time → **Sync now** |
| Charts are empty | No data in that period | Add expenses, or pick a month that has data |

## Part 16 – Glossary (every word, simply)

| Word | Simple meaning |
|---|---|
| **API** | The "kitchen window" of the server: addresses like `/api/expenses` that programs call |
| **AOP** | Adding extra behaviour (timing, transactions) around methods without changing them |
| **@Async** | "Do this in the background, don't make me wait" |
| **Audit log** | A diary of security events: who did what, when, from where |
| **Authentication** | Proving who you are (login) |
| **Authorization** | Deciding what you're allowed to do (USER vs ADMIN) |
| **BCrypt** | A slow, salted way to scramble passwords so they can't be unscrambled |
| **BigDecimal** | Exact decimal numbers in Java, used for money |
| **Bean** | An object that Spring creates and manages for you |
| **Branch** | A separate line of work in Git |
| **Cache** | Remembered answers, to avoid doing the same work twice |
| **Commit** | A saved snapshot of the project in Git, with a message |
| **Controller** | The class that receives web requests (the waiter) |
| **Cookie** | A small piece of data the browser stores and sends back automatically |
| **CORS / CSRF / XSS** | Web attack names: requests from other sites (CSRF), injected scripts (XSS) |
| **Cron** | A schedule written as text, e.g. "08:00 on the 1st of every month" |
| **CSP** | Content-Security-Policy: a guest list of what a page may load and run |
| **CSV** | A simple spreadsheet file: values separated by commas |
| **Database** | Organised long-term storage for data |
| **DTO** | A small class describing exactly what data goes in or out of the API |
| **Endpoint** | One API address + method, e.g. `POST /api/expenses` |
| **Entity** | A Java class that matches a database table |
| **Event** | An announcement ("budget exceeded") that other parts can react to |
| **Flyway** | Runs numbered database-change scripts in order |
| **Hash** | A one-way "fingerprint" of data; can't be turned back |
| **Hibernate / JPA** | The tool that saves and loads Java objects to and from tables |
| **HTTP** | The language browsers and servers speak |
| **Idempotent** | Doing it twice has the same effect as doing it once |
| **Index** | A database "book index" that makes searching fast |
| **Integration test** | A test of the whole app working together |
| **JSON** | The text format our data travels in |
| **JWT** | A signed "wristband" token proving who you are |
| **Maven** | Downloads libraries, builds and tests the project |
| **Migration** | A numbered database change (V1, V2…) |
| **Mock** | A fake stand-in object used in tests |
| **MongoDB** | A database of flexible documents (sticky notes) |
| **Optimistic locking** | Refusing a save if someone else changed the data first (the `version` column) |
| **Pagination** | Loading a list one page at a time |
| **PostgreSQL** | Our main, strict, table-based database |
| **Profile** | A "mode" of settings (dev, test) |
| **Proxy** | A middle-man object Spring puts around yours to add behaviour |
| **Rate limiting** | Allowing only a certain number of requests per minute |
| **Record** | A short Java class for plain data |
| **Refresh token** | A long-lived ticket (in a cookie) used to get new access tokens |
| **Repository** | The class that reads and writes one table (pantry keeper) |
| **Rotation** | Replacing a refresh token every time it's used |
| **Salt** | Random extra data mixed into a password before hashing |
| **Scheduled job** | Code that runs by itself at set times |
| **Service** | The class with the business rules (the chef) |
| **Spring Boot** | The framework that gives us ready-made server parts |
| **Status code** | The server's 3-digit answer (200 OK, 404 Not Found…) |
| **Swagger UI** | An interactive web page listing and testing our API |
| **Transaction** | A group of database changes that all succeed or all fail together |
| **TTL index** | A MongoDB rule that deletes old documents automatically |
| **Unit test** | A test of one small piece alone |
| **Validation** | Checking input is correct before using it |

## Part 17 – Explaining it in an interview, and what to learn next

### Your 60-second story
*"I built a personal finance web app with Java 21 and Spring Boot 4. Users track income and expenses, set weekly, monthly or custom budgets, and get an 'Expenditure exceeded' popup, a notification and an email when they overspend. It has savings goals, recurring expenses added by a nightly job, and analysis with charts and a monthly email report. Security uses short-lived JWT access tokens with rotating refresh tokens in HttpOnly cookies for 'remember me', BCrypt, roles, account lockout and rate limiting. Money data is in PostgreSQL with Flyway migrations; notifications and the audit log are in MongoDB with automatic expiry. Emails are sent asynchronously after the transaction commits. I wrote 154 automated tests without Docker, and the frontend is plain HTML and JavaScript with Chart.js and a strict Content-Security-Policy."*

### Five questions you can now answer
1. **"What happens when you add an expense?"** Security checks the JWT → controller validates → service saves in a transaction → budgets are checked with a SUM query → the response includes alerts → after commit, an event creates a notification and maybe an email.
2. **"How does remember me work?"** A 15-minute access token plus a refresh token in an HttpOnly, SameSite=Strict cookie that lasts 30 days with remember me, or until the browser closes without it; rotated on every use, with theft detection.
3. **"Why BigDecimal?"** Because `0.1 + 0.2 ≠ 0.3` with doubles; money needs exact arithmetic.
4. **"Why two databases?"** PostgreSQL for structured money data with rules and transactions; MongoDB for flexible, append-only, auto-expiring data.
5. **"How did you test it?"** Unit tests with Mockito, repository slice tests, full integration tests with MockMvc against real local databases, and an in-memory mailbox with Awaitility for async emails.

The file `docs/LEARNING-NOTES.md` (and its PDF) has a deeper interview guide with 25 questions mapped to each phase.

### What to learn next
1. **Put it on GitHub** so others can see it.
2. **Deploy it** to a cloud server with HTTPS (turn the cookie's `secure` setting back on).
3. **Docker** (when you have the disk space): package the app and databases together.
4. **Redis** for shared caching and rate limiting across several servers.
5. **React** for a richer frontend on the same API.
6. **CI** (GitHub Actions) to run the 154 tests automatically on every push.

### Last word
You now have a real, working, secure, tested application, and you know not only **what** each part does but **why** it's built that way. Read one part of this guide at a time, run the app, try each "🛠️ Try it" box, and open the matching code in IntelliJ. Seeing the idea, the code and the running app together is the fastest way to truly understand it.
