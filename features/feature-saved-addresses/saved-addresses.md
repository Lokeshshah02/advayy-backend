# Feature: Saved Delivery Addresses & Drop-Off Notes

## Goal

Allow customers to save multiple labeled delivery addresses (`Home`, `Work`,
etc.) with drop-off notes and include those notes on placed delivery orders.

## Backend Scope

- Extend `Address` with optional `id`, `label`, and `deliveryNote`.
- Persist `savedAddresses` on `User` and expose `GET /api/users/addresses`,
  `POST /api/users/addresses`, and `DELETE /api/users/addresses/{addressId}`.

## Acceptance Criteria

- Customers can save, list, and delete labeled addresses with delivery notes.
- Saved addresses default `country` to `India` when omitted.
