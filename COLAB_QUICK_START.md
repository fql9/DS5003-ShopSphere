# ShopSphere – Google Colab Quick Start

This package is prepared for a Colab run with React + Vite, Spring Boot 3 / Java 17, and SQLite.

## Important fixes in this package
- Hibernate schema validation is disabled (`spring.jpa.hibernate.ddl-auto=none`) because SQLite reports AUTOINCREMENT IDs as INTEGER while Hibernate maps Java Long IDs as BIGINT. The checked-in SQL schema remains the source of truth.
- Spring Boot is launched on port 8081 in Colab to avoid a possible collision with the Jupyter server on port 8080. Vite proxies `/api` to 8081.
- Vite allows the Colab proxy host for browser preview. This is intended for temporary Colab development only.

## Recommended run order
Use the accompanying `ShopSphere_Colab_Runbook_Clean.ipynb` and run cells from top to bottom. Do not run the backend or frontend start cells more than once unless you stop the old process first.

The SQLite database is `backend/data/shopsphere.db`; the sample dataset contains 12 products. The notebook backs up an existing database before extracting the package and restores it afterward.
