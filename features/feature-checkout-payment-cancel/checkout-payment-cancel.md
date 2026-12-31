# Feature: Checkout Payment Selection, Order Cancellation & Stock Restock (`feature-checkout-payment-cancel`)

## Summary
Add payment method selection (`COD`, `UPI`, `CARD`) with payment status tracking at checkout, allow customers to cancel early-stage orders (`PLACED` / `CONFIRMED`), and automatically restore product inventory whenever an order is cancelled.

## Backend Design
- **Models & DTOs**:
  - Add `PaymentMethod` (`COD`, `UPI`, `CARD`) and `PaymentStatus` (`PENDING`, `PAID`, `REFUNDED`).
  - Extend `Order` with `paymentMethod`, `paymentStatus`, `cancelledBy` and `OrderRequest` with optional `paymentMethod` (defaulting to `COD`).
- **Service & Controller (`OrderService`, `OrderController`)**:
  - Update `PATCH /api/orders/{id}/status` `@PreAuthorize` to allow `USER` alongside `STORE_MANAGER` and `DELIVERY_PARTNER`.
  - Customers (`USER`) may only cancel (`CANCELLED`) their own order while its status is `PLACED` or `CONFIRMED`.
  - Whenever an order transitions to `CANCELLED` (from a non-cancelled, non-delivered state), increment each product's `stock` back by the ordered quantity (`isAvailable = true` if stock > 0), update `paymentStatus` to `REFUNDED` if previously `PAID`, and notify store manager & customer.
