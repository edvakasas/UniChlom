# Car Service Estimate Calculator

A web application for small car repair workshops that calculates a repair estimate (labour, parts, discounts and VAT) from the workshop's own price list, so the customer knows the price before any work starts.

Course project for **Software Systems Design** at VILNIUS TECH. The idea comes from a real family-run workshop that still fills in estimates by hand on paper.

## Status

- **Stage I, design document:** done and approved ([docs/I-etapas-projektavimo-dokumentas.md](docs/I-etapas-projektavimo-dokumentas.md), in Lithuanian)
- **Stage II, working prototype:** done (REST API, core module, two tenants, automated tests)
- **Stage III, SaaS system:** login and roles, the workshop taken from the logged-in user, per-workshop settings, PostgreSQL, Docker Compose. **Architecture document: [docs/III-etapas-architekturos-dokumentas.md](docs/III-etapas-architekturos-dokumentas.md)** (in Lithuanian)

## Run with Docker (stage III)

One-time setup: install [Docker Desktop](https://www.docker.com/products/docker-desktop/) (on Windows with WSL 2) and start it. Then, in the project folder:

```
docker compose up --build
```

This starts two containers: PostgreSQL 16 (data kept in the `db-data` volume) and the app on <http://localhost:8080>. The first build downloads Maven dependencies and takes a few minutes. Stop with `Ctrl+C`; `docker compose down -v` also deletes the data.

Configuration comes from environment variables (defaults in [`docker-compose.yml`](docker-compose.yml)): `PORT` (8080), `DB_USER` and `DB_PASSWORD` (both `samata`). Put them in a `.env` file next to `docker-compose.yml` to change them. The app receives `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_JPA_HIBERNATE_DDL_AUTO` and `SPRING_SQL_INIT_MODE`.

## Run without Docker

| Tool | Version |
|---|---|
| Java (JDK) | 21 or newer (tested with 21 and 25) |
| Maven | 3.9 or newer |

```
mvn spring-boot:run
```

This uses an in-memory H2 database, so every start begins with the same clean sample data. No API keys are needed either way.

## Users

All four demo users have the password **`demo123`** (stored only as a BCrypt hash in [`data.sql`](src/main/resources/data.sql)).

| User | Workshop | Role | May change settings |
|---|---|---|---|
| `alfa.vadovas` | Autoservisas Alfa | OWNER (manager) | yes |
| `alfa.meistras` | Autoservisas Alfa | MECHANIC | no (403) |
| `beta.vadovas` | Autoservisas Beta | OWNER | yes |
| `beta.meistras` | Autoservisas Beta | MECHANIC | no (403) |

Login is HTTP Basic: every request carries the user name and password and the server keeps no session (stateless). The workshop of every request is the logged-in user's workshop; nothing in the request can change it.

## Test

```
mvn test
```

| Test | What it checks |
|---|---|
| `EstimateCalculatorTest` (5) | Core rules: normal case **€172.06**; total equal to the limit; shared operation, largest discount and limit exceeded **€326.22**; half-cent rounding; validation errors |
| `LargeOrderDiscountTest` (2) | Quality scenario 4.1: ≥ 3.0 h → 10 % → **€319.44**; 2.7 h → no discount, labour €99.60 |
| `TenantIsolationTest` (2) | Quality scenario 4.2: Alfa's user cannot read, use or approve Beta's data (404), Alfa's list has exactly its 3 estimates; the old `X-Tenant-Id` header is ignored |
| `SecurityTest` (3) | No login or wrong password → 401; MECHANIC changing settings → 403, OWNER → 200; no session, no cookie |
| `WorkshopSettingsTest` (2) | Alfa's owner switches off the regular-customer discount → Alfa's order €326.22 → €332.99, Beta unchanged; unknown rule name → 400 |
| `EstimateApiTest` (1) | The demo scenario through HTTP and the database, then approval (a second approval → 409) |

Every push runs the tests on GitHub Actions, then starts the jar and, in a second job, the whole system with `docker compose` (demo request, roles, large-order discount, data surviving an app restart).

### Repeat the quality attribute test (maintainability, 4.1)

The large-order discount was added in its own commit `f77bd1b`. To check that only the new rule, its test and its registration changed, and that everything still passes:

```
git diff --stat 9e4d6c5 f77bd1b
mvn test
```

Expected: 3 files (`EstimateApplication.java`, `LargeOrderDiscount.java`, `LargeOrderDiscountTest.java`), 100 insertions, 0 deletions; all 15 tests pass. In the running system, step 5 of the demo below shows the same rule giving €319.44. Results and the second attribute (security) are in the [architecture document](docs/III-etapas-architekturos-dokumentas.md#pagrindinis-kokybės-atributas).

## Sample data (two tenants)

| | Autoservisas Alfa (`alfa`) | Autoservisas Beta (`beta`) |
|---|---|---|
| Hourly rate | €40.00 | €45.00 |
| Parts markup | 20 % | 15 % |
| Regular-customer discount | 5 % | 10 % |
| Car class coefficients | 1.00 / 1.20 / 1.30 | 1.00 / 1.15 / 1.25 |
| Jobs | D01 front brake pads (1.0 h), D02 front brake discs (1.6 h), D03 oil change (0.5 h), D05 diagnostics (0.5 h, 20 % promotion) | B01–B05 (balancing, tyres with 10 % promotion, suspension check, rear pads and discs) |

D01 and D02 share the operation "remove front wheels" (0.4 h); B04 and B05 share "remove rear wheels". VAT is 21 % for both.

## Demo

**With the form:** open <http://localhost:8080> and log in (e.g. `alfa.meistras` / `demo123`). The page ([`static/index.html`](src/main/resources/static/index.html)) only collects input and shows results; all calculation happens on the server.

1. Main scenario: class `VISUREIGIS`, tick *Nuolatinis klientas*, limit `250`, jobs D01, D02, D05, parts *Stabdžių kaladėlės* 30.00 × 1 and *Stabdžių diskai* 45.00 × 2 → **€326.22**, *Laukia kliento patvirtinimo (viršyta 76,22 €)*. Click *Klientas patvirtino* → *Patvirtinta*.
2. Role: under *Serviso nustatymai* tick *Didelio užsakymo nuolaida* and save → as `alfa.meistras` the answer is *Šiam veiksmui reikia serviso vadovo (OWNER) teisių*.
3. Per-workshop setting: log in as `alfa.vadovas`, tick *Didelio užsakymo nuolaida*, save, calculate the same order → **€319.44**. Log in as `beta.meistras`: Beta's settings are unchanged.
4. Isolation: as `beta.meistras`, enter Alfa's estimate number under *Išsaugota sąmata* → *Sąmata nerasta*.

**With Swagger UI:** <http://localhost:8080/swagger-ui.html>, click *Authorize*, enter a user and password, then *Try it out* with a body from [`demo/`](demo).

**With curl** (on Windows PowerShell write `curl.exe`), from the project folder:

1. Without login: `curl localhost:8080/api/estimates` → 401.
2. Main scenario: `curl -X POST localhost:8080/api/estimates -u alfa.meistras:demo123 -H "Content-Type: application/json" -d @demo/1-virs-ribos.json` → D01 €30.40, D02 €76.00, D05 €19.20, parts €144.00, VAT €56.62, **total €326.22**, `LAUKIA_PATVIRTINIMO`, `overLimitBy` €76.22. Note the `id`.
3. Approve: `curl -X POST localhost:8080/api/estimates/1/approve -u alfa.meistras:demo123` → `PATVIRTINTA`; again → 409.
4. Isolation: `curl localhost:8080/api/estimates/1 -u beta.meistras:demo123 -H "X-Tenant-Id: alfa"` → 404, the header is ignored.
5. Role and setting: `curl -X PUT localhost:8080/api/settings -u alfa.meistras:demo123 -H "Content-Type: application/json" -d "{\"discountRules\":[\"promotion\",\"regularCustomer\",\"largeOrder\"]}"` → 403. The same with `-u alfa.vadovas:demo123` → 200; repeat step 2 → **€319.44**.
6. Errors: `demo/3-klaida.json` → 400 with *"Nežinomas darbo kodas: B03"* and the quantity error, nothing saved. `demo/2-iprastas.json` → €172.06, `PARENGTA`.

## API

All `/api/**` endpoints need login (401 without it).

| Method and path | Does |
|---|---|
| `GET /api/me` | Who is logged in: user, workshop, role |
| `GET /api/works` | The workshop's price list |
| `POST /api/estimates` | Calculate and save an estimate (201), or 400 with every validation error |
| `GET /api/estimates` | The workshop's estimates, newest first |
| `GET /api/estimates/{id}` | One estimate (404 if it belongs to another workshop) |
| `POST /api/estimates/{id}/approve` | Customer approves an estimate that is over their limit (409 if not awaiting approval) |
| `GET /api/settings` | The workshop's discount rules and the rules available |
| `PUT /api/settings` | Change which discount rules the workshop uses; **OWNER only** (403 for MECHANIC) |

## Code structure

```
src/main/java/lt/samata/
  domain/        core module, plain Java (no Spring, no database)
    EstimateCalculator         rules R1–R7: shared operations, billed hours, discounts, parts, VAT, price limit
    EstimateRequestValidator   rule R8: rejects bad input, reports every problem at once
    discount/                  DiscountRule interface (strategy pattern) + PromotionDiscount, RegularCustomerDiscount
    Money                      the one place money is rounded (to the cent, HALF_UP)
    discount/LargeOrderDiscount  added in stage III without changing the calculator (quality scenario 4.1)
  service/       EstimateService: load price list and settings -> calculate with the workshop's rules -> save
  persistence/   JPA entities and repositories; every query is filtered by workshop id; AppUser (login)
  security/      SecurityConfig (HTTP Basic, stateless, roles), WorkshopUser (logged-in user + workshop)
  web/           REST controller (workshop taken from the logged-in user) and error-to-HTTP mapping
```

Design choices:

- The core module has no Spring or database code, so each rule is unit tested directly; Spring wires it in `EstimateApplication`.
- Each discount is its own class behind `DiscountRule`; the calculator only picks the largest. A new discount is a new class, registered by name in `EstimateApplication`; each workshop chooses in its settings which rules it uses.
- Money is `BigDecimal`, never `double`.
- Repositories extend Spring's bare `Repository`, not `JpaRepository`, so there is no `findById` without a workshop id: isolation is enforced in code, not by hiding things in the UI. Another workshop's estimate returns the same 404 as a missing one.

## Differences from the Stage I plan

Summarised in the [architecture document](docs/III-etapas-architekturos-dokumentas.md#kas-pasikeitė-nuo-i-etapo-ir-kodėl): PostgreSQL in Docker instead of a file-based H2; the workshop comes from the logged-in user instead of a header; which discount rules a workshop uses is now its own setting; the tenant is called `Workshop` in code and the price list is built from the `workshop` and `work_item` tables.

## Tech stack

Java 21, Spring Boot 3.5 (Web, Data JPA, Security), PostgreSQL, H2, Docker Compose, JUnit 5, AssertJ, MockMvc, springdoc (Swagger UI), Maven, GitHub Actions

---

**LT:** Autoserviso sąmatų skaičiuoklė. Programų sistemų projektavimo kursinis darbas: sistema mažiems autoservisams, apskaičiuojanti remonto sąmatą pagal serviso kainoraštį, nuolaidų taisykles ir PVM. Paleidimas: `docker compose up --build` (arba `mvn spring-boot:run`), testai: `mvn test`. Architektūros dokumentas: [docs/III-etapas-architekturos-dokumentas.md](docs/III-etapas-architekturos-dokumentas.md).
