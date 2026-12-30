# Feature: Store Manager Live Order Board & Prep Workflow

## Goal

Enable Store Managers to load live orders across their owned stores, progress
orders through preparation states (`PLACED -> CONFIRMED -> PACKED ->
READY_FOR_PICKUP -> DELIVERED`), and verify self-pickup codes on handover.

## Backend Scope

- `GET /api/orders/store` (optional `storeId`) verifies store ownership when
  `storeId` is given and returns all orders across the manager's owned stores
  sorted newest first when omitted.
- `PATCH /api/orders/{id}/status` accepts optional `pickupCode` so managers can
  verify customer self-pickup codes when completing a pickup order.

## Acceptance Criteria

- Unauthorized managers requesting another manager's `storeId` receive an error.
- Managers with multiple stores receive consolidated newest-first orders when
  `storeId` is omitted.
- Mismatched `pickupCode` when marking a self-pickup order `DELIVERED` is
  rejected cleanly.
