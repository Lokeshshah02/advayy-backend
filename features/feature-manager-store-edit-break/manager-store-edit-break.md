# Feature: Store Profile Editor & Quick Break Mode

## Goal

Let Store Managers edit store details (hours, address, categories, pin, photos)
after registration (`PUT /api/stores/{id}`) and temporarily pause a store for a
short break (`PATCH /api/stores/{id}/pause`).

## Backend Scope

- Add `Instant pausedUntil` on `Store`, `NearbyStoreResponse`, and
  `StoreAnalyticsItem`.
- `PATCH /api/stores/{id}/pause?minutes=30` sets `pausedUntil` (or clears it
  when `minutes <= 0`) with manager ownership verification.
- Effective open status reports closed while `pausedUntil` is in the future.

## Acceptance Criteria

- Pausing a store for 30 or 60 minutes immediately marks it closed/paused in
  nearby stores and manager analytics until `minutes=0` resumes it.
