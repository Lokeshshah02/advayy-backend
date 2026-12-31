# Feature Context: UX Platform Upgrades (`F-42`)

## Goals
Upgrade customer checkout flexibility, store order resilience, wallet goodwill credits, and admin governance across `advayy-backend`:
1. **Checkout Delivery Slots & Out-of-Stock Preferences**: Capture optional `deliverySlot` (`INSTANT`, `MORNING_7_9`, `EVENING_6_8`) and `substitutionPreference` (`REMOVE_UNAVAILABLE`, `SUGGEST_SUBSTITUTE`, `CALL_ME`) on `Order`.
2. **Promo Coupons & Wallet Credits**:
   - Store managers & admins can create/toggle store-scoped or platform-wide `PromoCoupon` codes (`/api/coupons`).
   - Customers can preview coupon discounts (`/api/coupons/validate`) and apply coupons + `walletBalance` at checkout (with automatic wallet refund upon order cancellation).
   - Admins can issue goodwill wallet credits (`creditAmount`) when updating/resolving support tickets in `HelpService`.
3. **Order Item Substitution / Skip**: Store managers can substitute or remove an out-of-stock item on `PLACED`/`CONFIRMED` orders via `PATCH /api/orders/{id}/substitute`, recalculating totals and notifying the customer in real time instead of cancelling the whole order.
4. **Store Verification & Admin Audit Trail**: Admins can toggle `verified` status on stores and inspect immutable `AdminAuditLog` entries at `GET /api/admin/audit-logs`.
