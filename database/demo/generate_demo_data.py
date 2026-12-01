#!/usr/bin/env python3
"""Deterministic synthetic data for ShopSphere database experiments.

* Seed is fixed at 5003 (override with --seed only to demonstrate non-determinism).
* The schema comes from backend/src/main/resources/db/migration/V1__baseline.sql only.
  V2 (the 12-product seed) is intentionally NOT applied so product ids never collide;
  this script inserts its own catalogue.
* Every stock change (opening balance, restock, sale, cancellation return) is written to
  inventory_transactions, so products.quantity always equals the last ledger new_quantity.
* All people, e-mails and passwords are synthetic. The password column holds a fixed
  bcrypt-FORMAT placeholder; it is not guaranteed to match any real password and these
  accounts are not meant for logging in.

Usage:
    python3 database/demo/generate_demo_data.py [--out PATH] [--users N] [--orders N]

Output (default): database/demo/generated/shopsphere-demo.db   (git-ignored)
"""
import argparse
import random
import sqlite3
from datetime import datetime, timedelta
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
V1 = ROOT / "backend" / "src" / "main" / "resources" / "db" / "migration" / "V1__baseline.sql"
DEFAULT_OUT = ROOT / "database" / "demo" / "generated" / "shopsphere-demo.db"

SEED = 5003
# Fixed bcrypt-format placeholder (cost 10). Synthetic; do not rely on it for authentication.
BCRYPT_PLACEHOLDER = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy"
END_TIME = datetime(2026, 6, 30, 12, 0, 0)       # fixed "now" so output is reproducible
START_TIME = datetime(2025, 7, 1, 9, 0, 0)

CATEGORY_NAMES = {
    "Electronics": ["Earbuds", "Speaker", "Keyboard", "Mouse", "Webcam", "Charger", "Smartwatch",
                    "Monitor", "Router", "Power Bank", "Headphones", "Tablet Stand", "USB Hub"],
    "Fashion": ["Sneakers", "Backpack", "Jacket", "Sunglasses", "Watch Strap", "Cap", "Wallet",
                "Scarf", "Belt", "Trolley Bag", "Hoodie", "Socks Pack"],
    "Home": ["Desk Lamp", "Mug Set", "Pillow", "Throw Blanket", "Storage Box", "Plant Pot",
             "Wall Clock", "Candle Set", "Kettle", "Cutting Board", "Towel Set", "Photo Frame"],
}
ADJECTIVES = ["Aero", "Nimbus", "Lumen", "Pulse", "Zenith", "Orbit", "Cocoon", "Flux", "Atlas", "Vega"]
FIRST = ["Ava", "Ben", "Chen", "Dina", "Eli", "Fay", "Gus", "Hana", "Ivan", "Jia", "Kai", "Lena",
         "Milo", "Nora", "Omar", "Pia", "Quin", "Rui", "Sana", "Theo"]
LAST = ["Adams", "Brown", "Chan", "Diaz", "Evans", "Fong", "Garcia", "Huang", "Ito", "Jones",
        "Khan", "Lee", "Moore", "Ng", "Ortiz", "Patel", "Quinn", "Reed", "Singh", "Tan"]
PAYMENT_METHODS = ["CARD", "UPI", "COD"]

TAX_RATE = Decimal("0.05")
SHIPPING_FLAT = Decimal("99")
FREE_SHIPPING_THRESHOLD = Decimal("2000")


def money(value):
    return Decimal(value).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


def ts(dt):
    return dt.strftime("%Y-%m-%d %H:%M:%S")


def build_schema(con):
    con.executescript(V1.read_text(encoding="utf-8"))
    con.execute("PRAGMA foreign_keys=ON")


