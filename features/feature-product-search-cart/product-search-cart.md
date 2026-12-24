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
- Order creation revalidates stock and accepts one store per order.
- Orders may be marked for customer pickup; these orders have no delivery fee
  and must never create a delivery-partner request.
- Delivery orders require a delivery address and retain the standard delivery
  fee.

## Acceptance criteria

- Search results include the stock and availability needed by the client.
- Unavailable or zero-stock products cannot be added through the client flow.
- No cart operation mutates backend inventory.
- Pickup orders never enter the delivery-partner request flow.
