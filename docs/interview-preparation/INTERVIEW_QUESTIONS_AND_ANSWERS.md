# Field Service — Interview Questions and Answers

Code-grounded Q&A for Milestone 7 / API `0.7.0`. Prefer citing paths when answering live.

---

### 1. What is Field Service?
**A:** A portfolio MVP for scheduling, dispatch, and job execution for maintenance/repair/installation businesses — Next.js dispatch web, FastAPI+Postgres API, KMP Android for technicians, customer status links, confirm-gated AI including Service Memory. No paid APIs.

### 2. What milestone and API version is current?
**A:** Milestone **7**, API version **`0.7.0`** (`backend/app/main.py`, README).

### 3. Which ports does local demo use and why?
**A:** Postgres **5434**, API **8003**, web **3003** — avoids clashes with sibling portfolio products.

### 4. What does Docker Compose run?
**A:** PostgreSQL 16 only (`docker-compose.yml`). API and web run on the host.

### 5. How is multi-tenancy implemented?
**A:** `organization_id` on business entities (`OrganizationScopedMixin`). Queries filter by the authenticated user’s org; cross-tenant access returns **404**.

### 6. What roles exist?
**A:** `admin`, `dispatcher`, `technician` (`models/enums.py` `UserRole`).

### 7. How does login work?
**A:** `POST /api/v1/auth/demo-login` verifies PBKDF2 password hash, rate-limits by IP, returns HMAC-signed access token via `create_access_token` (`api/v1/auth.py`, `core/security.py`).

### 8. What does a staff access token look like?
**A:** Opaque string `fs1.{b64url payload}.{b64url HMAC-SHA256}`. Clients must not parse it. Legacy unsigned demo tokens are rejected.

### 9. Is there a refresh token?
**A:** No. TTL defaults to **240** minutes (`ACCESS_TOKEN_EXPIRE_MINUTES`); user re-logins.

### 10. How are passwords stored?
**A:** PBKDF2-SHA256 with 120_000 iterations, format `pbkdf2_sha256$iters$salt$hex`. Legacy 3-part hashes still verify.

### 11. How does technician access control work (M7)?
**A:** `require_work_order_access` — dispatchers/admins full org; technicians only if they are the **latest** assignment’s technician; otherwise not_found. Helpers in `services/permissions.py`.

### 12. What may a technician PATCH on a work order?
**A:** Only `status` and `base_updated_at` (`tech_allowed_update_fields`). Other fields → `forbidden_fields` bad request.

### 13. Are labor rates visible to technicians?
**A:** No — `redact_financial_for_user` nulls estimate/labor for techs; parts hide `unit_cost`.

### 14. How does schedule overlap detection work?
**A:** `find_overlapping_work_orders` compares fully specified windows for the same technician among active statuses. Response includes `overlap_warning` + IDs. Assignment is **not** blocked (`services/overlap.py`).

### 15. Why warn instead of block overlaps?
**A:** Dispatchers may intentionally double-book; product choice documented in tradeoffs — prioritize judgment over hard calendar locks.

### 16. What are work order statuses?
**A:** `draft`, `scheduled`, `en_route`, `in_progress`, `waiting_for_parts`, `completed`, `cancelled`.

### 17. Explain the offline sync model.
**A:** Mobile queues UUID `SyncOp`s (notes, checklist, status) in `OfflineQueue`, persists on Android via `FileQueueStore`, drains FIFO through `SyncRepository` to FastAPI. Conflicts never auto-clear.

### 18. How are offline notes made idempotent?
**A:** Client sends `client_operation_id` (op UUID). Partial unique index on `(organization_id, client_operation_id)`. Replay returns existing activity (200), including IntegrityError race handling (`work_orders.add_note`).

### 19. How does optimistic concurrency work for status?
**A:** Status PATCH requires `base_updated_at` matching current `work_orders.updated_at`. Mismatch → HTTP **409** `conflict` with `details.server` snapshot.

### 20. Same for checklist items?
**A:** Yes — item PATCH requires `base_updated_at` vs item `updated_at` (`api/v1/checklists.py`); same 409 shape.

