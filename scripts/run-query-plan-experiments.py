#!/usr/bin/env python3
"""EXPLAIN QUERY PLAN experiments for ShopSphere.

Builds (or reuses) the deterministic demo database, then for each workload query:
  1. prints the plan with the schema's real indexes,
  2. prints the plan after dropping the supporting index on a throw-away in-memory copy,
  3. checks the result set is identical in both variants,
  4. reports median wall-clock time over repeated runs (after warm-up).

Nothing here is a benchmark claim: numbers depend on the machine and SQLite build. Copy the
output of YOUR run into docs/Query-Plan-Results.md; do not reuse numbers from anyone else's run.

Usage:
    python3 scripts/run-query-plan-experiments.py [--db PATH] [--rebuild] [--repeats N] [--warmup N]
"""
import argparse
import hashlib
import importlib.util
import platform
import sqlite3
import statistics
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
GENERATOR = ROOT / "database" / "demo" / "generate_demo_data.py"
DEFAULT_DB = ROOT / "database" / "demo" / "generated" / "shopsphere-demo.db"

# name -> (sql, params, index dropped for the "without index" variant)
QUERIES = {
    "Q-category: products in a category": (
        "SELECT id, name, price FROM products WHERE category = ? ORDER BY name",
        ("Electronics",),
        ["idx_products_category"],
    ),
    "Q-history: customer order history": (
        "SELECT id, total_amount, status, order_date FROM orders "
        "WHERE user_id = ? ORDER BY order_date DESC",
        (7,),
        ["idx_orders_user_date"],
    ),
    "Q-status: admin orders by status, newest first": (
        "SELECT id, user_id, total_amount, order_date FROM orders "
        "WHERE status = ? ORDER BY order_date DESC LIMIT 50",
        ("SHIPPED",),
        ["idx_orders_status_date"],
    ),
    "Q-items: line items of one order": (
        "SELECT product_id, quantity, price FROM order_items WHERE order_id = ?",
        (1500,),
        ["idx_order_items_order"],
    ),
    "Q-ledger: stock history of one product": (
        "SELECT id, type, quantity, new_quantity, created_at FROM inventory_transactions "
        "WHERE product_id = ? ORDER BY created_at DESC",
        (5,),
        ["idx_inventory_product_date"],
    ),
    "Q-sales: category sales excluding cancelled (join + aggregate)": (
        "SELECT p.category, SUM(oi.quantity * oi.price) AS sales "
        "FROM order_items oi JOIN products p ON p.id = oi.product_id "
        "JOIN orders o ON o.id = oi.order_id WHERE o.status <> 'CANCELLED' "
        "GROUP BY p.category ORDER BY sales DESC",
        (),
        ["idx_order_items_order", "idx_order_items_product"],
    ),
}


def load_generator():
    spec = importlib.util.spec_from_file_location("generate_demo_data", GENERATOR)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def plan(con, sql, params):
    return [row[3] for row in con.execute("EXPLAIN QUERY PLAN " + sql, params)]


def fingerprint(con, sql, params):
    digest = hashlib.sha256()
    count = 0
    for row in con.execute(sql, params):
        digest.update(repr(row).encode())
        count += 1
    return count, digest.hexdigest()[:16]


def median_ms(con, sql, params, warmup, repeats):
    for _ in range(warmup):
        con.execute(sql, params).fetchall()
    samples = []
    for _ in range(repeats):
        start = time.perf_counter()
        con.execute(sql, params).fetchall()
        samples.append((time.perf_counter() - start) * 1000)
    return statistics.median(samples), min(samples), max(samples)


def memory_copy(path):
    src = sqlite3.connect(f"file:{path}?mode=ro", uri=True)
    dst = sqlite3.connect(":memory:")
    src.backup(dst)
    src.close()
    return dst


def print_plan(title, lines):
    print(f"    {title}")
    for line in lines:
        print(f"      - {line}")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--db", default=str(DEFAULT_DB), help="demo database (generated if missing)")
    parser.add_argument("--rebuild", action="store_true", help="regenerate the demo database first")
    parser.add_argument("--repeats", type=int, default=15)
    parser.add_argument("--warmup", type=int, default=3)
    args = parser.parse_args()

    db = Path(args.db)
    if args.rebuild or not db.exists():
        print(f"Generating demo database at {db} ...")
        counts = load_generator().generate(db)
        counts.pop("_orders_by_status", None)
    else:
        con = sqlite3.connect(f"file:{db}?mode=ro", uri=True)
        counts = {t: con.execute(f"SELECT COUNT(*) FROM {t}").fetchone()[0]
                  for t in ("users", "products", "orders", "order_items", "inventory_transactions")}
        con.close()

    print("=" * 78)
    print(f"Python {platform.python_version()} | SQLite {sqlite3.sqlite_version} | {platform.platform()}")
    print("Row counts: " + ", ".join(f"{k}={v}" for k, v in counts.items()))
    print(f"Timing: {args.warmup} warm-up runs, then median of {args.repeats} runs (in-memory copy).")
    print("=" * 78)

    with_idx = memory_copy(db)
    for name, (sql, params, drop) in QUERIES.items():
        without_idx = memory_copy(db)
        for index in drop:
            without_idx.execute(f"DROP INDEX IF EXISTS {index}")

        print(f"\n{name}")
        print(f"    SQL: {' '.join(sql.split())}   params={params}")
        print_plan("Plan WITH indexes:", plan(with_idx, sql, params))
        print_plan(f"Plan WITHOUT {', '.join(drop)}:", plan(without_idx, sql, params))

        a, b = fingerprint(with_idx, sql, params), fingerprint(without_idx, sql, params)
        status = "IDENTICAL" if a == b else "DIFFERENT (investigate!)"
        print(f"    Result rows/hash with vs without: {a} vs {b} -> {status}")

        m1 = median_ms(with_idx, sql, params, args.warmup, args.repeats)
        m2 = median_ms(without_idx, sql, params, args.warmup, args.repeats)
        print(f"    Median ms (min..max) WITH: {m1[0]:.3f} ({m1[1]:.3f}..{m1[2]:.3f})   "
              f"WITHOUT: {m2[0]:.3f} ({m2[1]:.3f}..{m2[2]:.3f})")
        without_idx.close()

    with_idx.close()
    print("\nDone. These numbers describe this machine only; record them with the details above.")


if __name__ == "__main__":
    main()
