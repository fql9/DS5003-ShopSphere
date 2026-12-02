# Normalization Analysis

This document states the functional dependencies (FDs) assumed for each table, the normal form
reached, and the deliberate deviations. It is an analysis of the schema in
`backend/src/main/resources/db/migration/V1__baseline.sql`; it is not a formal proof checked by a tool.

Notation: `A -> B` means "A determines B". Candidate keys are listed per table.

## Per-table analysis

### users
- Key: `id`; alternate key `email` (UNIQUE).
- FDs: `id -> name, email, password, phone, role, status, created_at`; `email -> id`.
- Every determinant is a candidate key, so the table is in **BCNF**.

### products
- Key: `id`.
- FDs: `id -> name, description, category, price, mrp, quantity, image_url, created_at`.
- `name` is indexed but **not** unique; two products may share a name, so `name` is not a determinant.
- `category` is a string constrained by `CHECK (category IN ('Electronics','Fashion','Home'))`.
  No attribute depends on `category` (there is no category description or manager column),
  so there is no transitive dependency and the table is in **BCNF**.
- Trade-off: a `categories` reference table would allow renaming/adding categories without a schema
  change to the `CHECK`, at the cost of a join in the hottest catalogue query. It would only be
  required for 3NF if category carried its own attributes. Not done; documented as a design choice.

### cart
- Key: `id`; alternate key `(user_id, product_id)`.
- FDs: `id -> user_id, product_id, quantity`; `(user_id, product_id) -> id, quantity`.
- Both determinants are candidate keys: **BCNF**.

### orders
- Key: `id`; alternate key `(user_id, checkout_key)` for application-created orders. The legacy-compatible column
  remains nullable in SQLite, but the checkout API requires a non-blank idempotency key.
- FDs: `id -> user_id, subtotal, shipping, tax, total_amount, currency, status, order_date,
  shipping_address, payment_method, payment_status, checkout_key`.
- `total_amount = subtotal + shipping + tax` is a *derived* value (arithmetic dependency, not a
  relational FD). It is stored on purpose to freeze the amount charged at checkout, because the
  pricing policy (tax rate, shipping fee, threshold) is configuration that can change later.
  The generator and smoke tests check the identity holds. This is a documented denormalisation
  of a historical snapshot, not an accident.
- `shipping_address` is stored on the order (not in `users`) because the address is per order and
  must not change when a user later moves. No FD `user_id -> shipping_address` holds.
- Otherwise **BCNF** with respect to the declared keys.

### order_items
- Key: `id`; alternate key `(order_id, product_id)`.
- FDs: `id -> order_id, product_id, quantity, price`; `(order_id, product_id) -> quantity, price`.
- `price` is the **purchase-time unit price snapshot**. It is *not* a copy of `products.price`:
  `product_id -> price` does not hold historically, because the catalogue price can change after
  the order. Storing it here is required for correct history, not a normalization violation.
- **BCNF**.

### inventory_transactions
- Key: `id`.
- FDs: `id -> product_id, type, quantity, previous_quantity, new_quantity, reason, order_id,
  actor_user_id, created_at`.
- `new_quantity` is derivable from `previous_quantity`, `type` and `quantity` (enforced by a `CHECK`).
  It is kept because it makes the ledger self-describing and allows O(1) reconciliation against
  `products.quantity`. The `CHECK` prevents the redundant column from drifting.
- **BCNF**.

## Deliberate denormalisation summary

| Column | Why it is redundant | Why it is kept | Safeguard |
|---|---|---|---|
| `products.quantity` | Equals last ledger `new_quantity` | Fast stock check and guarded `UPDATE` at checkout | Single write path (`InventoryService`), same transaction as the ledger row; reconciliation queries Q13/Q14 in `database/analytics-queries.sql` |
| `orders.total_amount` (and `subtotal`, `shipping`, `tax`) | Derivable from items + policy | Historical snapshot of what was charged | Server computes once; query Q17 and generator checks |
| `order_items.price` | Looks like `products.price` | Price at purchase time differs from current price | Written only at checkout |
| `inventory_transactions.new_quantity` | Derivable from previous + signed quantity | Self-contained audit row | Table `CHECK` constraint |

## Multi-valued and repeating data

- No column stores lists. Cart lines and order lines are rows in their own tables (1NF).
- Addresses are a single free-text column; splitting into street/city/postcode was judged out of scope for the
  simulated checkout. That is a 1NF-granularity choice (atomic enough for this application), not a violation of the
  declared FDs.

## Limitations

- FDs above are derived from the application's rules by the project authors; they are not mined from data.
- No formal decomposition proof tool was run. If the course requires one, add the closure computations here.
