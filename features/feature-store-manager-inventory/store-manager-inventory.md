# Store Manager Stores and Inventory

## Goal

Support manager onboarding, multiple manager-owned stores, and store-specific
product inventory.

## Behavior and API contract

- Store creation uses `POST /api/stores` and persists the authenticated
  manager's ID as owner.
- A manager can create any number of stores.
- Provide an authenticated manager-scoped endpoint returning all stores owned
  by the current manager; do not accept a manager ID from the client.
- Product reads use `GET /api/stores/{storeId}/products`.
- Product creation uses `POST /api/products`, including `storeId`, name,
  category, price, stock, and unit.
- Validate ownership for every store/product mutation. The category and stock
  model remains compatible with existing public catalog and order APIs.

## Acceptance criteria

- A manager can retrieve multiple owned stores and cannot list another
  manager's stores.
- A manager can only create products for their own stores.
- Product quantity, unit, and price persist and are returned by existing
  product APIs.
