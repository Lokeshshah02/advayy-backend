# Feature: Favorite Stores & Restock Watchlist Notifications

## Goal

Persist each customer's favorite stores and out-of-stock product watchlist,
and automatically notify watching customers when a Store Manager restocks or
re-enables a watched item.

## Backend Scope

- Extend `User` with `favoriteStoreIds` and `watchlistProductIds`.
- Expose `/api/users/preferences`, `/api/users/favorites/stores/{storeId}`
  (`POST` / `DELETE`), and `/api/users/watchlist/{productId}` (`POST` / `DELETE`).
- Add `NotificationType.PRODUCT_RESTOCKED` and trigger restock notifications in
  `ProductService` when a previously unavailable/zero-stock item becomes
  available with `stock > 0`.

## Acceptance Criteria

- Authenticated users can toggle favorite stores and product watchlist items.
- Restocking or re-enabling a watched product notifies watchers and clears the
  triggered watch entry.
