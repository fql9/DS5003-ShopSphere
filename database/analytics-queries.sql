-- ShopSphere database course demonstration queries

-- Q1. Product catalogue with category and available stock
SELECT id, name, category, price, quantity
FROM products
WHERE quantity > 0
ORDER BY category, name;

-- Q2. Order details with customer and purchased product names
SELECT o.id AS order_id, u.name AS customer_name, o.order_date,
       p.name AS product_name, oi.quantity, oi.price,
       (oi.quantity * oi.price) AS line_total
FROM orders o
JOIN users u ON u.id = o.user_id
JOIN order_items oi ON oi.order_id = o.id
JOIN products p ON p.id = oi.product_id
ORDER BY o.order_date DESC, o.id;

-- Q3. Total sales by product category
SELECT p.category, SUM(oi.quantity * oi.price) AS category_sales
FROM order_items oi
JOIN products p ON p.id = oi.product_id
JOIN orders o ON o.id = oi.order_id
WHERE o.status <> 'CANCELLED'
GROUP BY p.category
ORDER BY category_sales DESC;

-- Q4. Customer spending summary
SELECT u.id, u.name, u.email, COUNT(o.id) AS order_count,
       COALESCE(SUM(CASE WHEN o.status <> 'CANCELLED' THEN o.total_amount ELSE 0 END), 0) AS total_spending
FROM users u
LEFT JOIN orders o ON o.user_id = u.id
GROUP BY u.id, u.name, u.email
ORDER BY total_spending DESC;

-- Q5. Low-stock products
SELECT id, name, category, quantity
FROM products
WHERE quantity < 25
ORDER BY quantity ASC;

-- Q6. Inventory movement history
SELECT it.id, p.name, it.type, it.quantity,
       it.previous_quantity, it.new_quantity, it.reason, it.created_at
FROM inventory_transactions it
JOIN products p ON p.id = it.product_id
ORDER BY it.created_at DESC;

-- Q7. Inspect index use for category filtering
EXPLAIN QUERY PLAN
SELECT id, name, price FROM products WHERE category = 'Electronics';

-- Q8. Inspect index use for customer order history
EXPLAIN QUERY PLAN
SELECT id, total_amount, status, order_date
FROM orders WHERE user_id = 1 ORDER BY order_date DESC;
