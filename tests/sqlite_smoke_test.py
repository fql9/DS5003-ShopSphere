#!/usr/bin/env python3
"""SQLite smoke tests for the ShopSphere schema and sample data."""
from pathlib import Path
import sqlite3
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SCHEMA = ROOT / "database" / "sqlite-schema.sql"


def main():
    with tempfile.TemporaryDirectory(prefix="shopsphere-sqlite-test-") as temp_dir:
        db_path = Path(temp_dir) / "shopsphere-test.db"
        con = sqlite3.connect(db_path)
        con.executescript(SCHEMA.read_text(encoding="utf-8"))
        con.executescript((ROOT / "backend/src/main/resources/data.sql").read_text(encoding="utf-8"))
        con.commit()

        run_checks(con, db_path)


def run_checks(con, db_path):
    con.execute("PRAGMA foreign_keys=ON")
    assert con.execute("PRAGMA foreign_keys").fetchone()[0] == 1

    tables = {r[0] for r in con.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    expected = {"users", "products", "cart", "orders", "order_items", "inventory_transactions"}
    assert expected.issubset(tables), f"Missing tables: {expected - tables}"

    products = con.execute("SELECT COUNT(*) FROM products").fetchone()[0]
    assert products >= 12, f"Expected >=12 seeded products, got {products}"

    # Referential integrity: orphan cart rows must be rejected.
    try:
        con.execute("INSERT INTO cart(user_id, product_id, quantity) VALUES (999999, 1, 1)")
        con.commit()
        raise AssertionError("Foreign-key check did not reject orphan cart row")
    except sqlite3.IntegrityError:
        con.rollback()

    # Unique constraint: one cart row per user/product.
    con.execute("INSERT OR IGNORE INTO users(name,email,password,role,status) VALUES ('Smoke User','smoke@example.test','hash','CUSTOMER','ACTIVE')")
    user_id = con.execute("SELECT id FROM users WHERE email='smoke@example.test'").fetchone()[0]
    con.execute("DELETE FROM cart WHERE user_id=?", (user_id,))
    con.execute("INSERT INTO cart(user_id,product_id,quantity) VALUES (?,1,1)", (user_id,))
    con.commit()
    try:
        con.execute("INSERT INTO cart(user_id,product_id,quantity) VALUES (?,1,2)", (user_id,))
        con.commit()
        raise AssertionError("Unique cart constraint was not enforced")
    except sqlite3.IntegrityError:
        con.rollback()

    # JOIN and aggregation query used in the project report.
    rows = con.execute("""SELECT p.category, COUNT(*)
        FROM products p GROUP BY p.category ORDER BY p.category""").fetchall()
    assert rows, "Category aggregation returned no rows"

    # Verify that the category index is available to the query planner.
    plan = con.execute("EXPLAIN QUERY PLAN SELECT id FROM products WHERE category='Electronics'").fetchall()
    plan_text = " ".join(str(x) for x in plan)
    assert "idx_products_category" in plan_text, f"Category index not used: {plan_text}"

    # Rollback demonstration: a failed/aborted unit of work leaves no order row.
    before = con.execute("SELECT COUNT(*) FROM orders").fetchone()[0]
    con.execute("BEGIN")
    con.execute("INSERT INTO orders(user_id,total_amount,status) VALUES (?, 99.00, 'PENDING')", (user_id,))
    con.rollback()
    after = con.execute("SELECT COUNT(*) FROM orders").fetchone()[0]
    assert before == after, "Transaction rollback did not restore database state"

    con.close()
    print("PASS: six core tables exist")
    print(f"PASS: {products} sample products are present")
    print("PASS: foreign-key constraint rejects orphan records")
    print("PASS: unique cart(user_id, product_id) constraint works")
    print("PASS: category aggregation query returns results")
    print("PASS: category index is recognized by EXPLAIN QUERY PLAN")
    print("PASS: transaction rollback leaves no partial order")
    print("PASS: smoke test used a temporary database; project database was not modified")


if __name__ == "__main__":
    main()
