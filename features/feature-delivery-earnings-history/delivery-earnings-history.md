# Feature: Delivery Earnings & Trip History (`feature-delivery-earnings-history`)

## Summary
Expose completed trip earnings, total completed deliveries, total distance covered, and recent completed delivery entries for authenticated delivery partners, filterable by timeframe (`Today`, `Last 7 Days`, `All Time`).

## Backend Design
- **DTO (`DeliveryHistoryResponse`)**:
  - `totalDeliveries` (`int`)
  - `totalEarnings` (`double`)
  - `totalDistanceKm` (`double`)
  - `trips` (`List<DeliveryResponse>`)
- **Service (`DeliveryService.getDeliveryHistory(driverId, days)`)**:
  - Queries `DeliveryRequestRepository.findByDeliveryPartnerIdOrderByAssignedAtDesc(driverId)`.
  - Filters to `DeliveryStatus.DELIVERED`.
  - When `days > 0`, computes `Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS)` and filters completed trips whose `deliveredAt` (fallback `assignedAt`) is at or after `cutoff`.
- **Endpoint (`DeliveryController`)**:
  - `GET /api/deliveries/history?days=0|1|7` -> returns `DeliveryHistoryResponse`.
