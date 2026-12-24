# Paste support for form inputs

## Goal

Support the mobile app's explicit clipboard-paste action for common form values
such as email addresses.

## Scope

- Client-side behavior only. The backend receives the same validated request
  values as before.
- No clipboard content is stored, logged, or read by the backend.

## Acceptance criteria

- Pasting a copied email into the mobile auth form requires no backend changes.
