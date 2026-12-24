# Nearby Store Discovery

## Goal

Support radius-based customer map discovery with enough store and product
presentation data for mobile detail panels.

## API contract and data

- `GET /api/stores/nearby` accepts latitude, longitude, and radius in
  kilometers and returns stores within that radius.
- Store responses include rating, address, location, and image URLs while
  remaining compatible with existing records containing only `image`.
- `GET /api/stores/{storeId}/products` returns each product's image, price,
  stock, availability, and optional rating.
- Ensure the MongoDB 2dsphere index exists for store location queries, including
  databases that were populated before this feature.
- Demo store images and sample product ratings are illustrative seed data, not
  verified customer ratings.

## Acceptance criteria

- Nearby queries execute with an existing populated MongoDB database.
- Returned stores are bounded by the requested radius.
- Existing documents without image arrays or product ratings remain readable.
- Demo data supplies multiple store images and example product ratings.
