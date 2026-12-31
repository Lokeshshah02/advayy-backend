# Feature: Role-Based Help Center & Shortcut Instructions

- Feature ID: `F-37`
- Target Area: `advayy-backend`
- Status: In Progress

## Goal

Provide structured, role-specific Help Instructions and Quick Shortcut actions served dynamically from the backend (`GET /api/help`), plus management endpoints (`POST /api/help/shortcuts`, `PATCH /api/help/shortcuts/{id}`, `DELETE /api/help/shortcuts/{id}`) so Admins and Store Managers can add or update shortcuts without releasing a new app binary.

## Scope

1. `HelpGuide` MongoDB entity (`help_guides` collection) supporting:
   - `targetRole`: `USER`, `STORE_MANAGER`, `DELIVERY_PARTNER`, `ADMIN`
   - `type`: `INSTRUCTION` | `SHORTCUT`
   - `title`, `summary`, `steps`, `category`, `shortcutLabel`, `shortcutAction`, `sortOrder`, `active`
2. REST Endpoints under `/api/help`:
   - `GET /api/help`: Fetches active help instructions and shortcut instructions tailored to the caller's role (or an optional `?role=` query parameter), plus a structured chatbot roadmap object (chatbot is not implemented yet).
   - `GET /api/help/all`: Admin view listing all help entries across roles (including inactive items).
   - `POST /api/help/shortcuts`: Adds a new help instruction or quick shortcut instruction (`ADMIN` for any role, `STORE_MANAGER` for store/customer guides).
   - `PATCH /api/help/shortcuts/{id}` & `DELETE /api/help/shortcuts/{id}`: Admin update, toggle, and removal.
3. **Support Complaints & Ticket Tracking (`help_tickets` collection):**
   - `HelpTicket` model supporting `userId`, `userRole`, `ticketNumber`, `category`, `priority`, `subject`, `description`, `relatedOrderId`, `relatedStoreId`, `status` (`OPEN`, `IN_REVIEW`, `RESOLVED`, `CLOSED`), `adminNote`, `resolvedAt`.
   - `POST /api/help/complaints` — Authenticated Customer, Store Manager, or Delivery Partner raises a complaint.
   - `GET /api/help/complaints/my` — Caller tracks their submitted complaints and Admin resolution notes.
4. Automatic seeding of default instructions and shortcuts for Customer, Store Manager, and Delivery Partner roles if `help_guides` is empty.

## Future Chatbot Integration Effort Estimate

Chatbot functionality is intentionally deferred for now and surfaced as a roadmap notice:
- **Phase 1 — Rule-Based Intent Search & Order Lookup (2–3 dev days):** Keyword/tag scoring over `help_guides` plus read-only order/delivery status lookup cards inside chat bubbles.
- **Phase 2 — Role-Scoped LLM / RAG Assistant (4–5 dev days):** Backend chat orchestrator calling a hosted LLM with tool-calling restricted to the authenticated user's orders/stores, prompt-injection guards, PII masking, and rate limiting.
- **Phase 3 — Escalation, Telemetry & Regional Language Support (2–3 dev days):** Unresolved-query tracking in Admin Analytics, support ticket handoff, and Hindi/regional response templates.
- **Total Estimated Effort:** ~8–11 engineering days.
