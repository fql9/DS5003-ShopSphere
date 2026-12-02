# ShopSphere API Manual Test

Start Spring Boot on `localhost:8080` (`bash scripts/run-backend.sh`). Frontend is not required for these `curl` checks.

The API uses an HTTP session cookie (`SHOPSPHERE_SESSION`) **and CSRF protection**:

- `POST /api/users/register` and `POST /api/users/login` are exempt from CSRF (nothing authenticated yet).
- Login sets a readable cookie `XSRF-TOKEN`. Every other `POST`/`PUT`/`PATCH`/`DELETE` must send the same value in the
  `X-XSRF-TOKEN` header **and** the cookie. Without it the API returns `403` with `"code":"CSRF_INVALID"`.
- `GET /api/csrf` also returns the token as JSON if you need one before login.

Errors are RFC 7807 Problem Details with a stable `code` field (for example `INSUFFICIENT_STOCK`, `CART_EMPTY`,
`INVALID_ORDER_TRANSITION`, `UNAUTHENTICATED`, `FORBIDDEN`, `CSRF_INVALID`).

Automated equivalents of these checks live in `backend/src/test/java/com/shop/` (`SecurityIntegrationTest`, `OrderFlowIT`,
`InventoryServiceIT`, `MigrationIT`) and run with `cd backend && ./mvnw verify`.

## 0. Setup

```bash
BASE=http://localhost:8080
JAR=$(mktemp)
EMAIL="test.$(date +%s)@example.com"        # unique each run
KEY="demo-$(date +%s)"                       # checkout idempotency key
```

## 1. Register a customer (no CSRF needed)

```bash
curl -i -X POST $BASE/api/users/register \
  -H 'Content-Type: application/json' \
  -d "{\"name\":\"Test Customer\",\"email\":\"$EMAIL\",\"password\":\"ChangeMe123!\",\"phone\":\"+91 98765 43210\"}"
```

Expected: `201` with a user JSON (`id`, `name`, `email`, `phone`, `role: CUSTOMER`, `status: ACTIVE`; never the password).
Registering the same email again returns `409` with `code: EMAIL_TAKEN`. `phone` is optional but validated when present.

## 2. Log in and capture the CSRF token

```bash
curl -i -c $JAR -b $JAR -X POST $BASE/api/users/login \
  -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"ChangeMe123!\"}"

CSRF=$(awk '$6=="XSRF-TOKEN"{print $7}' $JAR)
echo "CSRF token: $CSRF"
```

Expected: `200`, user JSON, `Set-Cookie: SHOPSPHERE_SESSION=...; HttpOnly; SameSite=Lax` and `Set-Cookie: XSRF-TOKEN=...`.
A wrong password returns `401` with `code: INVALID_CREDENTIALS`.

## 3. Prove CSRF is enforced

```bash
curl -i -b $JAR -X POST $BASE/api/cart -H 'Content-Type: application/json' -d '{"productId":1,"quantity":1}'
```

Expected: `403`, `code: CSRF_INVALID` (session cookie alone is not enough).

## 4. List products (public)

```bash
curl -i $BASE/api/products
```

Expected: `200` and the seeded products (12 from migration V2).

## 5. Add product 1 to the cart (cookie + CSRF header)

```bash
curl -i -c $JAR -b $JAR -X POST $BASE/api/cart \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $CSRF" \
  -d '{"productId":1,"quantity":2}'
```

Expected: `201` with a cart item (`cartId`, `productId`, `productName`, `price`, `quantity`, `stock`).
Requesting more than available stock returns `409` with `code: INSUFFICIENT_STOCK`.

## 6. Read the cart and server-computed summary

```bash
curl -i -b $JAR $BASE/api/cart
curl -i -b $JAR $BASE/api/cart/summary
```

Expected: `200`. `/api/cart/summary` returns:

```json
{
  "items": [ { "cartId": 1, "productId": 1, "productName": "...", "price": 2999.00, "quantity": 2, "stock": 48 } ],
  "subtotal": 5998.00,
  "shipping": 0.00,
  "tax": 299.90,
  "total": 6297.90,
  "currency": "INR"
}
```

