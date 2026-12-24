# Product Search and Stock-Aware Cart

## Goal

Provide the mobile product-search flow with nearby product results and reliable
stock/availability data for client-side quantity limits.

## API contract

- `GET /api/products/search` accepts `q`, `latitude`, `longitude`, and
  `radius` (kilometers).
- Each result includes product ID, name, description, price, image, unit,
  stock, availability, and matching store metadata.
- The mobile client prevents a cart quantity from exceeding returned stock.

## Scope

- The cart is client-side for this feature; the backend does not reserve or
  decrement stock when a customer adds an item.
- Checkout and order creation must revalidate stock server-side and are outside
  this feature's scope.

## Acceptance criteria

- Search results include the stock and availability needed by the client.
- Unavailable or zero-stock products cannot be added through the client flow.
- No cart operation mutates backend inventory.
