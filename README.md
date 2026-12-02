# ShopSphere — DS5003 Database Systems Course Project

ShopSphere is a full-stack e-commerce database application developed for the **DS5003 course project** under
**Track 1: Database Application Development**. It demonstrates relational modelling, constraints, indexing,
transactional operations, an auditable inventory ledger, meaningful SQL queries, and full-stack integration with
React, Spring Boot and SQLite.

The written report and demonstration video are submitted separately (they are git-ignored).

**Course:** DS5003  
**Project track:** Track 1 — Database Application Development  
**Repository:** https://github.com/fql9/DS5003-ShopSphere

## 1. Technology stack

| Layer | Technology |
|---|---|
| Frontend | React 18, Vite 5, React Router, Axios, Vitest |
| Backend | Java 17, Spring Boot 3.2, Spring Data JPA, Spring Security, Bean Validation |
| Schema management | **Flyway** versioned migrations (SQLite) |
| ORM / dialect | Hibernate ORM + Hibernate Community SQLite dialect (`ddl-auto=none`) |
| Database | SQLite (single-file relational database) |
| Authentication | HTTP session cookie + BCrypt password hashes + CSRF protection |
| Build / CI | Maven Wrapper (`./mvnw`), npm, optional GitHub Actions template |

## 2. Project layout

```text
DS5003-ShopSphere/
├── backend/
│   ├── mvnw, .mvn/                    # Maven Wrapper
│   ├── Dockerfile, .dockerignore
│   ├── src/main/java/com/shop/        # controller, service, repository, model, dto, security, exception
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── db/migration/              # V1__baseline.sql (schema), V2__seed_products.sql (12 products)
│   ├── src/test/java/com/shop/        # MockMvc + SQLite integration tests
│   ├── src/test/resources/application-test.properties
│   └── data/                          # runtime SQLite file (git-ignored, created on first run)
├── frontend/                          # React application (+ Vitest unit test)
├── database/
│   ├── sqlite-schema.sql              # documentation copy of V1 for DB Browser / sqlite3
│   ├── analytics-queries.sql          # joins, aggregation, reconciliation, EXPLAIN QUERY PLAN
│   ├── demo/generate_demo_data.py     # deterministic synthetic data (seed 5003)
│   └── legacy-mysql-aiven-schema.sql  # original MySQL schema; not used by this build
├── docs/                              # ER diagram, architecture, normalization, query plans, API manual test, ...
├── scripts/                           # run-backend/run-frontend scripts, run-query-plan-experiments.py
├── tests/sqlite_smoke_test.py         # schema/constraint/ledger/index/rollback checks on a temp DB
├── docs/ci-workflow.yml                 # inactive GitHub Actions template
├── COLAB_QUICK_START.md, ShopSphere_Colab_Runbook_English.ipynb
└── README.md
```

## 3. Requirements

- JDK 17 (the build targets Java 17; set `JAVA_HOME` accordingly)
- Node.js 18+ (CI uses 20) and npm
- Python 3.9+ (smoke test, demo data and query-plan scripts; standard library only)
- Maven is **not** required: use the bundled wrapper `backend/mvnw`.

SQLite is bundled through the JDBC dependency; no database server is needed.

## 4. Run locally

Ports: **backend `8080`**, **frontend `5173`**. Open two terminals from the project root.

### Terminal A — Backend (http://localhost:8080)

```bash
bash scripts/run-backend.sh          # macOS / Linux
scripts\run-backend.bat              # Windows
# or manually:
cd backend && mkdir -p data && ./mvnw spring-boot:run
```

On first start Flyway creates `backend/data/shopsphere.db`, applies `V1__baseline.sql` (six tables, constraints,
indexes) and `V2__seed_products.sql` (12 products with matching `OPENING_BALANCE` ledger rows).
The database is **not** committed to Git.

### Terminal B — Frontend (http://localhost:5173)

