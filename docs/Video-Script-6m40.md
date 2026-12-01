# Demo Video Re-record Script (target 6:40, allowed window 6:30 - 7:00)

Goal: show the path **source -> API -> transaction -> database** with readable evidence. Record at 1080p.

## Before recording

- [ ] Fresh database: delete `backend/data/shopsphere.db`, start the backend (Flyway recreates it with 12 products).
- [ ] Fictitious data only (for example `demo.customer@example.com`). No real names, e-mails, card-like numbers, tokens or personal folder names visible.
- [ ] Increase editor/terminal font; zoom browser to 125%. Close notifications; hide bookmarks and personal paths.
- [ ] Prepare one customer account and one admin account (promote with the README SQL) before recording.
- [ ] Remove the black participant panel; add captions or a closing summary slide.
- [ ] Have these ready in tabs: `docs/Architecture.md` diagram, `docs/ER-Diagram.md` diagram, `database/analytics-queries.sql`, DB Browser / `sqlite3`, browser network tab.
- [ ] Do **not** record waiting, debugging or error footage; cut or re-take.

## Timeline

| Time | Segment | What to show / say |
|---|---|---|
| 0:00 - 0:30 | **Objective and stack** | Course DS5003, Track 1. ShopSphere = React + Spring Boot + SQLite with Flyway migrations. Group members' names and majors on a title slide (fill from verified facts). |
| 0:30 - 1:00 | **Architecture** | Show `docs/Architecture.md` diagram: UI -> Vite `/api` proxy -> security -> controllers -> services -> repositories -> SQLite. Mention session auth + CSRF, simulated payment. |
| 1:00 - 1:45 | **ER diagram** | Show the correct ERD from `docs/ER-Diagram.md` (not the old image): six tables, FKs, `checkout_key`, ledger `order_id`. Point at 2-3 constraints (cart unique, `mrp >= price`, ledger CHECK). |
| 1:45 - 2:45 | **SQL: join, aggregation, EXPLAIN** | In `sqlite3` on the demo DB run Q4 (category sales excl. cancelled) and Q9 (customer spending). Then run Q19 `EXPLAIN QUERY PLAN` and show `SEARCH ... idx_orders_user_date`. Mention the dataset is synthetic (seed 5003). |
| 2:45 - 3:15 | **Baseline stock** | Query stock of product 1 and its ledger rows (`OPENING_BALANCE`). Note the number on screen. |
| 3:15 - 4:15 | **Customer checkout** | Register/login, add product 1 (qty 2), open cart (server totals), pay with COD (or show simulation banner for card), place order, confirmation page. Keep the totals visible. |
| 4:15 - 5:00 | **Network/API + transaction path** | Network tab: `POST /api/orders` with `X-XSRF-TOKEN`, `checkoutKey`, `201`, response `{order, items}`. Open `OrderService.placeOrder` briefly: pricing, guarded stock update, ledger row, one transaction. |
| 5:00 - 5:30 | **Post-order SQL evidence** | Re-run the stock/ledger query: stock down by 2, new `SALE` row, order + order_items rows with price snapshot, cart empty. |
| 5:30 - 6:00 | **Admin inventory** | Admin login; stock-in 10; try a no-op adjust (rejected); cancel the order and show stock restored + `RETURN` row. Show invalid transition message (409). |
| 6:00 - 6:20 | **Smoke / automated tests** | Run `python3 tests/sqlite_smoke_test.py` (PASS lines readable) and show `./mvnw verify` result (record only a real, completed run). |
| 6:20 - 6:40 | **Limitations and contributions** | SQLite single-writer, simulated payment, session auth, no production deployment claims. Say who did what **only as verified** (see README contribution note). Closing summary slide. |

## Narration checklist

- Say "simulated payment"; never say "secure payment".
- Do not claim performance numbers, scalability, or benchmark results unless they come from `docs/Query-Plan-Results.md` with your own run.
- Do not claim e-mail was delivered (default SMTP is a local sink).
- Mention the repository: https://github.com/fql9/DS5003-ShopSphere

## After recording

- [ ] Check duration is between 6:30 and 7:00.
- [ ] Watch once at full screen: SQL text and code readable, no secrets, no personal paths.
- [ ] Keep the `.mp4` outside Git (it is git-ignored).
- [ ] Upload and test the link on another device/account.
