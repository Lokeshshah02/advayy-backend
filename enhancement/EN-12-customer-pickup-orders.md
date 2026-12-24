# EN-12: Customer pickup orders

## Scope

- Persist whether an order is for customer pickup.
- Allow pickup orders without a delivery address or delivery fee.
- Require a complete delivery address for delivery orders.
- Prevent pickup orders from creating or accepting delivery-partner assignments,
  and notify customers that pickup orders are ready for collection.

## Verification

- Focused order and delivery-service tests passed, including delivery-address
  validation, pickup fee handling, and delivery-request suppression.
- The non-integration backend unit tests passed.
- The full suite's Spring context tests could not bind the Socket.IO port
  because the already-running backend owns it; the running service was left
  untouched.
