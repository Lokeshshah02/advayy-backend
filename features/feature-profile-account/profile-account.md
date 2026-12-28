# Profile and Sign-Out

## Goal

Support the mobile profile screen, profile editing, and sign-out behavior
without exposing credentials.

## Behavior

- Authentication responses provide the safe account fields required for the
  profile screen: name, email, phone, role, and avatar.
- `GET /api/auth/profile` returns a safe profile DTO and must not serialize the
  persisted `User` entity.
- `PATCH /api/auth/profile` lets any authenticated user (`USER`,
  `STORE_MANAGER`, `DELIVERY_PARTNER`) update their display name and avatar URL
  (reusing `/api/files` GridFS image uploads) and returns the updated safe
  `UserProfileResponse`.
- The mobile client signs out by discarding its bearer token; the backend uses
  stateless JWT authentication.
- Profile data and authentication responses must not expose the stored password
  hash or the bearer token except in the dedicated authentication response.

## Acceptance criteria

- Profile fields can be rendered from sign-up/sign-in responses.
- Any authenticated role can update their name and avatar via
  `PATCH /api/auth/profile` and see persisted changes on subsequent fetches.
- Protected APIs reject requests after the client discards its token.
- No profile response returns the password hash.
