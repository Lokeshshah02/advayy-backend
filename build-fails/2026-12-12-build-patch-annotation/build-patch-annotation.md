# Build failure: unresolved `PATCH` annotation

- Date: 2026-12-12
- Project: `advayy-backend`
- Context: Render Docker image build, Maven compile stage

## Log or error description

The Docker build failed during `mvn -B -DskipTests package`. The compiler reported six `cannot find symbol` errors for class `PATCH` in five controller files: `DeliveryController`, `NotificationController` (two mappings), `OrderController`, `ProductController`, and `StoreController`.

## Root cause

The committed controller source used `@PATCH(...)`. Spring MVC does not provide an annotation with that name; the Spring mapping annotation is `@PatchMapping(...)`.

## Fix attempts

### Attempt build fix 1

- Replaced the six invalid `@PATCH` annotations with `@PatchMapping` in the five affected controllers.
- Validation: `mvnw.cmd -B clean -DskipTests package` succeeded and compiled all 51 main source files.
- Docker image build still needs verification on Render because Docker is not installed in the local environment.
