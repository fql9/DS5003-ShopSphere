-- Documentation / smoke-test copy of backend/src/main/resources/db/migration/V1__baseline.sql.
-- Flyway owns the real schema; keep this file in sync with V1 (plus V2 seed is in db/migration).

PRAGMA foreign_keys = ON;

CREATE TABLE users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(255) NOT NULL CHECK (length(trim(name)) > 0),
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    phone VARCHAR(32),
    role VARCHAR(50) NOT NULL DEFAULT 'CUSTOMER' CHECK (role IN ('ADMIN','CUSTOMER')),
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','BLOCKED')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE products (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name VARCHAR(255) NOT NULL CHECK (length(trim(name)) > 0),
    description TEXT,
    category VARCHAR(255) NOT NULL CHECK (category IN ('Electronics','Fashion','Home')),
    price DECIMAL(38,2) NOT NULL CHECK (price >= 0),
    mrp DECIMAL(38,2) NOT NULL CHECK (mrp >= 0 AND mrp >= price),
    quantity INTEGER NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    image_url VARCHAR(512),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE cart (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    product_id INTEGER NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 1 CHECK (quantity > 0),
    CONSTRAINT uq_cart_user_product UNIQUE (user_id, product_id),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
);

CREATE TABLE orders (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    subtotal DECIMAL(38,2) NOT NULL CHECK (subtotal >= 0),
    shipping DECIMAL(38,2) NOT NULL DEFAULT 0 CHECK (shipping >= 0),
    tax DECIMAL(38,2) NOT NULL DEFAULT 0 CHECK (tax >= 0),
    total_amount DECIMAL(38,2) NOT NULL CHECK (total_amount >= 0),
    currency VARCHAR(8) NOT NULL DEFAULT 'INR',
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','CONFIRMED','SHIPPED','DELIVERED','CANCELLED')),
    order_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    shipping_address VARCHAR(512) NOT NULL CHECK (length(trim(shipping_address)) > 0),
    payment_method VARCHAR(50) NOT NULL CHECK (payment_method IN ('CARD','UPI','COD')),
    payment_status VARCHAR(50) NOT NULL DEFAULT 'SIMULATED'
        CHECK (payment_status IN ('SIMULATED','PAYMENT_DUE','PAID')),
    checkout_key VARCHAR(64),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT uq_orders_user_checkout UNIQUE (user_id, checkout_key)
);

CREATE TABLE order_items (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    order_id INTEGER NOT NULL,
    product_id INTEGER NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    price DECIMAL(38,2) NOT NULL CHECK (price >= 0),
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
    CONSTRAINT uq_order_item UNIQUE (order_id, product_id)
);

CREATE TABLE inventory_transactions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    product_id INTEGER NOT NULL,
    type VARCHAR(50) NOT NULL
        CHECK (type IN ('OPENING_BALANCE','STOCK_IN','STOCK_OUT','SALE','RETURN','ADJUSTMENT')),
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    previous_quantity INTEGER NOT NULL CHECK (previous_quantity >= 0),
    new_quantity INTEGER NOT NULL CHECK (new_quantity >= 0),
    reason VARCHAR(255),
    order_id INTEGER,
    actor_user_id INTEGER,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE RESTRICT,
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE SET NULL,
    FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CHECK (
        (type IN ('STOCK_IN','RETURN','OPENING_BALANCE') AND new_quantity = previous_quantity + quantity)
        OR (type IN ('STOCK_OUT','SALE') AND new_quantity = previous_quantity - quantity)
        OR (type = 'ADJUSTMENT')
    )
);

CREATE INDEX idx_products_category ON products(category);
CREATE INDEX idx_products_name ON products(name);
CREATE INDEX idx_orders_user_date ON orders(user_id, order_date);
CREATE INDEX idx_orders_status_date ON orders(status, order_date);
CREATE INDEX idx_order_items_order ON order_items(order_id);
CREATE INDEX idx_order_items_product ON order_items(product_id);
CREATE INDEX idx_inventory_product_date ON inventory_transactions(product_id, created_at);
CREATE INDEX idx_inventory_order ON inventory_transactions(order_id);
CREATE UNIQUE INDEX uq_inventory_sale_return
    ON inventory_transactions(order_id, product_id, type)
    WHERE order_id IS NOT NULL AND type IN ('SALE','RETURN');
