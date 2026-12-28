# Product search regex escaping error

- Date: 2026-12-29
- Description: Searching nearby products via `GET /api/products/search` could
  fail with a MongoDB regex syntax error when queries contained special regex
  characters or execute an unrestricted regex on whitespace-only queries.
- Root cause: `ProductService.searchProductsNearby` forwarded the raw `q` query
  parameter straight into `ProductRepository.searchProductsInStores`, which
  uses MongoDB `$regex` without escaping metacharacters or short-circuiting blank
  queries.

## Fix attempts

1. Trimmed incoming search terms in `ProductService.searchProductsNearby`,
   returning an empty list immediately for blank queries.
2. Added `escapeRegex` in `ProductService` to escape regex metacharacters
   before querying MongoDB, plus unit test coverage in
   `ProductServiceUnitQuantityTest`.

## Validation

- `.\mvnw.cmd -B test` passed (`Tests run: 25, Failures: 0, Errors: 0, Skipped: 0`).
