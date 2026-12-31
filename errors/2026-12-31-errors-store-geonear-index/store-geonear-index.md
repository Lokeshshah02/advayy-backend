# Store $geoNear Missing 2dsphere Index Error (Error 291)

- Date: 2026-12-31
- Description: Immediately after signing in on the Render-backed release APK, `GET /api/stores/nearby` failed with MongoDB error `291 (NoQueryExecutionPlans)` on `$geoNear` (`ns = advayy.stores`).
- Root cause: Spring Boot 3 disables `spring.data.mongodb.auto-index-creation` by default (`false`). If the `2dsphere` geospatial index on `stores.location` was not yet created (or was recreated/dropped in MongoDB Atlas), `StoreRepository.findByLocationNear` threw `DataAccessException` without recovery or fallback. Enabling `auto-index-creation=true` globally also risks `IndexOptionsConflict` (error 85) if `location_2dsphere` already exists under a different name.

## Fix attempts

1. Added `MongoIndexConfig` (`ApplicationReadyEvent` listener) to resolve and ensure declared `@Indexed` and `@GeoSpatialIndexed` indexes across `@Document` entities (`Store`, `DeliveryRequest`, `User`, etc.) per-index safely at startup without failing on pre-existing equivalent indexes, sharing `ensureStoreLocationIndex` with `DatabaseSeeder`.
2. Updated `StoreService.getNearbyStores` to self-heal a missing `2dsphere` index via `MongoTemplate` on `DataAccessException` and fall back gracefully to sorted Haversine filtering (`GeoUtils.calculateDistanceKm`) if `$geoNear` remains unavailable, plus unit test coverage in `StoreServiceTest`.

## Validation

- `.\mvnw.cmd -B clean test` (with local MongoDB on `27017` and `ADVAYY_SOCKETIO_PORT=19092`): `Tests run: 56, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).
