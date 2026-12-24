# Product images and pack quantity

## Goal

Provide reusable backend image storage for product images and persist the
sellable amount per product independently from inventory count.

## Behavior

- Accept authenticated image uploads as multipart requests.
- Store uploaded files in MongoDB GridFS through a reusable file storage
  service, validate supported image content and enforce an upload-size limit.
- Provide a public read endpoint for catalog image URLs so customer clients can
  display product photos without authentication.
- Persist a positive numeric `unitQuantity` on products in addition to the
  existing unit and whole-number stock count.
- Treat stock as the count of sellable packs; keep order/cart quantities as
  counts of those packs.
- Remain compatible with existing product documents that lack pack quantity.

## API contract

- Authenticated multipart upload endpoint returns a stable public image URL.
- Product create/update requests may include `unitQuantity` and retain existing
  stock and unit fields.
- Product search responses include `unitQuantity` so clients can show price per
  pack.

## Acceptance criteria

- Uploaded image content persists in GridFS and is served by its URL.
- Upload validation failures are reported explicitly.
- Product `unitQuantity` and stock count persist and are returned separately.
- Existing products without pack quantity remain readable.
