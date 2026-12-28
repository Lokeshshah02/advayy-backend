# EN-13: Editable user profile

## Scope

- Add `UpdateProfileRequest` and `PATCH /api/auth/profile` in `AuthController`
  and `AuthService` so any authenticated user (`USER`, `STORE_MANAGER`,
  `DELIVERY_PARTNER`) can update their display name and avatar URL.
- Validate trimmed display names (2–100 characters) and avatar URLs
  (`/api/files/...` or `http(s)://...`, with blank values clearing the avatar).
- Reuse existing `/api/files` GridFS image upload endpoints for profile photos
  and return safe `UserProfileResponse` DTOs without exposing password hashes.

## Verification

- `.\mvnw.cmd -B test` passed (all unit and Spring Boot integration tests,
  including `AuthServiceProfileTest`).
