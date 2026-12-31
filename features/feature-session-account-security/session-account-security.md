# Feature: Account Security, Profile Phone & Store Delete (`feature-session-account-security`)

## Summary
Add editable profile phone/coordinates, change-password and forgot/reset-password endpoints, account deletion, and safe manager store deletion.

## Backend Design
- **Auth (`UpdateProfileRequest`, `ChangePasswordRequest`, `ForgotPasswordRequest`, `ResetPasswordRequest`, `AuthService`, `AuthController`)**:
  - Extend `PATCH /api/auth/profile` with optional validated `phone`, `latitude`, `longitude`.
  - Add `POST /api/auth/change-password`: verifies `currentPassword` via `PasswordEncoder` and updates encoded password (>= 8 chars).
  - Add `POST /api/auth/forgot-password` & `POST /api/auth/reset-password`: stores time-bound reset code (`passwordResetCode`, `passwordResetExpiresAt` on `User`) without exposing secrets on arbitrary lookups; validates reset code & updates encoded password cleanly.
  - Add `DELETE /api/auth/account`: deletes the authenticated user's account once verified.
- **Stores (`StoreService`, `StoreController`)**:
  - Add `DELETE /api/stores/{id}` (`STORE_MANAGER`): verifies store ownership, blocks deletion if non-terminal orders (`PLACED`, `CONFIRMED`, `PACKED`, `READY_FOR_PICKUP`, `OUT_FOR_DELIVERY`) exist, and deletes store safely.
