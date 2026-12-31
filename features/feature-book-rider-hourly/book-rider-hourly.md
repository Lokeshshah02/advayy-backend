# Feature: Hourly Delivery Partner Booking for Bulk Orders (₹200/hr)

- Feature ID: `F-39`
- Target Area: `advayy-backend`
- Status: Completed

## Goal

Allow Store Managers to hire/book a Delivery Partner for dedicated hourly shifts (1 hr = ₹200, 2 hrs = ₹400, etc., up to 8 hrs) specifically to handle bulk store order dispatches, with live Rider acceptance/fair-skip queues, shift extension, bulk dispatch tracking, and Admin analytics.

## Scope

1. `RiderBooking` MongoDB entity (`rider_bookings` collection) & `RiderBookingStatus` enum (`REQUESTED`, `ACCEPTED`, `ACTIVE`, `COMPLETED`, `CANCELLED`).
2. Transparent fixed pricing: `HOURLY_RATE_INR = 200.0`, `totalPrice = durationHours * 200.0`.
3. Endpoints under `/api/rider-bookings`:
   - `POST /api/rider-bookings` (`STORE_MANAGER`): Create an hourly shift booking (1–8 hrs, now or scheduled start, expected bulk orders, vehicle preference, notes). Broadcasts to `role:DELIVERY_PARTNERS` via Socket.IO & notifications.
   - `GET /api/rider-bookings/manager` (`STORE_MANAGER`): List bookings for stores managed by caller.
   - `PATCH /api/rider-bookings/{id}/extend` (`STORE_MANAGER`): Add `1–4` extra hours (`+₹200/hr`).
   - `PATCH /api/rider-bookings/{id}/dispatch-count` (`STORE_MANAGER` or assigned `DELIVERY_PARTNER`): Track bulk orders dispatched during shift.
   - `PATCH /api/rider-bookings/{id}/status` (`STORE_MANAGER` / assigned `DELIVERY_PARTNER` / `ADMIN`): Transition `ACCEPTED -> ACTIVE -> COMPLETED` (with 4-digit check-in PIN support) or `CANCELLED`.
   - `GET /api/rider-bookings/available` (`DELIVERY_PARTNER`): List open `REQUESTED` shifts not yet skipped by caller.
   - `GET /api/rider-bookings/driver` (`DELIVERY_PARTNER`): List partner's accepted/active/completed hourly shifts + earnings summary.
   - `POST /api/rider-bookings/{id}/accept` (`DELIVERY_PARTNER`): Atomically accept shift (guards against overlapping active/accepted shifts).
   - `POST /api/rider-bookings/{id}/reject` (`DELIVERY_PARTNER`): Skip shift fairly without closing it for other riders.
4. Admin Analytics & Control extensions (`/api/admin/dashboard` + `/api/admin/rider-bookings` + `PATCH /api/admin/rider-bookings/{id}/status`).
