# Feature: Admin Control Center & Platform Analytics APIs

- Feature ID: `F-38`
- Target Area: `advayy-backend`
- Status: In Progress

## Goal

Expose secure `ADMIN`-only endpoints powering the **Advayy Command** (`advayy-admin`) web portal with full visibility and operational control over platform metrics, dashboards, users, deleted profiles, orders (success/failure/pending breakdown), stores, products, deliveries, and role help shortcuts.

## Scope

1. **Role & Account Security:**
   - Add `ADMIN` to `UserRole`; reject `ADMIN` in public `/api/auth/signup`.
   - Seed initial Admin user via configurable environment variables (`ADVAYY_ADMIN_EMAIL` / `ADVAYY_ADMIN_PASSWORD`) in `DatabaseSeeder` if absent.
2. **Deleted Profile Archiving (`deleted_profiles` collection):**
   - Archive user snapshots (`originalUserId`, `name`, `email`, `phone`, `role`, `accountCreatedAt`, `deletedAt`, `deletedBy`, `reason`, `ownedStoresCount`, `ordersCount`) whenever an account is deleted via self-service `DELETE /api/auth/account` or Admin deletion.
3. **Admin Analytics & Management Endpoints (`/api/admin/**`):**
   - `GET /api/admin/dashboard`: Aggregated KPI metrics, order outcome buckets (successful `DELIVERED`, failed `CANCELLED` / failed payments, active pending states), payment method & pickup splits, 14-day daily trend series, top stores, category breakdown, low-stock alerts, and rider fulfillment analytics.
   - `GET /api/admin/users`, `PATCH /api/admin/users/{id}/role`, `DELETE /api/admin/users/{id}`
   - `GET /api/admin/deleted-profiles`
   - `GET /api/admin/orders`, `PATCH /api/admin/orders/{id}/status`
   - `GET /api/admin/stores`, `PATCH /api/admin/stores/{id}/status`, `DELETE /api/admin/stores/{id}`
   - `GET /api/admin/products`, `PATCH /api/admin/products/{id}`, `DELETE /api/admin/products/{id}`
   - `GET /api/admin/deliveries`
   - `GET /api/admin/complaints`, `PATCH /api/admin/complaints/{id}` (full ticket triage, status transitions, and resolution notes)
