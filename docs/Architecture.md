# ShopSphere Architecture

```mermaid
flowchart LR
    subgraph Browser
        UI["React 18 SPA<br/>(Vite, React Router, Axios)"]
    end
    subgraph "Vite dev server :5173"
        Proxy["/api proxy<br/>(VITE_DEV_PROXY_TARGET)"]
    end
    subgraph "Spring Boot :8080"
        Sec["Spring Security filter chain<br/>session + CSRF + ActiveAccountFilter"]
        Ctl["Controllers<br/>User, Product, Cart, Order,<br/>Admin, Inventory, Csrf"]
        Svc["Services<br/>UserService, CartService, OrderService,<br/>InventoryService, OrderPricingService,<br/>ProductService, DashboardService"]
        Repo["Spring Data JPA repositories<br/>(Hibernate + SQLite dialect)"]
        Evt["After-commit events<br/>NotificationEventListener (async e-mail)"]
    end
    subgraph Storage
        Flyway["Flyway migrations<br/>V1 baseline, V2 seed"]
        DB[("SQLite file<br/>backend/data/shopsphere.db")]
    end

    UI -->|"HTTP /api/* + SHOPSPHERE_SESSION cookie<br/>+ X-XSRF-TOKEN header"| Proxy
    Proxy --> Sec
    Sec --> Ctl
    Ctl --> Svc
    Svc --> Repo
    Repo -->|"JDBC, PRAGMA foreign_keys=ON"| DB
    Flyway -->|"on startup"| DB
    Svc -. "publish events" .-> Evt
```

## Request path for checkout

```mermaid
sequenceDiagram
    participant U as Browser
    participant S as Security chain
    participant C as OrderController
    participant O as OrderService
    participant I as InventoryService
    participant D as SQLite
    U->>S: POST /api/orders (cookie + X-XSRF-TOKEN, required checkoutKey)
    S->>C: authenticated, CSRF valid
    C->>O: placeOrder(userId, request)
    Note over O,D: same user/key requests are serialized in-process until commit
    O->>D: find (user_id, checkout_key) - replay returns the stored order
    O->>D: read cart, products; compute pricing server-side
    O->>D: INSERT orders + order_items
    O->>I: recordSale per line
    I->>D: guarded UPDATE products.quantity + INSERT ledger row (SALE)
    O->>D: DELETE cart rows
    Note over O,D: one @Transactional unit - any failure rolls everything back
    O-->>C: {order, items}
    C-->>U: 201 Created + Location
    O-)U: after commit: async notification e-mail (failures only logged)
```

## Layer responsibilities

| Layer | Package | Responsibility |
|---|---|---|
| Security | `config`, `security` | Session-backed authentication, CSRF (cookie `XSRF-TOKEN` + header `X-XSRF-TOKEN`), role rules, blocked-account check on every request, final `denyAll` |
| Controllers | `controller`, `dto` | HTTP mapping, validation (`@Valid`), DTOs only (entities never leave the service layer) |
| Services | `service` | Business rules: pricing, order state machine, inventory ledger, idempotent checkout, transactions |
| Repositories | `repository` | Spring Data JPA, guarded atomic updates (`adjustStockIfNonNegative`, `updateStatusIfCurrent`) |
| Errors | `exception` | RFC 7807 Problem Details with a stable `code` (`INSUFFICIENT_STOCK`, `INVALID_ORDER_TRANSITION`, `CSRF_INVALID`, ...) |
| Schema | `db/migration` | Flyway owns the schema; Hibernate runs with `ddl-auto=none` |

## Ports and configuration

| Item | Local | Colab |
|---|---|---|
| Spring Boot | `8080` | `8081` (`PORT=8081`, avoids Jupyter on 8080) |
| Vite | `5173` | `5173` |
| Proxy target | `http://127.0.0.1:8080` (default) | `VITE_DEV_PROXY_TARGET=http://127.0.0.1:8081` |
