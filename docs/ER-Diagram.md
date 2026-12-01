# ShopSphere ER Diagram (SQLite)

```mermaid
erDiagram
    USERS ||--o{ CART : owns
    PRODUCTS ||--o{ CART : added_to
    USERS ||--o{ ORDERS : places
    ORDERS ||--|{ ORDER_ITEMS : contains
    PRODUCTS ||--o{ ORDER_ITEMS : purchased_as
    PRODUCTS ||--o{ INVENTORY_TRANSACTIONS : has_stock_history

    USERS {
        INTEGER id PK
        VARCHAR name
        VARCHAR email UK
        VARCHAR password
        VARCHAR role
        VARCHAR status
        TIMESTAMP created_at
    }
    PRODUCTS {
        INTEGER id PK
        VARCHAR name
        TEXT description
        VARCHAR category
        DECIMAL price
        DECIMAL mrp
        INTEGER quantity
        VARCHAR image_url
        TIMESTAMP created_at
    }
    CART {
        INTEGER id PK
        INTEGER user_id FK
        INTEGER product_id FK
        INTEGER quantity
    }
    ORDERS {
        INTEGER id PK
        INTEGER user_id FK
        DECIMAL total_amount
        VARCHAR status
        TIMESTAMP order_date
        VARCHAR shipping_address
        VARCHAR payment_method
    }
    ORDER_ITEMS {
        INTEGER id PK
        INTEGER order_id FK
        INTEGER product_id FK
        INTEGER quantity
        DECIMAL price
    }
    INVENTORY_TRANSACTIONS {
        INTEGER id PK
        INTEGER product_id FK
        VARCHAR type
        INTEGER quantity
        INTEGER previous_quantity
        INTEGER new_quantity
        VARCHAR reason
        TIMESTAMP created_at
    }
```

Notes:
- `cart` has a UNIQUE constraint on `(user_id, product_id)` so a user has one row per product.
- `order_items.price` stores the unit price at the time of purchase, preserving historical order totals if the product price later changes.
- `inventory_transactions` records stock changes independently from the current `products.quantity` value.
- The diagram reflects the actual six entity classes in the supplied repository; it intentionally does not add a separate `categories` table because the current `Product` entity stores category as a string.
