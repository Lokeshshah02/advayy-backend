# Feature: Real-Time Socket.IO Security & Notification Unread Count (`feature-realtime-socket-notifications`)

## Summary
Harden Socket.IO authentication and live tracking accuracy, and expose a lightweight unread-notification count endpoint for all user roles.

## Backend Design
- **Socket.IO (`SocketIOService`)**:
  - Authenticate socket handshakes using JWT (`token` query parameter validated via `JwtTokenProvider`) and derive `userId` / `role` from the verified user record rather than trusting unauthenticated client parameters.
  - Disable the legacy fixed-coordinate GPS simulation (`triggerLiveLocationSimulation`) so live delivery coordinates (`PATCH /api/deliveries/{id}/location`) and 4-digit PIN verification control delivery tracking and completion.
  - Guard `join_order` / `update_location` events so only authorized participants trigger broadcasts cleanly.
- **Notifications (`NotificationService` & `NotificationController`)**:
  - Add `GET /api/notifications/unread-count` returning `{ unreadCount }` for the authenticated user (`User`, `StoreManager`, or `DeliveryPartner`).
