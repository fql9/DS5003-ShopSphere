# ShopSphere – Google Colab Quick Start

Run the React + Vite frontend, Spring Boot 3 / Java 17 backend and SQLite database in Google Colab using the notebook
**`ShopSphere_Colab_Runbook_English.ipynb`** in this repository.

For the final group demo and recording, local execution (see `README.md`) is more reliable than Colab.

## Local versus Colab configuration

| Setting | Local | Colab |
|---|---|---|
| Spring Boot port | `8080` (default) | `8081` – set with the `PORT` environment variable, because Colab's Jupyter server already uses `8080` |
| Vite dev server | `5173` | `5173` |
| Vite proxy target | `http://127.0.0.1:8080` (default) | `VITE_DEV_PROXY_TARGET=http://127.0.0.1:8081` |
| Browser URL | `http://localhost:5173` | the link produced by `google.colab.kernel.proxyPort(5173)` in the notebook |

The browser only talks to the Vite origin; Vite proxies `/api` to the backend, so no CORS changes or source patching are
needed. `vite.config.js` allows the temporary Colab proxy host (`allowedHosts: true`); this is intended for
development only.

## How to run

1. Open `ShopSphere_Colab_Runbook_English.ipynb` in Colab (File > Open notebook > GitHub, or upload it).
2. Run the cells **from top to bottom**. The notebook:
   - clones `https://github.com/fql9/DS5003-ShopSphere` (or accepts an uploaded ZIP if you set `USE_ZIP = True`);
   - installs Java 17 and Node.js (the Maven Wrapper `backend/mvnw` is used, so no system Maven is required);
   - runs `tests/sqlite_smoke_test.py` on a temporary database;
   - starts the backend with `PORT=8081`, then Vite with `VITE_DEV_PROXY_TARGET=http://127.0.0.1:8081`;
   - registers a fictitious demo account **idempotently** (a second run treats `409 EMAIL_TAKEN` as success) and shows
     the CSRF behaviour of the API.
3. Every cell can be re-run; starting the backend/frontend cells again stops the previous process first.

## Database

- The schema is owned by Flyway migrations (`backend/src/main/resources/db/migration/`): `V1__baseline.sql` and
  `V2__seed_products.sql` (12 sample products). Hibernate runs with `spring.jpa.hibernate.ddl-auto=none`; it never
  creates or alters tables.
- The database file is `backend/data/shopsphere.db`. It is not tracked by Git; it is created on first start.
- Colab storage is temporary. Copy `shopsphere.db` to Google Drive if you need it to persist.

## Troubleshooting

- *Port already in use:* re-run the start cell; it stops the process it started earlier. Do not use port `8080` for Spring Boot in Colab.
- *`/api/...` returns 502 through the frontend:* the backend is not running or `VITE_DEV_PROXY_TARGET` does not point to `8081`. Use the status/log cell.
- *`403 CSRF_INVALID` from scripts:* mutating requests need the `X-XSRF-TOKEN` header equal to the `XSRF-TOKEN` cookie (see `docs/API-Manual-Test.md`).
- Do not paste real credentials into the notebook. Use the fictitious demo account.
