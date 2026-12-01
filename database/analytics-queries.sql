-- ShopSphere database course demonstration queries (SQLite)
--
-- Run against any ShopSphere database, e.g. the synthetic demo database:
--   python3 database/demo/generate_demo_data.py
--   sqlite3 database/demo/generated/shopsphere-demo.db < database/analytics-queries.sql
-- Parameter values (user ids, order ids, categories) are examples; change them as needed.

-- =====================================================================
-- Part 1. Basic retrieval
-- =====================================================================

-- Q1. Product catalogue with category and available stock
SELECT id, name, category, price, quantity
FROM products
WHERE quantity > 0
ORDER BY category, name;

-- Q2. Order details with customer and purchased product names (4-table join)
SELECT o.id AS order_id, u.name AS customer_name, o.order_date, o.status,
       p.name AS product_name, oi.quantity, oi.price,
       (oi.quantity * oi.price) AS line_total
FROM orders o
JOIN users u        ON u.id = o.user_id
JOIN order_items oi ON oi.order_id = o.id
JOIN products p     ON p.id = oi.product_id
ORDER BY o.order_date DESC, o.id
LIMIT 50;

-- Q3. Low-stock products
SELECT id, name, category, quantity
FROM products
WHERE quantity < 25
ORDER BY quantity ASC, name;

-- =====================================================================
-- Part 2. Sales analysis (aggregation, grouping, cancelled orders excluded)
-- =====================================================================

-- Q4. Total sales by product category, excluding cancelled orders
SELECT p.category,
       COUNT(DISTINCT o.id)             AS orders,
       SUM(oi.quantity)                 AS units_sold,
       SUM(oi.quantity * oi.price)      AS category_sales
FROM order_items oi
JOIN products p ON p.id = oi.product_id
JOIN orders o   ON o.id = oi.order_id
WHERE o.status <> 'CANCELLED'
GROUP BY p.category
ORDER BY category_sales DESC;

-- Q5. Monthly revenue of delivered orders (order totals include shipping and tax)
SELECT strftime('%Y-%m', o.order_date) AS month,
       COUNT(*)                        AS delivered_orders,
       ROUND(SUM(o.total_amount), 2)   AS revenue
FROM orders o
WHERE o.status = 'DELIVERED'
GROUP BY month
ORDER BY month;

-- Q6. Top 10 products by units sold (cancelled orders excluded)
SELECT p.id, p.name, p.category,
       SUM(oi.quantity)                AS units_sold,
       SUM(oi.quantity * oi.price)     AS revenue
FROM order_items oi
JOIN products p ON p.id = oi.product_id
JOIN orders o   ON o.id = oi.order_id
WHERE o.status <> 'CANCELLED'
GROUP BY p.id, p.name, p.category
ORDER BY units_sold DESC, p.id
LIMIT 10;

-- Q7. Orders per status with share of all orders
SELECT status,
       COUNT(*) AS orders,
       ROUND(100.0 * COUNT(*) / (SELECT COUNT(*) FROM orders), 1) AS pct
FROM orders
GROUP BY status
ORDER BY orders DESC;

-- Q8. Rank products inside each category by revenue (window function, SQLite >= 3.25)
SELECT category, name, revenue,
       RANK() OVER (PARTITION BY category ORDER BY revenue DESC) AS rank_in_category
FROM (
    SELECT p.category, p.name, SUM(oi.quantity * oi.price) AS revenue
    FROM order_items oi
    JOIN products p ON p.id = oi.product_id
    JOIN orders o   ON o.id = oi.order_id
    WHERE o.status <> 'CANCELLED'
    GROUP BY p.id, p.category, p.name
)
ORDER BY category, rank_in_category
LIMIT 15;

-- =====================================================================
-- Part 3. Customers
-- =====================================================================

-- Q9. Customer spending summary (LEFT JOIN keeps customers with no orders)
SELECT u.id, u.name, u.email,
       COUNT(o.id) AS order_count,
       COALESCE(SUM(CASE WHEN o.status <> 'CANCELLED' THEN o.total_amount END), 0) AS total_spending
FROM users u
LEFT JOIN orders o ON o.user_id = u.id
WHERE u.role = 'CUSTOMER'
GROUP BY u.id, u.name, u.email
ORDER BY total_spending DESC, u.id
LIMIT 20;

-- Q10. Repeat customers (more than one non-cancelled order) with average order value
SELECT u.id, u.name,
       COUNT(*)                          AS orders,
       ROUND(AVG(o.total_amount), 2)     AS avg_order_value
FROM users u
JOIN orders o ON o.user_id = u.id
WHERE o.status <> 'CANCELLED'
GROUP BY u.id, u.name
HAVING COUNT(*) > 1
ORDER BY orders DESC, u.id
LIMIT 20;

-- Q11. Customers who have never placed an order (anti-join)
SELECT u.id, u.name, u.email
FROM users u
WHERE u.role = 'CUSTOMER'
  AND NOT EXISTS (SELECT 1 FROM orders o WHERE o.user_id = u.id);

-- =====================================================================
-- Part 4. Inventory and ledger reconciliation
-- =====================================================================

