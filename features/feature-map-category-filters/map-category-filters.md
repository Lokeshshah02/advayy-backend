# Feature: Nearby Store Categories for Map Filtering

## Goal

Include each store's assigned category IDs in `NearbyStoreResponse` returned by
`GET /api/stores/nearby` so the mobile map can filter pins by store category.

## Backend Scope

- Add `List<String> categories` to `NearbyStoreResponse` and populate it in
  `NearbyStoreResponse.from(Store)` (defaulting `null` to `List.of()`).

## Acceptance Criteria

- `GET /api/stores/nearby` returns `categories` for every nearby store.
