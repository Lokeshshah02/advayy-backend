# Store Manager Stores and Inventory

## Goal

Support manager onboarding, multiple manager-owned stores (including multiple
store images and country/state/city address fields), store analytics, and
store-specific product inventory.

## Behavior and API contract

- Store creation uses `POST /api/stores` and persists the authenticated
  manager's ID as owner, along with `images` (list), primary `image`, and
  address (`country` defaulting to `"India"`).
- A manager can create any number of stores.
- Provide `GET /api/stores/manager/all` and `GET /api/stores/manager/analytics`
  scoped to the authenticated manager; do not accept a manager ID from the
  client.
- Product reads use `GET /api/stores/{storeId}/products`.
- Product creation uses `POST /api/products`, including `storeId`, name,
  category, price, stock, and unit.
- Validate ownership for every store/product mutation. The category and stock
  model remains compatible with existing public catalog and order APIs.

## Acceptance criteria

- A manager can retrieve multiple owned stores, multiple store images and
  country/state/city address fields persist, and managers cannot list another
  manager's stores.
- Manager analytics aggregate revenue, order counts, product counts, and
  low-stock alerts scoped to the authenticated manager's stores.
- A manager can only create products for their own stores.
- Product quantity, unit, and price persist and are returned by existing
  product APIs.
