# ShopSphere — DS5003 Database Systems Course Project

ShopSphere is a full-stack e-commerce database application developed for the **DS5003 course project** under **Track 1: Database Application Development**. It demonstrates relational data modeling, constraints, indexing, transactional operations, meaningful SQL queries, and full-stack integration with React, Spring Boot, and SQLite.

This repository contains the project source code, database schema, backend and frontend applications, test scripts, and supporting technical documentation. The written report and demonstration video are submitted separately.

**Course:** DS5003  
**Project track:** Track 1 — Database Application Development  
**Repository:** https://github.com/fql9/DS5003-ShopSphere

## 1. Technology stack

| Layer | Technology |
|---|---|
| Frontend | React 18, Vite, React Router, Axios |
| Backend | Java 17+, Spring Boot 3.2, Spring Data JPA, Spring Security |
| ORM / dialect | Hibernate ORM + Hibernate Community SQLite dialect |
| Database | SQLite (single-file relational database) |
| Authentication | HttpSession + BCrypt password hashes |
| Build | Maven + npm |

## 2. Project layout

```text
ShopSphere/
├── backend/
│   ├── src/main/java/com/shop/       # Controllers, services, entities, repositories
│   ├── src/main/resources/
│   │   ├── application.properties    # SQLite configuration
│   │   ├── schema.sql                # SQLite schema + constraints + indexes
│   │   └── data.sql                  # Idempotent sample product data
│   └── data/shopsphere.db            # Local SQLite file (created on first run)
├── frontend/                        # React application
├── database/
│   ├── sqlite-schema.sql             # Standalone schema for DB Browser / sqlite3
│   ├── analytics-queries.sql         # Course demonstration SQL queries
│   └── legacy-mysql-aiven-schema.sql # Original MySQL schema; not used by this build
├── scripts/                          # Convenience start scripts
└── tests/sqlite_smoke_test.py         # SQLite integrity and query smoke tests
```

## 3. Requirements

- JDK 17 or newer
- Maven 3.8+
- Node.js 18+ and npm
- Python 3.9+ (only for the SQLite smoke-test script)

SQLite is bundled through the JDBC dependency. You do not need to install or start a separate database server.

## 4. Run locally

Open two terminals from the project root.

### Terminal A — Backend

**macOS / Linux:**

```bash
bash scripts/run-backend.sh
```

**Windows PowerShell / CMD:**

```bat
scripts\run-backend.bat
```

Or run manually:

```bash
cd backend
mkdir -p data                 # Windows: mkdir data
mvn spring-boot:run
```

Backend URL: `http://localhost:8080`

The ZIP includes a clean starter `backend/data/shopsphere.db`. On a fresh checkout without that file, Spring executes `schema.sql`, inserts the sample products from `data.sql`, and creates `backend/data/shopsphere.db`. The schema is validated by Hibernate (`ddl-auto=validate`) instead of letting Hibernate silently generate a different schema.

### Terminal B — Frontend

**macOS / Linux / Windows:**

```bash
cd frontend
npm install
npm run dev
```

Frontend URL: `http://localhost:5173`

Vite proxies `/api` requests to `http://localhost:8080`. Axios is configured with `withCredentials: true` because the application uses session cookies.

## 5. First-time admin setup

1. Open the frontend and register a normal user account.
2. Stop the backend, then open `backend/data/shopsphere.db` using DB Browser for SQLite or another SQLite client.
3. Execute the following SQL, replacing the email with the account you registered:

```sql
UPDATE users
SET role = 'ADMIN'
WHERE email = 'your-admin-email@example.com';
```

4. Restart the backend, log out if needed, and log in again so the session receives the ADMIN role.

Do not use a shared or publicly exposed admin password. Passwords are stored as BCrypt hashes by the application; do not store plaintext passwords in the database.

## 6. Database design

The ER diagram is provided in `docs/ER-Diagram.md`. The six core tables are:

