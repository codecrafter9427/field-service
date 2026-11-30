# Field Service — Project Walkthrough (Interview Narrative)

Use this as a 8–12 minute verbal tour. Paths refer to real code. Scripted UI checklist also in root `DEMO.md`.

## 30-second pitch

Field Service is a multi-tenant dispatch + job execution MVP: Next.js for dispatchers, FastAPI/Postgres as system of record, KMP Android for technicians with an offline UUID sync queue, customer status links, and a confirm-gated AI layer (DemoAIProvider / optional Ollama) featuring Service Memory. Milestone 7 / API 0.7.0. No paid APIs.

## Cold start (local)

```bash
cd products/field-service
cp .env.example .env
docker compose up -d
cd backend && alembic upgrade head && python -m scripts.seed
uvicorn app.main:app --reload --port 8003
# other terminal
cd web && npm run dev -- --port 3003
```

Verify: `GET http://localhost:8003/health` → `milestone: "7"`.

## Story arc to tell

### 1. Tenancy & auth (foundation)

- Orgs and users in `models/organization.py`; unique email per org.
- Login `POST /api/v1/auth/demo-login` → HMAC token `fs1.…` (`core/security.py`).
- Handlers depend on `get_current_user`; business rows filtered by `organization_id`.
- Demo: login as `dispatcher@demo.local` / `demo` on web `:3003`.

**Say:** “Portfolio-grade auth, not IdP — but expiry, PBKDF2, and role gates are real.”

### 2. Dispatch & overlap (M2)

- Create/list work orders on web Work Orders page (`web/src/app/(app)/work-orders/page.tsx`).
- Assign technician; if windows overlap → `overlap_warning` from `services/overlap.py` — **warn, don’t block**.
- Schedule page shows calendar-ish list with warnings.

**Say:** “We optimize for dispatcher judgment, not rigid calendar locks.”

### 3. Technician execution path

- Agenda API `GET /assignments/agenda` — M7 forces tech to self.
- Android `AgendaScreen` + shared `ApiClient` / `AgendaRepository`.
- Tech cannot see labor rates; unassigned WO → 404 (`services/permissions.py`).

**Say:** “Latest assignment is the access control unit for technicians.”

### 4. Offline sync & conflicts (M5) — signature feature

1. Open job online (caches `JobDetail` including `updated_at`).
2. Airplane mode → note / checklist / status → PENDING badge (`SyncRepository`).
3. Reconnect → Drain queue → FIFO apply.
4. Conflict demo: change status on web, then drain stale mobile status → **409** → CONFLICT badge → Keep local / Take server.

Point at: `OfflineQueue.kt`, `work_orders.py` status PATCH, `test_m5_offline_sync.py`.

**Say:** “Never silent overwrite — field data integrity over convenience.”

### 5. Customer portal (M6)

- Dispatcher creates portal link on work order → raw token once → `/status/{token}`.
- Public API redacts notes/rates/tech private data (`portal_status.py`).
- Tech create/revoke → 403; expired/revoked → unusable.
- Hash peppered with SECRET_KEY (M7).

Seeded: `/status/demo-portal-status-token-m6-northwind`.

### 6. AI Assist + Service Memory (M3)

- Web AI page: service report draft → human edit → approve (stores metadata, does not complete).
- Job prep suggestions → confirm checklist items only.
- Service Memory: SQL search history → theme keywords → summarize recurring failures.

**Say:** “Retrieve then generate; DemoAI means CI never needs a GPU or paid key.”

### 7. Hardening & ops (M6–M7)

- Rate limits on login/portal; readiness probe; structured request logs.
- CI: pytest + web build + Android unit/assemble (`.github/workflows/ci.yml`).
- Insights connector for sibling product (`CONNECTORS.md`).
- Backup docs (`BACKUP.md`).

### 8. Honest close

Call out limits without apology theater:

- Offline is three op types only
- iOS is stub
- Attachments Coming Soon
- Acknowledgement ≠ certified e-sign
- Auth not a security certification
- Release APK debug-signed unless local keystore

## Suggested code tour order (IDE)

1. `backend/app/main.py`
2. `backend/app/api/deps.py` + `services/permissions.py`
3. `backend/app/api/v1/work_orders.py` (status 409 + notes idempotency)
4. `mobile/shared/.../sync/SyncRepository.kt`
5. `backend/app/api/v1/portal.py` + `services/portal_status.py`
6. `backend/app/ai/provider.py` + `services/service_memory.py`

## Metrics you can cite from seed/README

- 12 customers, 15 assets, 20 work orders, 5 technicians + admin/dispatcher
- Second org for isolation tests
- API `0.7.0`, milestone string `"7"`
