# Feature: Store Ratings & Post-Delivery Customer Reviews (`feature-ratings-reviews`)

## Summary
Allow customers to submit ratings (1–5 stars) and reviews for delivered orders, updating the store's aggregate rating and review count and exposing reviews on the store details view.

## Backend Design
- **Models & DTOs**:
  - `Review` `@Document(collection = "reviews")`: `id`, `orderId` (indexed unique), `storeId` (indexed), `userId`, `userName`, `rating` (1–5), `comment`, `createdAt`.
  - `ReviewRequest`: `@NotBlank orderId`, `@Min(1) @Max(5) Integer rating`, `comment`.
  - `Order`: add `reviewed` (`boolean`) and `customerRating` (`Integer`).
  - `Store`: ensure `rating` and `totalReviews` update cleanly from persisted reviews.
- **Service & Controller (`ReviewService`, `ReviewController`)**:
  - `POST /api/reviews` (`USER`): verifies order belongs to user, status is `DELIVERED`, and has not already been reviewed; persists review, updates `Order`, recalculates `Store.rating` / `Store.totalReviews`, and notifies manager.
  - `GET /api/stores/{storeId}/reviews` (Public `GET` permitAll in `SecurityConfig`): returns store reviews sorted newest first.
