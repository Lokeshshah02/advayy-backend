# Feature: Delivery Queue, Reject Filtering & Order State Sync

## Goal

Connect Delivery Partners to live pending and active delivery requests while
keeping Customer and Store Manager order statuses synchronized without status
regressions.

## Backend Scope

- Extend `DeliveryRequest` and `DeliveryResponse` with `pickupAddress`,
  `customerPhone`, `deliveryPartnerName`, `itemCount`, and `rejectedDriverIds`.
- `rejectDelivery` records the declining partner in `rejectedDriverIds` while
  keeping the request `PENDING` for other partners; `/api/deliveries/requests`
  filters out requests rejected by the caller.
- `acceptDelivery` assigns the partner without downgrading `Order.status` from
  `READY_FOR_PICKUP`, and `PICKED_UP` / `IN_TRANSIT` advance `Order.status` to
  `OUT_FOR_DELIVERY`.

## Acceptance Criteria

- Rejected requests disappear for the declining driver but remain visible to
  others.
- Order statuses progress forward consistently across Store Manager, Delivery
  Partner, and Customer views.
