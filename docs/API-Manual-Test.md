# ShopSphere API Manual Test

Start Spring Boot on `localhost:8080` and the React/Vite server on `localhost:5173`. The commands below use `curl` and a cookie jar to preserve the HttpSession.

## 1. Register a customer

```bash
curl -i -X POST http://localhost:8080/api/users/register \
  -H 'Content-Type: application/json' \
  -d '{"name":"Test Customer","email":"test.customer@example.com","password":"ChangeMe123!"}'
```

Expected: HTTP `201`. Reuse a new email if this account already exists.

## 2. Log in

```bash
curl -i -c cookies.txt -b cookies.txt -X POST http://localhost:8080/api/users/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"test.customer@example.com","password":"ChangeMe123!"}'
```

Expected: HTTP `200`, a user JSON response, and a session cookie.

## 3. List products

```bash
curl -i http://localhost:8080/api/products
```

Expected: HTTP `200` and the seeded product list.

## 4. Add product 1 to cart

```bash
curl -i -c cookies.txt -b cookies.txt -X POST http://localhost:8080/api/cart \
  -H 'Content-Type: application/json' \
  -d '{"productId":1,"quantity":1}'
```

Expected: HTTP `201`.

## 5. Read cart

```bash
curl -i -b cookies.txt http://localhost:8080/api/cart
```

Expected: HTTP `200` and one cart item.

## 6. Place an order

```bash
curl -i -c cookies.txt -b cookies.txt -X POST http://localhost:8080/api/orders \
  -H 'Content-Type: application/json' \
  -d '{"shippingAddress":"1 Database Street","paymentMethod":"COD"}'
```

Expected: HTTP `200` and `Order placed successfully`. The order header and order item should be saved, stock should decrease, and the cart should be cleared.

## 7. Verify order history

```bash
curl -i -b cookies.txt http://localhost:8080/api/orders
```

Expected: HTTP `200` and the new order.

## 8. Admin test

Promote a registered test account using the SQL in the main README, log out, and log in again. Then test `/api/admin/orders`, `/api/admin/users`, and `/api/admin/inventory`. A non-admin session should receive HTTP `403` for administrator-only endpoints.

## 9. Logout

```bash
curl -i -b cookies.txt -X POST http://localhost:8080/api/users/logout
```

Expected: HTTP `200`; the session is invalidated.

Do not publish the test account credentials. Delete the test account and test orders before recording the final demonstration if required.
