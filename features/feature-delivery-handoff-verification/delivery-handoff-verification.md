# Feature: Delivery Confirmation PIN & Store Handoff Identity

## Goal

Prevent bag-handoff mix-ups at stores and confirm doorstep handoff with a
4-digit customer Delivery PIN shared between Customer and Delivery Partner.

## Backend Scope

- `Order` generates a 4-digit `deliveryCode` for delivery orders (`!selfPickup`)
  and stores `deliveryPartnerName` when `DeliveryService.acceptDelivery`
  assigns a driver.
- `PATCH /api/deliveries/{id}/status` accepts optional `deliveryCode` and
  rejects `DELIVERED` transitions when a provided code does not match
  `Order.deliveryCode`.
- `DeliveryResponse` never exposes `deliveryCode` to the driver.

## Acceptance Criteria

- Delivery orders receive a 4-digit `deliveryCode`; self-pickup orders keep it
  `null`.
- Accepting a delivery records `deliveryPartnerName` on `Order`.
- Incorrect `deliveryCode` values are rejected cleanly when marking `DELIVERED`.
