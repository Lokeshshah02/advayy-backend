# Feature: Delivery Live Location Sharing (`feature-delivery-live-location-sharing`)

## Summary
Allow the delivery partner to publish live GPS coordinates during an active delivery so the customer's order tracking card displays how far away their partner is and recent coordinate updates.

## Backend Design
- **Model & DTO updates**:
  - `DeliveryRequest`, `DeliveryResponse`, `Order`, `OrderResponse`: add `driverLatitude` (`Double`), `driverLongitude` (`Double`), and `driverLocationUpdatedAt` (`Instant`).
- **Endpoint & Service**:
  - `PATCH /api/deliveries/{id}/location` (accepting `{ latitude, longitude }` body or query params `latitude`, `longitude`; let's support JSON body `@RequestBody GeoLocationRequest` or `Map<String, Double>` cleanly, let's check existing DTOs) -> `DeliveryService.updateDeliveryLocation(requestId, latitude, longitude, driverId)`.
  - Verifies the authenticated driver matches `deliveryPartnerId`, rejects terminal `DELIVERED` requests, updates `DeliveryRequest` & synced `Order`, and broadcasts location metadata via `SocketIOService`.