| Table | Purpose |
|---|---|
| `users` | Customer and administrator accounts |
| `products` | Product catalogue and stock quantity |
| `cart` | One row per user/product cart item |
| `orders` | Order header, customer, total, status and shipping details |
| `order_items` | Product, quantity and purchase-time unit price per order |
| `inventory_transactions` | Stock-in, stock-out, returns and adjustments |

Foreign keys and unique/check constraints are defined in `schema.sql`. Foreign-key enforcement is enabled for JDBC connections. Indexes cover product category/name, cart owner, customer order history, order items, and inventory history.

Useful SQL for the database course is in `database/analytics-queries.sql`. It demonstrates joins, aggregation, grouping, filtering, sorting, inventory history, and `EXPLAIN QUERY PLAN`.

## 7. Run database tests

From the project root:

```bash
python tests/sqlite_smoke_test.py
```

The smoke tests verify:

- six expected tables and sample product rows exist;
- SQLite foreign keys reject orphan records;
- the cart unique constraint prevents duplicate user/product rows;
- category aggregation returns data;
- SQLite's query planner recognizes the category index;
- transaction rollback leaves no partial order row.

For API-level tests, follow `docs/API-Manual-Test.md` to verify registration/login, product browsing, cart operations, checkout, order history, and admin operations. The original codebase does not yet include a comprehensive automated Spring Boot integration-test suite, so do not report API tests as passed until they have actually been run.

## 8. API overview

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/users/register` | Register customer |
| POST | `/api/users/login` | Login and create session |
| POST | `/api/users/logout` | Invalidate session |
| GET | `/api/users/me` | Current session user |
| GET | `/api/products` | List products |
| GET | `/api/products/{id}` | Product detail |
| POST/PUT/DELETE | `/api/products` or `/api/products/{id}` | Admin product management |
| GET/POST | `/api/cart` | Read/add cart items |
| PUT/DELETE | `/api/cart/{id}` | Update/remove cart item |
| POST | `/api/orders` | Place order |
| GET | `/api/orders` | Current user's orders |
| GET | `/api/orders/{id}` | Order details |
| GET/PATCH | `/api/admin/users...` | Admin user management |
| GET/PATCH | `/api/admin/orders...` | Admin order management |
| GET/POST | `/api/admin/inventory...` | Admin inventory operations |

## 9. Optional email notifications

The application starts without Gmail credentials. The default local SMTP target is `localhost:1025`; no real email is delivered unless you configure SMTP environment variables. Do not commit credentials. Email failure is logged and should not prevent local database operations.

## 10. Google Colab

The SQLite database and Python smoke tests can run directly in Colab. The full React + Spring Boot application can also be run in Colab, but it requires Java, Maven and Node, two background servers, and Colab port proxies. Colab runtimes are temporary, so copy the database to Google Drive if it must persist. For the final group demo and recording, local VS Code execution is more reliable.

## 11. Known limitations / academic scope

- SQLite is appropriate for a local course demonstration and small workloads; it is not presented as a high-concurrency production database.
- SQLite database files on ephemeral cloud containers may be lost when the container restarts unless persistent storage is mounted.
- The project uses session-based authentication. Keep frontend and backend on the same local origin through the Vite proxy during development.
- The original repository includes additional deployment assets for a MySQL-hosted version. Those are not part of this SQLite local-development workflow.

## 12. Four-person contribution plan

| Member | Responsibility | Deliverables |
|---|---|---|
| Member 1 | Database | ER diagram, schema, constraints, indexes, seed data, SQL analysis |
| Member 2 | Backend | SQLite/JPA configuration, API, authentication, cart/order/inventory logic |
| Member 3 | Frontend | React pages, forms, cart, checkout, order views, API integration |
| Member 4 | Integration & QA | End-to-end testing, query plan/performance experiment, screenshots, report and video |

Replace Member 1–4 with actual names and majors. Record only contributions actually completed.
