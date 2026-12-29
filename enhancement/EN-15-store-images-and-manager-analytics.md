# EN-15: Multi-image store registration, country address, and manager analytics

## Scope

- Extend `Address`, `StoreRequest`, and `StoreService` (`createStore`,
  `updateStore`) to persist `country` (defaulting to `"India"`) and validate,
  deduplicate, and store multiple store `images` while keeping the primary
  `image` field populated.
- Add `ManagerAnalyticsResponse` and `GET /api/stores/manager/analytics` in
  `StoreController` / `StoreService` to return store-manager revenue, order
  counts, product counts, low-stock alerts, and per-store summaries.

## Verification

- `.\mvnw.cmd -B test` passed (all unit and integration tests, including
  `StoreServiceTest`).
