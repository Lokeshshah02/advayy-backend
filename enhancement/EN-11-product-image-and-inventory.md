# EN-11: Product image and inventory

## Scope

- Add authenticated image uploads stored in MongoDB GridFS and public image
  retrieval.
- Persist positive `unitQuantity` independently of the whole-number stock
  count, preserving compatibility for existing products.

## Verification

- Service tests cover supported content, mismatched signatures, oversized
  files, and pack quantity persistence.
- An integration test uploads an image, retrieves it through its public URL,
  and removes the temporary GridFS file.
- `mvnw.cmd -B test` passed (13 tests).