Pricing is computed by the server (flat shipping fee below the free-shipping threshold, 5% tax by default). The client
never sends totals.

## 7. Place an order (with checkoutKey)

`checkoutKey` is required and must be reused when retrying the same checkout. One running application instance
serializes requests with the same user/key until the first transaction commits, then returns the stored order to the replay.

```bash
curl -i -c $JAR -b $JAR -X POST $BASE/api/orders \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $CSRF" \
  -d "{\"shippingAddress\":\"1 Database Street\",\"paymentMethod\":\"COD\",\"checkoutKey\":\"$KEY\"}"
```

Expected: `201 Created` with a `Location: .../api/orders/{id}` header and the body `{ "order": {...}, "items": [...] }`:

```json
{
  "order": {
    "id": 1, "userId": 2, "subtotal": 5998.00, "shipping": 0.00, "tax": 299.90, "totalAmount": 6297.90,
    "currency": "INR", "status": "PENDING", "orderDate": "...", "shippingAddress": "1 Database Street",
    "paymentMethod": "COD", "paymentStatus": "PAYMENT_DUE", "checkoutKey": "demo-..."
  },
  "items": [ { "id": 1, "orderId": 1, "productId": 1, "productName": "...", "quantity": 2, "price": 2999.00, "lineTotal": 5998.00 } ]
}
```

Side effects (verify in SQLite): stock decreased by 2, one `SALE` row in `inventory_transactions`, cart emptied.
`paymentMethod` is `CARD`, `UPI` or `COD`; CARD/UPI are **simulated** (`paymentStatus: SIMULATED`) and no card data is accepted or stored.

### 7b. Idempotent replay

Repeat the exact same request (same `checkoutKey`):

Expected: the **same** order `id` is returned and stock does not change again (still a single `SALE` row). A different
key with an empty cart returns `409` with `code: CART_EMPTY`.

## 8. Verify order history and details

```bash
curl -i -b $JAR $BASE/api/orders
curl -i -b $JAR $BASE/api/orders/1
```

Expected: `200`. Another customer's order id returns `404`.

## 9. Admin tests

Promote a registered test account (see README "First-time admin setup"), log in as that user (new `$JAR`, new `$CSRF`), then:

```bash
curl -i -b $JAR $BASE/api/admin/orders
curl -i -b $JAR $BASE/api/admin/dashboard
curl -i -b $JAR -X PATCH $BASE/api/admin/orders/1/status \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $CSRF" -d '{"status":"CANCELLED"}'
curl -i -b $JAR -X POST $BASE/api/admin/inventory/stock-in \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $CSRF" \
  -d '{"productId":1,"quantity":10,"reason":"Supplier delivery"}'
curl -i -b $JAR -X POST $BASE/api/admin/inventory/adjust \
  -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $CSRF" \
  -d '{"productId":1,"newQuantity":50,"reason":"Cycle count"}'
```

Expected:

| Request | Result |
|---|---|
| Cancel a `PENDING`/`CONFIRMED` order | `200`; stock restored; one `RETURN` ledger row (cancelling again is an idempotent no-op) |
| `PENDING -> DELIVERED` or any change from `CANCELLED`/`DELIVERED` | `409`, `code: INVALID_ORDER_TRANSITION` |
| `stock-in` / `stock-out` / `return` | `201` with the ledger row (`previousQuantity`, `newQuantity`) |
| `adjust` to the current quantity | `400` (no-op rejected); a reason is mandatory |
| `stock-out` greater than stock | `409`, `code: INSUFFICIENT_STOCK` |
| Any `/api/admin/**` call from a customer session | `403`, `code: FORBIDDEN` |
| Any protected call without a session | `401`, `code: UNAUTHENTICATED` |

Valid order transitions: `PENDING -> CONFIRMED|CANCELLED`, `CONFIRMED -> SHIPPED|CANCELLED`, `SHIPPED -> DELIVERED`.

## 10. Logout

```bash
curl -i -b $JAR -c $JAR -X POST $BASE/api/users/logout -H "X-XSRF-TOKEN: $CSRF"
```

Expected: `204`; the session is invalidated (`/api/users/me` now returns `401`).

Do not publish test account credentials. Delete test accounts and orders before recording the final demonstration if required.
