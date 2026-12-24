# Role-Based Sign-Up and Sign-In

## Goal

Support the mobile sign-up and sign-in experience for Customer, Store Manager,
and Delivery Partner roles using the existing JWT authentication API.

## Behavior and API contract

- `POST /api/auth/signup` accepts name, email, phone, password, and a
  `UserRole` (`USER`, `STORE_MANAGER`, or `DELIVERY_PARTNER`).
- `POST /api/auth/login` accepts email and password.
- Registration requires a password of at least eight characters.
- Successful responses include a JWT and safe user profile fields; passwords
  must never be returned.
- Role authorization continues to be enforced by the server, not trusted from
  client-side navigation alone.
- The mobile app starts store onboarding after a Store Manager registers.

## Acceptance criteria

- All supported enum roles can register and sign in.
- Authentication errors are returned without leaking password or token data.
- Manager-only routes continue to require a valid manager JWT.