-- Q12. Inventory movement history (latest first)
SELECT it.id, p.name, it.type, it.quantity,
       it.previous_quantity, it.new_quantity, it.reason, it.created_at
FROM inventory_transactions it
JOIN products p ON p.id = it.product_id
ORDER BY it.id DESC
LIMIT 50;

-- Q13. Reconciliation: products.quantity must equal the last ledger row. Expected: zero rows.
SELECT p.id, p.name, p.quantity AS stock_in_products,
       (SELECT it.new_quantity FROM inventory_transactions it
        WHERE it.product_id = p.id ORDER BY it.id DESC LIMIT 1) AS stock_in_ledger
FROM products p
WHERE p.quantity <> COALESCE(
        (SELECT it.new_quantity FROM inventory_transactions it
         WHERE it.product_id = p.id ORDER BY it.id DESC LIMIT 1), 0);

-- Q14. Reconciliation by arithmetic: sum of signed ledger movements must equal stock. Expected: zero rows.
-- (ADJUSTMENT rows store the absolute delta, so the sign comes from new_quantity - previous_quantity.)
SELECT p.id, p.name, p.quantity AS stock,
       COALESCE(SUM(it.new_quantity - it.previous_quantity), 0) AS ledger_net
FROM products p
LEFT JOIN inventory_transactions it ON it.product_id = p.id
GROUP BY p.id, p.name, p.quantity
HAVING p.quantity <> COALESCE(SUM(it.new_quantity - it.previous_quantity), 0);

-- Q15. Net units sold per product from the ledger (SALE minus RETURN tied to orders)
SELECT p.id, p.name,
       SUM(CASE WHEN it.type = 'SALE'   THEN it.quantity ELSE 0 END) AS sold,
       SUM(CASE WHEN it.type = 'RETURN' AND it.order_id IS NOT NULL THEN it.quantity ELSE 0 END) AS returned,
       SUM(CASE WHEN it.type = 'SALE'   THEN it.quantity ELSE 0 END)
     - SUM(CASE WHEN it.type = 'RETURN' AND it.order_id IS NOT NULL THEN it.quantity ELSE 0 END) AS net_sold
FROM products p
JOIN inventory_transactions it ON it.product_id = p.id
GROUP BY p.id, p.name
ORDER BY net_sold DESC, p.id
LIMIT 10;

-- Q16. Consistency: net_sold from the ledger vs units in non-cancelled order_items. Expected: zero rows.
SELECT p.id, p.name, led.net_sold, COALESCE(oi.units, 0) AS units_in_orders
FROM products p
LEFT JOIN (
    SELECT product_id,
           SUM(CASE WHEN type = 'SALE' THEN quantity ELSE 0 END)
         - SUM(CASE WHEN type = 'RETURN' AND order_id IS NOT NULL THEN quantity ELSE 0 END) AS net_sold
    FROM inventory_transactions GROUP BY product_id) led ON led.product_id = p.id
LEFT JOIN (
    SELECT oi.product_id, SUM(oi.quantity) AS units
    FROM order_items oi JOIN orders o ON o.id = oi.order_id
    WHERE o.status <> 'CANCELLED' GROUP BY oi.product_id) oi ON oi.product_id = p.id
WHERE COALESCE(led.net_sold, 0) <> COALESCE(oi.units, 0);

-- Q17. Order totals consistency: subtotal equals the sum of its lines. Expected: zero rows.
SELECT o.id, o.subtotal, SUM(oi.quantity * oi.price) AS line_sum
FROM orders o
JOIN order_items oi ON oi.order_id = o.id
GROUP BY o.id, o.subtotal
HAVING ABS(o.subtotal - SUM(oi.quantity * oi.price)) > 0.005;

-- =====================================================================
-- Part 5. EXPLAIN QUERY PLAN examples (compare with docs/Query-Plan-Results.md)
-- =====================================================================

-- Q18. Category filter: expected to SEARCH using idx_products_category
EXPLAIN QUERY PLAN
SELECT id, name, price FROM products WHERE category = 'Electronics';

-- Q19. Customer order history: expected to SEARCH using idx_orders_user_date (no temp b-tree for ORDER BY)
EXPLAIN QUERY PLAN
SELECT id, total_amount, status, order_date
FROM orders WHERE user_id = 1 ORDER BY order_date DESC;

-- Q20. Admin order list by status: expected to SEARCH using idx_orders_status_date
EXPLAIN QUERY PLAN
SELECT id, user_id, total_amount, order_date
FROM orders WHERE status = 'SHIPPED' ORDER BY order_date DESC LIMIT 50;

-- Q21. Product ledger history: expected to SEARCH using idx_inventory_product_date
EXPLAIN QUERY PLAN
SELECT id, type, quantity, new_quantity, created_at
FROM inventory_transactions WHERE product_id = 5 ORDER BY created_at DESC;

-- Q22. Category sales join: shows the join order SQLite chooses for the aggregation in Q4
EXPLAIN QUERY PLAN
SELECT p.category, SUM(oi.quantity * oi.price)
FROM order_items oi
JOIN products p ON p.id = oi.product_id
JOIN orders o   ON o.id = oi.order_id
WHERE o.status <> 'CANCELLED'
GROUP BY p.category;
