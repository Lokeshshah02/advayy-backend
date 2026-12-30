# Feature: Product Discount Pricing & Validation

## Goal

Validate optional `discountPrice` values when Store Managers create or update
products so deal badges and effective prices stay accurate across customer search
and checkout.

## Backend Scope

- `ProductService.createProduct` and `ProductService.updateProduct` reject
  negative `discountPrice` values or `discountPrice >= price` with an explicit
  `IllegalArgumentException`.

## Acceptance Criteria

- Creating or updating a product with a valid `0 <= discountPrice < price`
  succeeds.
- Invalid discount prices (`discountPrice < 0` or `discountPrice >= price`) are
  rejected cleanly.
