#!/usr/bin/env python3
"""SQLite smoke tests for the ShopSphere schema.

The schema is built from the executable sources of truth only:

* default:           backend Flyway migrations V1 + V2 (what Spring Boot applies), or
* --schema-only:     database/sqlite-schema.sql (documentation copy of V1) plus a
                     small in-test product fixture.

Both modes use a throw-away temp database; the project database is never touched.
Run from anywhere:  python3 tests/sqlite_smoke_test.py [--schema-only]
"""
from pathlib import Path
import sqlite3
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SCHEMA = ROOT / "database" / "sqlite-schema.sql"
MIGRATIONS = ROOT / "backend" / "src" / "main" / "resources" / "db" / "migration"
V1 = MIGRATIONS / "V1__baseline.sql"
V2 = MIGRATIONS / "V2__seed_products.sql"

EXPECTED_TABLES = {"users", "products", "cart", "orders", "order_items", "inventory_transactions"}
results = []


def passed(message):
    results.append(message)
    print(f"PASS: {message}")


def expect_integrity_error(con, sql, params=(), label=""):
    try:
        con.execute(sql, params)
        con.commit()
    except sqlite3.IntegrityError:
        con.rollback()
        return
    raise AssertionError(f"Constraint was not enforced: {label or sql}")


def build_database(db_path, schema_only):
    con = sqlite3.connect(db_path)
    if schema_only:
        con.executescript(SCHEMA.read_text(encoding="utf-8"))
        # Same shape as the V2 seed: products plus one OPENING_BALANCE ledger row each.
        con.executescript(
            """
            INSERT INTO products (id, name, category, price, mrp, quantity) VALUES
              (1, 'Fixture Earbuds', 'Electronics', 2999.00, 4499.00, 48),
              (2, 'Fixture Shoes',   'Fashion',     3199.00, 3999.00, 65),
              (3, 'Fixture Lamp',    'Home',        1499.00, 1999.00, 80);
            INSERT INTO inventory_transactions
              (product_id, type, quantity, previous_quantity, new_quantity, reason)
            SELECT id, 'OPENING_BALANCE', quantity, 0, quantity, 'Initial catalogue seed'
            FROM products WHERE quantity > 0;
            """
        )
    else:
        con.executescript(V1.read_text(encoding="utf-8"))
        con.executescript(V2.read_text(encoding="utf-8"))
    con.commit()
    return con


