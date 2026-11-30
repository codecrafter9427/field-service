# Field Service — System Architecture

Sources: `docker-compose.yml`, `backend/app/main.py`, `backend/app/api/v1/router.py`, `web/src/lib/api.ts`, `mobile/README.md`, `CONNECTORS.md`.

## High-level topology

```mermaid
flowchart LR
  subgraph clients [Clients]
    Web["Next.js web :3003"]
    Android["Android Compose app"]
    Portal["Public /status/token"]
    Insights["Business Insights connector"]
  end

  subgraph api [FastAPI :8003]
    Main["app.main:app"]
    V1["/api/v1/*"]
    Health["/health + /health/ready"]
  end

  DB[("PostgreSQL :5434")]
  Ollama["Optional local Ollama :11434"]

  Web --> V1
  Android --> V1
  Portal --> V1
  Insights --> V1
  Main --> V1
  Main --> Health
  V1 --> DB
  V1 -.-> Ollama
```

## Process layout (local demo)

| Process | How started | Port |
| --- | --- | --- |
| Postgres | `docker compose up -d` | host `5434` → container `5432` |
| API | `uvicorn app.main:app --reload --port 8003` | `8003` |
| Web | `npm run dev -- --port 3003` | `3003` |
| Android | Android Studio / Gradle assemble | Emulator → API via `10.0.2.2:8003` |

Compose file runs **DB only** — API and web are host processes (`docker-compose.yml`).

## Backend layering

```mermaid
flowchart TB
  HTTP[HTTP request] --> MW[CORS + structured request log middleware]
  MW --> Router["api_router /api/v1"]
  Router --> Deps["deps: get_db, get_current_user, require_roles"]
  Deps --> Handlers["api/v1/*.py handlers"]
  Handlers --> Services["services: permissions, overlap, portal_status, service_memory, …"]
  Handlers --> AI["ai: get_ai_provider()"]
  Handlers --> Models["SQLAlchemy models"]
  Models --> DB[(PostgreSQL)]
```

Entry: `backend/app/main.py`

- Startup secret guard (`_guard_production_secrets`)
- CORS from `settings.cors_origins_list`
- Middleware: `X-Request-Id` + duration log (skips `/health*`)
- `GET /health` → milestone `"7"`, `ai_provider`
- `GET /health/ready` → `SELECT 1` or 503
- `include_router(api_router, prefix="/api/v1")`

## API surface groups

Mounted in `backend/app/api/v1/router.py`:

| Prefix / area | Module |
| --- | --- |
| `/auth` | `auth.py` |
| `/customers` | `customers.py` |
| `/service-locations` | `service_locations.py` |
| `/assets` | `assets.py` |
| `/work-orders` | `work_orders.py` |
| `/schedule` | `schedule.py` |
| `/assignments` | `assignments.py` |
| `/checklists` | `checklists.py` |
| `/time-entries` | `time_entries.py` |
| `/parts-used` | `parts_used.py` |
| signoffs (nested under WO paths) | `signoffs.py` |
| `/attachments` | `attachments.py` (Coming Soon) |
| `/reports` | `reports.py` |
| `/ai` | `ai.py` |
| portal + public job-status | `portal.py` |
| `/connectors/insights/v1` | `connectors_insights.py` |

## Web architecture

- App Router under `web/src/app/`
- Authenticated shell: `web/src/app/(app)/` + `components/AppShell.tsx`
- Login: `web/src/app/login/page.tsx` → `lib/auth.ts` + `lib/api.ts`
- Public portal: `web/src/app/status/[token]/page.tsx` (no staff auth)
- API base: `NEXT_PUBLIC_API_BASE_URL` or `http://localhost:8003/api/v1`

Pages (implemented): dashboard, customers, work orders, schedule, assets, reports (+ print), AI Assist, login, status token page. `ComingSoon.tsx` exists for unfinished UI stubs where used.

## Mobile architecture (KMP)

```mermaid
flowchart TB
  UI["androidApp Compose AgendaScreen"] --> Shared["shared commonMain"]
  Shared --> Api["ApiClient"]
  Shared --> Sync["OfflineQueue + SyncRepository"]
  Shared --> Agenda["AgendaRepository"]
  Api --> Expect["expect HttpTransport"]
  Expect --> And["actual androidMain HttpURLConnection"]
  Expect --> Ios["actual iosMain throws 501"]
  Sync --> Store["QueueStore"]
  Store --> Mem["InMemoryQueueStore common"]
  Store --> File["FileQueueStore androidMain"]
```

- Shared logic: models, API client, offline sync, agenda repo
- Platform: HTTP transport + file queue persistence on Android
- iOS: platform stubs only — UI deferred

## Multi-tenancy & auth

- Every business row is `organization_id`-scoped (`OrganizationScopedMixin`)
- Staff: Bearer `fs1.{payload}.{sig}` HMAC with `SECRET_KEY` (`core/security.py`)
- Portal: raw token shown once; SHA-256 hash peppered with `SECRET_KEY` stored (`hash_portal_token`)
- Cross-tenant access returns **404** (not found), not a cross-org leak

## Cross-product connector

Business Insights reads aggregates only via `GET /api/v1/connectors/insights/v1/*` — no shared DB (`CONNECTORS.md`). Optional `X-Connector-Key` if `INSIGHTS_CONNECTOR_KEY` is set.

## Data flow — offline status change (happy path)

```mermaid
sequenceDiagram
  participant Tech as Android UI
  participant Sync as SyncRepository
  participant Q as OfflineQueue
  participant API as FastAPI
  participant DB as Postgres

  Tech->>Sync: changeStatusOffline(status)
  Sync->>Q: enqueue SyncOp PENDING + baseUpdatedAt
  Note over Tech: Airplane mode / later reconnect
  Tech->>Sync: drain()
  Sync->>API: PATCH /work-orders/{id} status + base_updated_at
  API->>DB: compare updated_at, commit
  API-->>Sync: 200 WorkOrderOut
  Sync->>Q: markSynced + removeSynced
```

Conflict path: API returns `409` with `details.server` → queue `CONFLICT` → UI Keep local / Take server (never silent overwrite).
