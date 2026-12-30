# Feature: Delivery Partner Quick Arrival & Delay Alerts

## Goal

Let assigned Delivery Partners send instant arrival and delay alerts to
Store Managers and Customers without typing while on the road.

## Backend Scope

- Add `NotificationType.DELIVERY_ALERT`.
- `POST /api/deliveries/{id}/alert?alertType=ARRIVED_AT_STORE|DELAYED|AT_CUSTOMER_GATE`
  validates driver assignment and dispatches an in-app `Notification` to the
  Store Manager (`ARRIVED_AT_STORE`) or Customer (`DELAYED`, `AT_CUSTOMER_GATE`).

## Acceptance Criteria

- Only the assigned driver can send alerts for a delivery.
- Manager receives pickup arrival alerts; Customer receives delay/gate alerts.
