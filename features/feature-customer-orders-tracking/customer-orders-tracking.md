# Feature: Customer Orders Tracking & Pickup Pass

## Goal

Give customers visibility into active and past orders (`GET /api/orders/user`),
a 4-digit self-pickup verification code (`pickupCode`) and store coordinates on
self-pickup orders, store directions, and 1-tap reordering.

## Backend Scope

- `Order` stores optional `pickupCode` (4-digit code generated via `SecureRandom`
  when `selfPickup == true`) along with `storeLatitude` and `storeLongitude`
  captured from the store's `GeoJsonPoint` at checkout.
- Existing `GET /api/orders/user` returns the authenticated customer's orders
  sorted newest first.

## Acceptance Criteria

- Self-pickup orders receive a 4-digit `pickupCode`; delivery orders keep
  `pickupCode` `null`.
- Orders persist `storeLatitude` and `storeLongitude` when the store has
  location coordinates.
