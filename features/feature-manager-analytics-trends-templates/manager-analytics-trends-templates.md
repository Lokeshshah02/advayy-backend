# Feature: Manager Analytics Trends & Starter Catalog Templates

## Goal

Give Store Managers timeframe filtering (`All Time`, `7 Days`, `Today`) and
top-selling product insights in `GET /api/stores/manager/analytics`, plus a
batch product endpoint for 1-tap starter templates.

## Backend Scope

- `GET /api/stores/manager/analytics?days=0|1|7` filters order metrics by
  timeframe and aggregates top 5 selling products (`topProducts`).
- `POST /api/products/batch` verifies store ownership and bulk-creates starter
  catalog items in a single request.

## Acceptance Criteria

- Timeframe parameter filters revenue and order counts accurately and ranks top
  selling items.
- Unauthorized batch creation attempts are rejected.
