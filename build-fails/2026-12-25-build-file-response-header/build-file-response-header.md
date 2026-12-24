# Backend compilation failure: image response header

- Date: 2026-12-25
- Description: Compilation failed because the configured Spring `HttpHeaders`
  version does not define `X_CONTENT_TYPE_OPTIONS`.
- Root cause: The response used a header constant unavailable in the project's
  Spring version.

## Fix attempts

1. Replaced the unavailable constant with the standard literal header name
   `X-Content-Type-Options`.

## Validation

- `mvnw.cmd -B test`: passed after the fix.
- Final backend suite: 13 tests passed, 0 failures.