### 21. What happens on the Android side when drain gets 409?
**A:** `HttpException.toConflictOrRethrow` → `ConflictException` → `markConflict` with server snapshot JSON; further ops for that work order blocked until resolve.

### 22. What are Keep local vs Take server?
**A:** Keep local: refresh job from server, set new `baseUpdatedAt`, re-queue PENDING. Take server: remove local op and refresh cache (`SyncRepository.resolveConflict`).

### 23. What is out of scope for offline?
**A:** Attachments, signoff, and time entries — only notes/checklist/status (`SyncEntityType` enum + README).

### 24. Why must a job be opened online before offline edits?
**A:** `SyncRepository.requireJob` needs cached `JobDetail` (including `updated_at` / checklist item timestamps).

### 25. How is commonMain different from androidMain?
**A:** commonMain holds models, ApiClient, OfflineQueue, SyncRepository, expect HttpTransport. androidMain provides actual HTTP + `FileQueueStore`. iosMain HttpTransport throws 501.

### 26. Default API URL for Android emulator?
**A:** `http://10.0.2.2:8003/api/v1` (`ApiClient.DEFAULT_BASE_URL`).

### 27. Is there an iOS app?
**A:** No UI. iOS actuals are stubs; README lists iOS UI as backlog.

### 28. How do customer portal links work?
**A:** Admin/dispatcher creates link → raw token once → store peppered SHA-256 hash → customer opens `/status/{token}` → public job-status API builds redacted payload (`portal.py`, `portal_status.py`).

### 29. What is redacted from the portal payload?
**A:** Allowlist includes status, schedule, short summary, checklist progress, parts name+qty, ack flag. Not internal notes, rates, tech private data, or other jobs (MVP_SPEC / README).

### 30. Can technicians create portal links?
**A:** No — `DispatcherUser` dependency; tests assert 403.

### 31. How is the portal token peppered (M7)?
**A:** `hash_portal_token` = SHA-256(`SECRET_KEY | raw_token`) (`core/security.py`).

### 32. How are login and portal abuse limited?
**A:** In-process sliding-window rate limiter (`core/rate_limit.py`), default 20/min. Resets per process. X-Forwarded-For ignored unless `TRUST_X_FORWARDED_FOR=true`.

### 33. What does `/health/ready` check?
**A:** Opens DB session and `SELECT 1`; on failure returns 503 `not_ready`.

### 34. Describe the AI provider architecture.
**A:** `AIProvider` ABC; `get_ai_provider()` returns DemoAIProvider or OllamaAIProvider. Ollama falls back to demo on ping/failure. No paid APIs.

### 35. What AI endpoints exist?
**A:** service-report (+ approve), job-prep (+ confirm-checklist), service-memory — under `/api/v1/ai/*`.

### 36. Can AI complete a job or sign for a customer?
**A:** No. Approve path stores edited report metadata/audit only; prompts forbid completion/sign; docs state this explicitly.

### 37. What is Service Memory?
**A:** Org-scoped search of recorded work-order history (`service_memory.py`), keyword theme counts, then AI summary of recurring failures + suggested follow-up from retrieved context only.

### 38. Why DemoAIProvider in CI?
**A:** CI sets `AI_PROVIDER=demo` so pytest never needs Ollama or network LLM. Deterministic stubs.

### 39. How does the Insights connector work?
**A:** Read-only HTTP under `/api/v1/connectors/insights/v1/*` for admin/dispatcher Bearer; optional `X-Connector-Key`. No shared DB with Business Insights (`CONNECTORS.md`).

### 40. Soft delete vs hard delete?
**A:** Soft archive via `archived_at` on core entities; e.g. work order DELETE sets archive timestamp.

### 41. How are errors shaped?
**A:** `{error:{code,message,details}}` inside HTTPException `detail` (`api/errors.py`).

### 42. What middleware exists?
**A:** CORS + structured request logging with `X-Request-Id` (`main.py`). Health paths skipped in access logs.