```bash
bash scripts/run-frontend.sh         # or: cd frontend && npm install && npm run dev
```

Vite proxies `/api` to `http://127.0.0.1:8080` (override with `VITE_DEV_PROXY_TARGET`, see `frontend/.env.example`;
Colab uses port `8081`, see `COLAB_QUICK_START.md`). Axios uses `withCredentials: true` for the session cookie.

### CSRF note

State-changing requests (POST/PUT/PATCH/DELETE) require CSRF protection. After login the server sets a readable
`XSRF-TOKEN` cookie; clients must echo its value in the `X-XSRF-TOKEN` header. The bundled frontend does this
automatically. Register and login are the only exempt endpoints. A missing/invalid token returns
`403` with `code: CSRF_INVALID`. Examples with `curl` are in `docs/API-Manual-Test.md`.

## 5. First-time admin setup

1. Register a normal user in the frontend.
2. Stop the backend and open `backend/data/shopsphere.db` in DB Browser for SQLite (or `sqlite3`).
3. Run (replace the email):

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'your-admin-email@example.com';
```

4. Restart the backend and log in again so the session receives the ADMIN role.

Do not use a shared or public admin password. Passwords are stored as BCrypt hashes.

## 6. Database design

See `docs/ER-Diagram.md` (ER diagram, constraints, indexes), `docs/Normalization.md` (functional dependencies and
deliberate denormalisation) and `docs/Architecture.md`.

| Table | Purpose |
|---|---|
| `users` | Customer and administrator accounts (`phone` optional, role/status checks) |
| `products` | Catalogue and current stock (`category` in Electronics/Fashion/Home, `mrp >= price`, `quantity >= 0`) |
| `cart` | One row per user/product |
| `orders` | Header with `subtotal`, `shipping`, `tax`, `total_amount`, `currency`, status, payment fields, and `checkout_key` (idempotency) |
| `order_items` | Product, quantity and purchase-time unit price per order |
| `inventory_transactions` | Append-only stock ledger: `OPENING_BALANCE`, `STOCK_IN`, `STOCK_OUT`, `SALE`, `RETURN`, `ADJUSTMENT`, linked to order/actor |

Highlights: foreign keys with explicit `ON DELETE` behaviour, `UNIQUE (user_id, checkout_key)`, ledger arithmetic `CHECK`,
a partial unique index so an order/product has at most one `SALE` and one `RETURN`, and workload-driven indexes.
Every stock change goes through `InventoryService` and writes a ledger row in the same transaction.

SQL for the course: `database/analytics-queries.sql` (joins, category sales excluding cancelled orders, customer spending,
inventory reconciliation, `EXPLAIN QUERY PLAN`).

## 7. Tests

```bash
# Backend: unit + integration tests on a temporary SQLite file (target/test-<uuid>.db) with Flyway
cd backend && mkdir -p data && ./mvnw -B verify

# SQLite smoke test: applies migrations V1 + V2 to a temp DB (add --schema-only to use database/sqlite-schema.sql)
python3 tests/sqlite_smoke_test.py

