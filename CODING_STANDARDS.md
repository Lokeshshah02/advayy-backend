# Advayy Backend Coding Standards (`advayy-backend`)

These standards govern all Java / Spring Boot development in the `advayy-backend` repository (Java `17`, Spring Boot `3.5.x`, MongoDB, Socket.IO). Read and follow them alongside [../.github/copilot-instructions.md](../.github/copilot-instructions.md) before implementing any new feature, enhancement, or bug fix.

---

## 1. Reuse-First & Shared Helper Mindset

- **Think reusable first**: Before writing new business calculations, notification payloads, distance formulas, validation checks, ownership guards, or response mappers, check existing `service/`, `dto/`, and utility methods.
- **Extract shared logic cleanly**:
  - Do not copy-paste ownership/role checks, distance formulas (e.g., `calculateDistance`), PIN/code generation, or response mapping across controllers or services—reuse or extract a single private/shared helper.
  - Reuse `ApiResponse(boolean success, String message[, Object data])` as the standard HTTP envelope across all REST endpoints.
  - Reuse existing domain services (`NotificationService`, `SocketIOService`, `StoreService`, `FileStorageService`) instead of injecting repositories across unrelated domains when a service method already owns that concern.

---

## 2. Layered Package Structure

Follow strict separation of concerns under `src/main/java/com/advayy/backend/`:

- `controller/` — HTTP routing (`@RestController`, `@RequestMapping("/api/...")`), role guards (`@PreAuthorize`), extracting the authenticated `User` (`authService.getCurrentUser()` / `@AuthenticationPrincipal`), calling services, mapping entities to response DTOs, and returning `ResponseEntity<ApiResponse>`. Keep controllers free of database queries and business rules.
- `service/` — Core business logic, transactional coordination (`@Transactional`), cross-entity validation, ownership/authorization enforcement, notifications, and Socket.IO broadcasts.
- `repository/` — Spring Data `MongoRepository` interfaces with declarative query methods only.
- `model/` — `@Document` MongoDB entities and domain `enum`s (`OrderStatus`, `DeliveryStatus`, `NotificationType`, `Role`, etc.).
- `dto/request/` & `dto/response/` — Explicit request payloads (with Jakarta `@Valid` annotations where applicable) and safe response projections so internal fields (passwords, internal flags, raw Mongo internals) never leak over HTTP.
- `config/` & `security/` — Security filter chain, JWT auth, Mongo/Socket.IO/CORS configuration.
- `src/test/java/com/advayy/backend/` — JUnit 5 + Mockito service/DTO tests (`*Test.java`) and context tests (`BackendApplicationTests.java`).
- `features/`, `enhancement/`, `errors/`, `build-fails/` — Mandatory lifecycle documentation per [.github/copilot-instructions.md](../.github/copilot-instructions.md).

---

## 3. Code Splitting & Method Design

- **Focused methods**: Keep service and controller methods small and cohesive with early validation and guard clauses (fail fast with clear exceptions before mutating state).
- **Explicit error semantics**:
  - Invalid client arguments or unsupported transitions -> `IllegalArgumentException` or `IllegalStateException`.
  - Cross-user/unauthorized access -> `SecurityException` (always verify `driverId`, `managerId`, or `userId` owns the target entity before updating it).
  - Return clean `ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()))` or let global exception handlers translate consistently without leaking stack traces.
- **DTO mapping**: Map entities to response DTOs in dedicated mapper helpers (e.g., `mapToDeliveryResponse(...)`) so list, detail, and mutation endpoints stay consistent and DRY.

---

## 4. Naming Conventions

| Entity | Convention | Examples |
| :--- | :--- | :--- |
| Packages | Lowercase singular nouns | `controller`, `service`, `repository`, `model`, `dto.request`, `dto.response` |
| Classes | `PascalCase` suffixed by layer | `DeliveryController`, `DeliveryService`, `DeliveryRequestRepository`, `DeliveryHistoryResponse` |
| Enums & Enum values | `PascalCase` type, `UPPER_SNAKE_CASE` constants | `DeliveryStatus.IN_TRANSIT`, `NotificationType.DELIVERY_ALERT` |
| Methods & variables | `camelCase`, verb-noun methods | `getDeliveryHistory`, `sendDeliveryAlert`, `updateDeliveryLocation` |
| Timestamps & IDs | `Instant` for timestamps (`createdAt`, `updatedAt`, `deliveredAt`), `String` IDs | `Instant driverLocationUpdatedAt` |
| REST endpoints | Plural resource paths under `/api/<resource>` | `GET /api/deliveries/requests`, `PATCH /api/deliveries/{id}/location`, `POST /api/deliveries/{id}/alert` |
| Unit tests | `<TargetClass><Scope>Test.java` | `DeliveryServicePickupTest.java`, `OrderServiceTest.java` |

---

## 5. Java & Spring Boot Style Standards

- **Lombok idioms**: Use `@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor` consistently on models and DTOs, and `@Slf4j` on services needing structured logging.
- **Null & bounds safety**: Check incoming nullable numbers/strings (`latitude != null && Double.isFinite(...)` and coordinate range `[-90, 90]` / `[-180, 180]`), trim user-supplied codes/queries, and handle optional addresses/null fields safely.
- **State synchronization**: When one workflow updates multiple entities (e.g., `DeliveryRequest` updates `Order` status, partner name, or live driver coordinates), perform both mutations in a `@Transactional` service method and emit the matching Socket.IO/Notification events right after persistence.
- **Security & secrets**:
  - Never hardcode database URIs, JWT secrets, or API keys in source, docs, or commits.
  - Keep local environment overrides out of commits (e.g., never commit local-only `application.properties` tweaks).
  - Always enforce `@PreAuthorize` on protected controllers plus entity-level ownership checks in services.

---

## 6. Testing & Verification Before Commit

- **Unit test every new service behavior**: Use `@ExtendWith(MockitoExtension.class)` tests covering happy paths, edge cases (window filters, coordinate bounds, PIN mismatches), and authorization failures.
- **Clean build requirement**: Before committing or pushing backend changes, run:
  ```powershell
  .\mvnw.cmd -B clean test
  ```
  Verify `Tests run: ..., Failures: 0, Errors: 0, Skipped: 0` and `BUILD SUCCESS` with local MongoDB running on `27017` so `BackendApplicationTests` also passes.