def insert_users(con, rng, n_users):
    rows = [("Demo Admin", "admin@demo.shopsphere.test", BCRYPT_PLACEHOLDER, "+000 0000 0000",
             "ADMIN", "ACTIVE", ts(START_TIME - timedelta(days=30)))]
    for i in range(1, n_users + 1):
        name = f"{rng.choice(FIRST)} {rng.choice(LAST)}"
        created = START_TIME + timedelta(minutes=rng.randint(0, int((END_TIME - START_TIME).total_seconds() // 60) // 2))
        status = "BLOCKED" if rng.random() < 0.02 else "ACTIVE"
        rows.append((name, f"customer{i:04d}@demo.shopsphere.test", BCRYPT_PLACEHOLDER,
                     f"+000 {rng.randint(1000, 9999)} {rng.randint(1000, 9999)}", "CUSTOMER",
                     status, ts(created)))
    con.executemany(
        "INSERT INTO users(name,email,password,phone,role,status,created_at) VALUES (?,?,?,?,?,?,?)", rows)


def insert_products(con, rng, n_products):
    """Returns {id: {price, category, stock}} and writes the OPENING_BALANCE ledger rows."""
    categories = list(CATEGORY_NAMES)
    catalogue = {}
    opening_time = START_TIME - timedelta(days=1)
    for i in range(n_products):
        category = categories[i % len(categories)]
        base = rng.choice(CATEGORY_NAMES[category])
        name = f"{rng.choice(ADJECTIVES)} {base} {i + 1:02d}"
        price = money(rng.choice([499, 799, 1099, 1299, 1599, 1899, 2499, 2999, 3499, 4299, 6499]))
        mrp = money(price * Decimal(str(rng.choice([1.0, 1.15, 1.3, 1.45]))))
        stock = rng.randint(40, 160)
        cur = con.execute(
            "INSERT INTO products(name,description,category,price,mrp,quantity,created_at) "
            "VALUES (?,?,?,?,?,?,?)",
            (name, f"Synthetic {category.lower()} item for experiments", category,
             str(price), str(mrp), stock, ts(opening_time)))
        pid = cur.lastrowid
        con.execute(
            "INSERT INTO inventory_transactions(product_id,type,quantity,previous_quantity,new_quantity,"
            "reason,created_at) VALUES (?,?,?,?,?,?,?)",
            (pid, "OPENING_BALANCE", stock, 0, stock, "Initial catalogue seed", ts(opening_time)))
        catalogue[pid] = {"price": price, "category": category, "stock": stock}
    return catalogue


def ledger(con, catalogue, pid, kind, qty, reason, when, order_id=None, actor=None):
    """Append one ledger row and mutate the in-memory stock, keeping the CHECK arithmetic valid."""
    prev = catalogue[pid]["stock"]
    new = prev + qty if kind in ("STOCK_IN", "RETURN") else prev - qty
    assert new >= 0, "generator tried to drive stock negative"
    con.execute(
        "INSERT INTO inventory_transactions(product_id,type,quantity,previous_quantity,new_quantity,"
        "reason,order_id,actor_user_id,created_at) VALUES (?,?,?,?,?,?,?,?,?)",
        (pid, kind, qty, prev, new, reason, order_id, actor, ts(when)))
    catalogue[pid]["stock"] = new


def pick_status(rng, age_days):
    if rng.random() < 0.12:
        return "CANCELLED"
    if age_days < 3:
        return rng.choice(["PENDING", "PENDING", "CONFIRMED"])
    if age_days < 10:
        return rng.choice(["CONFIRMED", "SHIPPED", "SHIPPED", "DELIVERED"])
    return "DELIVERED"


def insert_orders(con, rng, catalogue, n_orders, customer_ids, admin_id):
    span_minutes = int((END_TIME - START_TIME).total_seconds() // 60)
    # One slot per order; a random offset inside each slot keeps timestamps strictly increasing
    # with at least 10 minutes between orders (so per-product ledger timestamps stay monotone).
    slot = span_minutes // max(n_orders, 1)
    assert slot >= 12, "too many orders for the time window; reduce --orders"
    product_ids = list(catalogue)
    stats = {"orders": 0, "items": 0, "restocks": 0, "returns": 0}

    for n in range(n_orders):
        when = START_TIME + timedelta(minutes=n * slot + rng.randint(5, slot - 7))
        age_days = (END_TIME - when).days
        status = pick_status(rng, age_days)
        user_id = rng.choice(customer_ids)
        method = rng.choice(PAYMENT_METHODS)
        if method == "COD":
            pay_status = "PAID" if status == "DELIVERED" else "PAYMENT_DUE"
        else:
            pay_status = "SIMULATED"

        lines = []
        for pid in rng.sample(product_ids, rng.choice([1, 1, 2, 2, 3, 4])):
            lines.append((pid, rng.choice([1, 1, 1, 2, 2, 3])))
        subtotal = money(sum(catalogue[pid]["price"] * q for pid, q in lines))
        shipping = money(0 if subtotal >= FREE_SHIPPING_THRESHOLD else SHIPPING_FLAT)
        tax = money(subtotal * TAX_RATE)
        total = money(subtotal + shipping + tax)

        cur = con.execute(
            "INSERT INTO orders(user_id,subtotal,shipping,tax,total_amount,currency,status,order_date,"
            "shipping_address,payment_method,payment_status,checkout_key) "
            "VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
            (user_id, str(subtotal), str(shipping), str(tax), str(total), "INR", status, ts(when),
             f"{rng.randint(1, 999)} Demo Street, Synthetic City", method, pay_status, f"demo-{n + 1:06d}"))
        order_id = cur.lastrowid

        for pid, qty in sorted(lines):
            if catalogue[pid]["stock"] < qty:           # warehouse restock before the sale
                restock = rng.randint(60, 140)
                ledger(con, catalogue, pid, "STOCK_IN", restock, "Supplier delivery (synthetic)",
                       when - timedelta(minutes=5), actor=admin_id)
                stats["restocks"] += 1
            con.execute("INSERT INTO order_items(order_id,product_id,quantity,price) VALUES (?,?,?,?)",
                        (order_id, pid, qty, str(catalogue[pid]["price"])))
            ledger(con, catalogue, pid, "SALE", qty, f"Order #{order_id}", when, order_id, user_id)
            stats["items"] += 1
            if status == "CANCELLED":
                ledger(con, catalogue, pid, "RETURN", qty, f"Order #{order_id} cancelled",
                       when + timedelta(minutes=2), order_id, admin_id)
                stats["returns"] += 1
        stats["orders"] += 1
    return stats


def finalize_stock(con, catalogue):
    con.executemany("UPDATE products SET quantity=? WHERE id=?",
                    [(c["stock"], pid) for pid, c in catalogue.items()])


def verify(con):
    assert con.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
    assert con.execute("PRAGMA foreign_key_check").fetchall() == [], "foreign key violations"
    bad = con.execute("""
        SELECT p.id FROM products p
        WHERE p.quantity <> (SELECT it.new_quantity FROM inventory_transactions it
                             WHERE it.product_id = p.id ORDER BY it.id DESC LIMIT 1)
    """).fetchall()
    assert not bad, f"ledger does not reconcile for products {bad}"
    bad_totals = con.execute(
        "SELECT COUNT(*) FROM orders WHERE ABS(subtotal + shipping + tax - total_amount) > 0.005").fetchone()[0]
    assert bad_totals == 0, "order totals inconsistent"
    bad_sub = con.execute("""
        SELECT COUNT(*) FROM orders o
        WHERE ABS(o.subtotal - (SELECT SUM(quantity * price) FROM order_items WHERE order_id = o.id)) > 0.005
    """).fetchone()[0]
    assert bad_sub == 0, "order subtotal differs from line items"


def generate(db_path, seed=SEED, n_users=200, n_products=36, n_orders=3000):
    """Build a fresh demo database at db_path and return {table: row_count}."""
    db_path = Path(db_path)
    db_path.parent.mkdir(parents=True, exist_ok=True)
    for suffix in ("", "-wal", "-shm", "-journal"):
        Path(str(db_path) + suffix).unlink(missing_ok=True)

    rng = random.Random(seed)
    con = sqlite3.connect(db_path)
    try:
        build_schema(con)
        insert_users(con, rng, n_users)
        admin_id = con.execute("SELECT id FROM users WHERE role='ADMIN'").fetchone()[0]
        customer_ids = [r[0] for r in con.execute(
            "SELECT id FROM users WHERE role='CUSTOMER' AND status='ACTIVE' ORDER BY id")]
        catalogue = insert_products(con, rng, n_products)
        insert_orders(con, rng, catalogue, n_orders, customer_ids, admin_id)
        finalize_stock(con, catalogue)
        con.commit()
        verify(con)
        counts = {t: con.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0]
                  for t in ("users", "products", "cart", "orders", "order_items", "inventory_transactions")}
        by_status = dict(con.execute("SELECT status, COUNT(*) FROM orders GROUP BY status ORDER BY status"))
        counts["_orders_by_status"] = by_status
        return counts
    finally:
        con.close()


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", default=str(DEFAULT_OUT), help="output SQLite file")
    parser.add_argument("--seed", type=int, default=SEED)
    parser.add_argument("--users", type=int, default=200)
    parser.add_argument("--products", type=int, default=36)
    parser.add_argument("--orders", type=int, default=3000)
    args = parser.parse_args(argv)

    counts = generate(args.out, args.seed, args.users, args.products, args.orders)
    print(f"Demo database written to {args.out} (seed={args.seed}, SQLite {sqlite3.sqlite_version})")
    by_status = counts.pop("_orders_by_status")
    for table, n in counts.items():
        print(f"  {table:<24}{n:>8}")
    print("  orders by status: " + ", ".join(f"{k}={v}" for k, v in by_status.items()))
    print("Verified: integrity_check ok, foreign_key_check empty, ledger == stock, totals consistent.")


if __name__ == "__main__":
    main()