# Frontend
cd frontend && npm ci && npm test && npm run build
```

Backend tests (`backend/src/test/java/com/shop/`): `MigrationIT` (Flyway and schema), `SecurityIntegrationTest`
(anonymous 401, register/login, CSRF required after login, live role/blocked-account checks), `OrderFlowIT` (place order, idempotent
`checkoutKey`, cancel restores stock + `RETURN` ledger row, invalid transition 409), `InventoryServiceIT`
(stock-in/out, ledger consistency, no-op adjustment rejected). The smoke test checks constraints, opening ledger,
index use and rollback. `docs/ci-workflow.yml` is an inactive workflow template; this snapshot does not claim an
online GitHub Actions run.

Not covered yet: browser end-to-end tests (Playwright), automated concurrency/oversell tests, accessibility audits.
Follow `docs/API-Manual-Test.md` for manual API checks. Only report tests as passed after you have run them.

## 8. Evaluation scripts

```bash
python3 database/demo/generate_demo_data.py            # synthetic data, seed 5003 -> database/demo/generated/ (git-ignored)
python3 scripts/run-query-plan-experiments.py          # EXPLAIN QUERY PLAN with/without indexes, medians
sqlite3 database/demo/generated/shopsphere-demo.db < database/analytics-queries.sql
```

`docs/Query-Plan-Results.md` is a template: run the script yourself and record your own plans and timings with the
documented methodology and limitations. No benchmark numbers are claimed in this repository.

## 9. API overview

All errors are RFC 7807 Problem Details with a stable `code`.

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/csrf` | CSRF token bootstrap |
| POST | `/api/users/register`, `/api/users/login`, `/api/users/logout` | Register, login (session), logout |
| GET | `/api/users/me` | Current user |
| GET | `/api/products`, `/api/products/{id}` | Public catalogue |
| POST/PUT/DELETE | `/api/products...` | Admin product management (quantity changes only via inventory) |
| GET/POST/PUT/DELETE | `/api/cart...` | Cart items |
| GET | `/api/cart/summary` | Server-computed subtotal, shipping, tax, total |
| POST | `/api/orders` | Place order from the cart (`201`, requires `checkoutKey`) |
| GET | `/api/orders`, `/api/orders/{id}` | Own orders |
| GET/PATCH | `/api/admin/users...`, `/api/admin/orders...` | Admin management and order status machine |
| GET/POST | `/api/admin/inventory...` | Ledger history, stock-in/out, return, adjust |
| GET | `/api/admin/dashboard` | Admin KPIs |

## 10. Optional email notifications

The app starts without SMTP credentials. The default SMTP target is `localhost:1025` (no real email is delivered
unless you configure `MAIL_*` environment variables, see `backend/.env.example`). Emails are sent asynchronously after
commit; failures are logged and never affect database operations. Do not commit credentials.

## 11. Google Colab

See `COLAB_QUICK_START.md` and `ShopSphere_Colab_Runbook_English.ipynb` (backend on port `8081`,
`VITE_DEV_PROXY_TARGET=http://127.0.0.1:8081`). For the final demo and recording, local execution is more reliable.

## 12. Known limitations / academic scope

- **Payment is simulated.** Card/UPI are demo flows; no payment credentials are collected, stored or sent, and no payment
  processor is integrated.
- **SQLite** suits a local demonstration and small workloads (single writer); it is not presented as a high-concurrency
  production database. Files on ephemeral containers are lost unless storage is persisted.
- **Session-based authentication** (no JWT/OAuth); session cookies and CSRF assume the Vite proxy / same-origin setup.
  Production use would need `COOKIE_SECURE=true`, HTTPS and rate limiting (not implemented).
- Hibernate schema validation is not used (`ddl-auto=none`) because SQLite reports `AUTOINCREMENT` ids as `INTEGER`;
  Flyway migrations plus the integration/smoke tests are the schema source of truth.
- No browser E2E suite; no verified concurrency stress test; query-plan figures must be reproduced locally.
- The MySQL files under `database/legacy-mysql-aiven-schema.sql` belong to an earlier version and are unused.

## 13. Contributions

> **Placeholder — to be completed by the team.** The repository's git history to date is led by **Peter FU**
> (all commits in the current history). Contributions of other members are **not** established by this repository.
> Each member must fill in their own **verified** role below (for example by pointing to commits, reviewed pull requests,
> report sections or test evidence). Do not list work that was not actually done.

| Member (real name and major) | Verified contribution | Evidence (commits / PRs / files) |
|---|---|---|
| Peter FU | _to be confirmed by the author_ | git history |
| _Member 2_ | _to be filled in_ | _to be filled in_ |
| _Member 3_ | _to be filled in_ | _to be filled in_ |
| _Member 4_ | _to be filled in_ | _to be filled in_ |