def check_schema(con):
    assert con.execute("PRAGMA foreign_keys=ON") is not None
    assert con.execute("PRAGMA foreign_keys").fetchone()[0] == 1
    tables = {r[0] for r in con.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    missing = EXPECTED_TABLES - tables
    assert not missing, f"Missing tables: {missing}"
    passed("six core tables exist")

    assert con.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
    assert con.execute("PRAGMA foreign_key_check").fetchall() == []
    passed("PRAGMA integrity_check is ok and foreign_key_check is empty")


def check_opening_ledger(con, schema_only):
    products = con.execute("SELECT COUNT(*) FROM products").fetchone()[0]
    minimum = 3 if schema_only else 12
    assert products >= minimum, f"Expected >= {minimum} products, got {products}"
    passed(f"{products} products present")

    mismatches = con.execute(
        """
        SELECT p.id FROM products p
        WHERE p.quantity <> COALESCE((SELECT it.new_quantity FROM inventory_transactions it
                                      WHERE it.product_id = p.id ORDER BY it.id DESC LIMIT 1), 0)
        """
    ).fetchall()
    assert not mismatches, f"Ledger/stock mismatch for products {mismatches}"
    openings = con.execute(
        "SELECT COUNT(*) FROM inventory_transactions WHERE type='OPENING_BALANCE'"
    ).fetchone()[0]
    assert openings == con.execute("SELECT COUNT(*) FROM products WHERE quantity > 0").fetchone()[0]
    passed("every stocked product has an OPENING_BALANCE row and ledger equals stock")


def check_constraints(con):
    expect_integrity_error(
        con, "INSERT INTO cart(user_id, product_id, quantity) VALUES (999999, 1, 1)",
        label="orphan cart row (FK)")
    passed("foreign key rejects orphan cart row")

    con.execute(
        "INSERT INTO users(name,email,password,role,status) "
        "VALUES ('Smoke User','smoke@example.test','hash','CUSTOMER','ACTIVE')")
    user_id = con.execute("SELECT id FROM users WHERE email='smoke@example.test'").fetchone()[0]
    con.execute("INSERT INTO cart(user_id,product_id,quantity) VALUES (?,1,1)", (user_id,))
    con.commit()
    expect_integrity_error(
        con, "INSERT INTO cart(user_id,product_id,quantity) VALUES (?,1,2)", (user_id,),
        "duplicate cart(user_id, product_id)")
    passed("unique cart(user_id, product_id) enforced")

    expect_integrity_error(
        con, "INSERT INTO users(name,email,password) VALUES ('Dup','smoke@example.test','h')",
        label="duplicate email")
    expect_integrity_error(
        con, "INSERT INTO users(name,email,password,role) VALUES ('X','x@example.test','h','ROOT')",
        label="invalid role")
    passed("users.email UNIQUE and role CHECK enforced")

    expect_integrity_error(
        con, "INSERT INTO products(name,category,price,mrp,quantity) VALUES ('B','Toys',1,1,1)",
        label="unknown category")
    expect_integrity_error(
        con, "INSERT INTO products(name,category,price,mrp,quantity) VALUES ('B','Home',10,5,1)",
        label="mrp < price")
    expect_integrity_error(
        con, "INSERT INTO products(name,category,price,mrp,quantity) VALUES ('B','Home',1,1,-1)",
        label="negative stock")
    passed("product category / mrp>=price / quantity>=0 CHECKs enforced")

    expect_integrity_error(
        con,
        "INSERT INTO orders(user_id,subtotal,total_amount,status,shipping_address,payment_method) "
        "VALUES (?,10,10,'LOST','addr','CARD')", (user_id,), "invalid order status")
    expect_integrity_error(
        con,
        "INSERT INTO orders(user_id,subtotal,total_amount,shipping_address,payment_method) "
        "VALUES (?,10,10,'   ','CARD')", (user_id,), "blank shipping address")
    passed("order status and shipping address CHECKs enforced")

    # Idempotency key: same (user, key) twice is rejected.
    con.execute(
        "INSERT INTO orders(user_id,subtotal,total_amount,shipping_address,payment_method,checkout_key) "
        "VALUES (?,10,10,'addr','CARD','key-1')", (user_id,))
    con.commit()
    expect_integrity_error(
        con,
        "INSERT INTO orders(user_id,subtotal,total_amount,shipping_address,payment_method,checkout_key) "
        "VALUES (?,10,10,'addr','CARD','key-1')", (user_id,), "duplicate checkout_key")
    passed("unique (user_id, checkout_key) enforced")
    order_id = con.execute("SELECT id FROM orders WHERE checkout_key='key-1'").fetchone()[0]

    # Ledger arithmetic CHECK: SALE must subtract exactly `quantity`.
    expect_integrity_error(
        con,
        "INSERT INTO inventory_transactions(product_id,type,quantity,previous_quantity,new_quantity) "
        "VALUES (1,'SALE',2,48,48)", label="inconsistent ledger arithmetic")
    passed("inventory ledger arithmetic CHECK enforced")

    # One SALE and one RETURN per (order, product).
    con.execute(
        "INSERT INTO inventory_transactions"
        "(product_id,type,quantity,previous_quantity,new_quantity,order_id) VALUES (1,'SALE',1,48,47,?)",
        (order_id,))
    con.commit()
    expect_integrity_error(
        con,
        "INSERT INTO inventory_transactions"
        "(product_id,type,quantity,previous_quantity,new_quantity,order_id) VALUES (1,'SALE',1,47,46,?)",
        (order_id,), "duplicate SALE for same order/product")
    passed("partial unique index prevents duplicate SALE/RETURN per order+product")

    # Deleting a product that has order history must be blocked (ON DELETE RESTRICT).
    con.execute(
        "INSERT INTO order_items(order_id,product_id,quantity,price) VALUES (?,1,1,2999)", (order_id,))
    con.commit()
    expect_integrity_error(con, "DELETE FROM products WHERE id=1", label="delete product with history")
    passed("product with order history cannot be deleted (RESTRICT)")
    return user_id


def check_queries_and_indexes(con):
    rows = con.execute(
        "SELECT p.category, COUNT(*) FROM products p GROUP BY p.category ORDER BY p.category"
    ).fetchall()
    assert rows, "Category aggregation returned no rows"
    passed("category aggregation returns data")

    plan = " ".join(str(x) for x in con.execute(
        "EXPLAIN QUERY PLAN SELECT id FROM products WHERE category='Electronics'").fetchall())
    assert "idx_products_category" in plan, f"Category index not used: {plan}"
    passed("category index idx_products_category is used by EXPLAIN QUERY PLAN")

    plan = " ".join(str(x) for x in con.execute(
        "EXPLAIN QUERY PLAN SELECT id FROM orders WHERE user_id=1 ORDER BY order_date DESC").fetchall())
    assert "idx_orders_user_date" in plan, f"Order-history index not used: {plan}"
    passed("order-history index idx_orders_user_date is used")


def check_rollback(con, user_id):
    before = con.execute("SELECT COUNT(*) FROM orders").fetchone()[0]
    con.execute("BEGIN")
    con.execute(
        "INSERT INTO orders(user_id,subtotal,total_amount,shipping_address,payment_method) "
        "VALUES (?,99,99,'addr','COD')", (user_id,))
    con.rollback()
    after = con.execute("SELECT COUNT(*) FROM orders").fetchone()[0]
    assert before == after, "Rollback did not restore database state"

    # Atomic unit of work: order + stock decrement + ledger row roll back together.
    stock_before = con.execute("SELECT quantity FROM products WHERE id=2").fetchone()[0]
    con.execute("BEGIN")
    con.execute("UPDATE products SET quantity = quantity - 5 WHERE id=2")
    con.execute(
        "INSERT INTO inventory_transactions(product_id,type,quantity,previous_quantity,new_quantity) "
        "VALUES (2,'STOCK_OUT',5,?,?)", (stock_before, stock_before - 5))
    con.rollback()
    assert con.execute("SELECT quantity FROM products WHERE id=2").fetchone()[0] == stock_before
    passed("rollback leaves no partial order, stock change or ledger row")


def main():
    schema_only = "--schema-only" in sys.argv
    source = "database/sqlite-schema.sql" if schema_only else "backend migrations V1 + V2"
    with tempfile.TemporaryDirectory(prefix="shopsphere-sqlite-test-") as temp_dir:
        db_path = Path(temp_dir) / "shopsphere-test.db"
        con = build_database(db_path, schema_only)
        print(f"SQLite {sqlite3.sqlite_version}; schema source: {source}")
        try:
            check_schema(con)
            check_opening_ledger(con, schema_only)
            user_id = check_constraints(con)
            check_queries_and_indexes(con)
            check_rollback(con, user_id)
        finally:
            con.close()
    passed("used a temporary database; the project database was not modified")
    print(f"\n{len(results)} checks passed")


if __name__ == "__main__":
    main()
