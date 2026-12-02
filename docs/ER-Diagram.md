# ShopSphere ER Diagram (SQLite)

The executable schema is `backend/src/main/resources/db/migration/V1__baseline.sql`
(`database/sqlite-schema.sql` is a documentation copy). This diagram mirrors V1.

```mermaid
erDiagram
    USERS ||--o{ CART : owns
    PRODUCTS ||--o{ CART : added_to
    USERS ||--o{ ORDERS : places
    ORDERS ||--|{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : purchased_as
    PRODUCTS ||--o{ INVENTORY_TRANSACTIONS : has_stock_history
    ORDERS ||--o{ INVENTORY_TRANSACTIONS : "causes SALE / RETURN"
    USERS ||--o{ INVENTORY_TRANSACTIONS : "acts as actor"

    USERS {
        INTEGER id PK
        VARCHAR name "NOT NULL, non-blank"
        VARCHAR email UK
        VARCHAR password "BCrypt hash"
        VARCHAR phone "optional"
        VARCHAR role "ADMIN | CUSTOMER"
        VARCHAR status "ACTIVE | BLOCKED"
        TIMESTAMP created_at
    }
    PRODUCTS {
        INTEGER id PK
        VARCHAR name "idx_products_name"
        TEXT description
        VARCHAR category "Electronics | Fashion | Home, idx_products_category"
        DECIMAL price "price >= 0"
        DECIMAL mrp "mrp >= price"
        INTEGER quantity "quantity >= 0"
        VARCHAR image_url
        TIMESTAMP created_at
    }
    CART {
        INTEGER id PK
        INTEGER user_id FK "ON DELETE CASCADE"
        INTEGER product_id FK "ON DELETE CASCADE"
        INTEGER quantity "quantity > 0"
    }
    ORDERS {
        INTEGER id PK
        INTEGER user_id FK "ON DELETE RESTRICT"
        DECIMAL subtotal "server-computed"
        DECIMAL shipping "flat fee or free over threshold"
        DECIMAL tax "rate x subtotal"
        DECIMAL total_amount "subtotal + shipping + tax"
        VARCHAR currency "default INR"
        VARCHAR status "PENDING | CONFIRMED | SHIPPED | DELIVERED | CANCELLED"
        TIMESTAMP order_date
        VARCHAR shipping_address "non-blank"
        VARCHAR payment_method "CARD | UPI | COD"
        VARCHAR payment_status "SIMULATED | PAYMENT_DUE | PAID"
        VARCHAR checkout_key "schema nullable; API required; UNIQUE with user_id"
    }
    ORDER_ITEMS {
        INTEGER id PK
        INTEGER order_id FK "ON DELETE CASCADE"
        INTEGER product_id FK "ON DELETE RESTRICT"
        INTEGER quantity "quantity > 0"
        DECIMAL price "unit price snapshot at purchase"
    }
    INVENTORY_TRANSACTIONS {
        INTEGER id PK
        INTEGER product_id FK "ON DELETE RESTRICT"
        VARCHAR type "OPENING_BALANCE | STOCK_IN | STOCK_OUT | SALE | RETURN | ADJUSTMENT"
        INTEGER quantity "quantity > 0"
        INTEGER previous_quantity
        INTEGER new_quantity
        VARCHAR reason
        INTEGER order_id FK "nullable, ON DELETE SET NULL"
        INTEGER actor_user_id FK "nullable, ON DELETE SET NULL"
        TIMESTAMP created_at
    }
```

## Constraints worth showing in the demo

| Rule | Where |
|---|---|
| One cart row per user and product | `UNIQUE (user_id, product_id)` on `cart` |
| Checkout replay returns the same order | `UNIQUE (user_id, checkout_key)` on `orders` |
| One line per product in an order | `UNIQUE (order_id, product_id)` on `order_items` |
| Order history survives product/user deletion attempts | `ON DELETE RESTRICT` from `order_items`/`orders` |
| Ledger arithmetic is self-checking | `CHECK` on `inventory_transactions`: inbound types add, `STOCK_OUT`/`SALE` subtract, `ADJUSTMENT` is free-form |
| At most one `SALE` and one `RETURN` per order and product | partial unique index `uq_inventory_sale_return` |
| Valid enumerations | `CHECK (... IN (...))` on role, status, category, order status, payment method/status, ledger type |
| Sale price never exceeds MRP | `CHECK (mrp >= price)` on `products` |

## Indexes (V1)

`idx_products_category`, `idx_products_name`, `idx_orders_user_date (user_id, order_date)`,
`idx_orders_status_date (status, order_date)`, `idx_order_items_order`, `idx_order_items_product`,
`idx_inventory_product_date (product_id, created_at)`, `idx_inventory_order`, `uq_inventory_sale_return`.
See `docs/Query-Plan-Results.md` for how these are evaluated.

## Notes

- `products.quantity` is a derived, denormalised value kept equal to the last ledger `new_quantity`.
  `InventoryService` is the only code that changes it, and always in the same transaction as the ledger row.
- Pricing fields on `orders` are written once at checkout from the catalogue; the client never sends totals.
- `category` is a constrained string, not a separate table. The trade-off is discussed in `docs/Normalization.md`.
- Card and UPI are simulated: no card number, UPI id or other payment credential is stored.