### 43. When does the API refuse to start?
**A:** Production-like mode (`ENVIRONMENT=production/prod` or `DEMO_AUTH_ENABLED=false`) with placeholder `SECRET_KEY` → `sys.exit(1)`.

### 44. What does the seed create for demos?
**A:** 12 customers, 15 assets, 20 WOs with recurring history, 5 techs + admin/dispatcher, checklists/activities/time/parts/signoffs/audit, active portal link, second org `other@demo.local`.

### 45. How would you demo a sync conflict?
**A:** Open job on Android; change status on web; queue different status offline/stale base; drain → Conflict badge → Keep local or Take server (`mobile/README.md` airplane-mode section).

### 46. What automated tests cover sync?
**A:** `test_m5_offline_sync.py`, `test_m7_sync_tech.py` (backend); `OfflineQueueTest.kt` (mobile shared).

### 47. What does CI run?
**A:** Backend pytest with Postgres service; web lint/typecheck/build; mobile unit tests + assembleDebug + assembleRelease (`.github/workflows/ci.yml`).

### 48. Are attachments fully implemented?
**A:** No. Metadata model exists; API returns Coming Soon stub (`attachments.py`). Binary upload backlog.

### 49. Is customer signoff a certified e-signature?
**A:** No. `CustomerSignoff` is timestamped acknowledgement with explicit disclaimer text.

### 50. How is printing handled?
**A:** Web printable report page + browser Print / Save as PDF — no server PDF engine.

### 51. How does assignment relate to agenda?
**A:** Assignments table links WO ↔ technician. Agenda lists assignments; techs are constrained to their own agenda in M7.

### 52. What persistence does the offline queue use on Android?
**A:** Text file under app storage via `FileQueueStore` (`offline_sync_queue.txt`), serialized by `SyncOpCodec`.

### 53. Why a custom SyncOpCodec instead of kotlinx.serialization?
**A:** Compact line format for simple file I/O without adding serialization dependency for the queue path (comment/intent in OfflineQueue).

### 54. How are checklist suggestions applied?
**A:** Job-prep returns suggestions with `confirmed: false`; `confirm-checklist` adds only items the user confirmed.

### 55. What is the difference between JobActivity types?
**A:** Enum includes note, status_change, assignment, checklist, parts, time, attachment, signoff — used for timeline/audit-ish activity stream.

### 56. How do you prevent silent overwrite when dispatcher and tech edit status?
**A:** Require `base_updated_at`; return 409 with server snapshot; mobile forces explicit conflict resolution.

### 57. What happens if Ollama is configured but down?
**A:** `OllamaAIProvider` pings tags; on failure uses DemoAIProvider and marks `provider: demo-fallback`.

### 58. How is CORS configured?
**A:** `CORS_ORIGINS` env (default `http://localhost:3003`) split into list; credentials allowed.

### 59. What is `DispatcherUser`?
**A:** FastAPI dependency alias requiring role admin or dispatcher (`api/deps.py`).

### 60. Why return 404 instead of 403 for tech on unassigned WO?
**A:** Avoid confirming existence of out-of-scope resources across assignment boundaries (`require_work_order_access` → `not_found`).

### 61. What DB indexes support offline notes?
**A:** Index on `client_operation_id` plus partial unique `(organization_id, client_operation_id)` where not null (Alembic M5).

### 62. How would you extend offline to time entries?
**A:** New SyncEntityType + ApiClient method + server idempotency/concurrency rules + UI — currently explicit non-goal; would need careful conflict semantics.

### 63. Is this production security certified?
**A:** No. README states portfolio-grade auth, not a security certification or GA release.

### 64. How does Android release signing work in M7?
**A:** Optional local `keystore.properties`; absent → debug signing fallback for CI/demo. Not store-published.

### 65. What would you improve first after M7?
**A:** Honest backlog: attachment binary upload, expand offline ops carefully, iOS transport/UI, shared rate-limit store if multi-worker — see `IMPROVEMENT_BACKLOG.md`.

---

**Count:** 65 Q&A pairs (exceeds ≥50 requirement).
