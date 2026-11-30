# Field Service — Interview Preparation Plan (Phase 1)

**Scope:** Technical knowledge extraction only. No UI modernization.  
**Repo root:** `products/field-service/`  
**Milestone / API:** M7 / `0.7.0` (from `backend/app/main.py`, README)

## Inspection map (source of truth)

| Area | Paths inspected |
| --- | --- |
| Product docs | `README.md`, `MVP_SPEC.md`, `DEMO.md`, `BACKUP.md`, `CONNECTORS.md`, `mobile/README.md` |
| Backend entry | `backend/app/main.py`, `backend/app/api/v1/router.py`, `backend/app/core/*` |
| Auth / roles | `backend/app/api/deps.py`, `backend/app/api/v1/auth.py`, `backend/app/services/permissions.py`, `backend/app/core/security.py` |
| Domain APIs | `backend/app/api/v1/*.py` (work_orders, checklists, portal, ai, assignments, …) |
| Models / DB | `backend/app/models/*`, Alembic `backend/alembic/versions/*` |
| AI | `backend/app/ai/{provider,demo,ollama}.py`, `backend/app/services/service_memory.py` |
| Web | `web/src/app/**`, `web/src/lib/{api,auth}.ts`, `web/src/components/*` |
| Mobile shared | `mobile/shared/src/commonMain/**`, `androidMain/**`, `iosMain/**`, `commonTest/**` |
| Mobile Android UI | `mobile/androidApp/src/main/kotlin/**` |
| Tests / CI | `backend/tests/*`, `.github/workflows/ci.yml`, `docker-compose.yml` |

## Document deliverables

| File | Purpose |
| --- | --- |
| `PRODUCT_OVERVIEW.md` | What the product does, roles, milestones, honest limits |
| `SYSTEM_ARCHITECTURE.md` | Layered architecture + Mermaid diagrams |
| `ANDROID_MOBILE_DEEP_DIVE.md` | KMP commonMain vs platform, offline queue, 409 sync |
| `BACKEND_DEEP_DIVE.md` | Full request path from HTTP → DB |
| `DATABASE_DESIGN.md` | Tables, keys, Mermaid ER |
| `AI_IMPLEMENTATION.md` | Provider pattern, endpoints, Service Memory |
| `TESTING_AND_DEBUGGING.md` | Pytest, Gradle, CI, local debug |
| `TECHNICAL_DECISIONS_AND_TRADEOFFS.md` | Why choices were made |
| `INTERVIEW_QUESTIONS_AND_ANSWERS.md` | ≥50 code-grounded Q&A |
| `PROJECT_WALKTHROUGH.md` | Demo narrative for interviews |
| `IMPROVEMENT_BACKLOG.md` | Gaps from code/README only |

## Rules applied

- No invented features; paths and behaviors traced to source
- No deletion of existing product docs (`README.md`, etc.)
- No paid APIs; DemoAIProvider default; optional local Ollama
- Honest about: portal redaction limits, offline scope (notes/checklist/status only), iOS stub, attachment Coming Soon, portfolio-grade auth
- Phase 1 only — no UI modernization work

## Gaps noted during extraction

See `IMPROVEMENT_BACKLOG.md`. High-level:

1. iOS `HttpTransport` throws 501 — no iOS UI
2. Offline does not cover attachments / signoff / time
3. Attachment binary upload is Coming Soon stub
4. In-memory rate limits (per process)
5. Auth is HMAC bearer — not a full IdP / not security certified
6. Release APK falls back to debug signing without local keystore

## Phase 1 exit criteria

- [x] All listed Markdown files written under `docs/interview-preparation/`
- [x] Content grounded in inspected source
- [x] No commit / push (operator decision)
- [ ] Phase 2 UI modernization — **not started**
