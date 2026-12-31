# Enhancement EN-35: Controller Integration Verification

## Summary
Add MockMvc controller tests covering validation, request mapping, query parameter handling, and response envelopes for newer endpoints across `ReviewController`, `DeliveryController`, `UserPreferencesController`, `StoreController`, and `AuthController`.

## Scope
- `src/test/java/com/advayy/backend/controller/NewEndpointsControllerTest.java` using standalone `MockMvcBuilders` with mocked domain services and authenticated `SecurityContextHolder` principals.
