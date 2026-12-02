# Query Plan Results

Measured on 2 December 2026 for the DS5003 submission dataset. Reproduce against the current checkout with:

```bash
python3 database/demo/generate_demo_data.py
python3 scripts/run-query-plan-experiments.py --rebuild --repeats 15 --warmup 3
```

## Environment

| Item | Value |
|---|---|
| Date | 2026-12-02 |
| Python / SQLite | Python 3.9.6 / SQLite 3.51.0 |
| OS / CPU | macOS 26.6.2 arm64 |
| Row counts | users=201, products=36, orders=3000, order_items=6475, inventory_transactions=7341 |
| Method | 3 warm-up runs, median of 15 timed runs on an in-memory copy |

These timings describe this machine and data set only. They demonstrate index selection and result stability; they do not prove production scalability.

## Plans and timings

| Query | Plan WITH index | Plan WITHOUT supporting index | Same result? | Median ms WITH | Median ms WITHOUT |
|---|---|---|---|---|---|
| Q-category | SEARCH products USING INDEX idx_products_category; TEMP B-TREE for ORDER BY | SCAN via idx_products_name | IDENTICAL | 0.004 | 0.004 |
| Q-history | SEARCH orders USING INDEX idx_orders_user_date | SEARCH autoindex + TEMP B-TREE | IDENTICAL | 0.005 | 0.006 |
| Q-status | SEARCH orders USING INDEX idx_orders_status_date | SCAN + TEMP B-TREE | IDENTICAL | 0.009 | 0.092 |
| Q-items | SEARCH order_items USING INDEX idx_order_items_order | SEARCH unique autoindex | IDENTICAL | 0.001 | 0.001 |
| Q-ledger | SEARCH inventory_transactions USING INDEX idx_inventory_product_date | SCAN + TEMP B-TREE | IDENTICAL | 0.052 | 0.160 |
| Q-sales | SCAN oi + PK lookups + TEMP B-TREE group/order | Same shape without item indexes | IDENTICAL | 1.212 | 1.321 |

## Interpretation

- `idx_orders_status_date` and `idx_inventory_product_date` show clear planner preference and lower median latency on this fixture.
- Category filtering uses `idx_products_category`; final name ordering still needs a temporary B-tree.
- Aggregation joins rely primarily on primary-key lookups; keeping `order_items` indexes remains justified for item and product lookups elsewhere.
- Result hashes matched for every with/without comparison, so indexes did not change query answers.
