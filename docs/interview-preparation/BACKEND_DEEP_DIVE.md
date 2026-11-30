# Field Service — Backend Deep Dive

Sources: `backend/app/**`, especially `main.py`, `api/deps.py`, `api/v1/*`, `core/*`, `services/*`.

## Entrypoint & middleware

`backend/app/main.py` — FastAPI app `version="0.7.0"`.

1. **`_guard_production_secrets()`** — if `ENVIRONMENT` is production/prod **or** `DEMO_AUTH_ENABLED=false`, placeholder `SECRET_KEY` → `sys.exit(1)`. Demo placeholder only warns.
2. **CORS** — `settings.cors_origins_list` (default `http://localhost:3003`).
3. **Request log middleware** — assigns/propagates `X-Request-Id`, logs method/path/status/duration_ms (skips health).
4. **Health**
   - `GET /health` → `{status, service, milestone:"7", ai_provider}`
   - `GET /health/ready` → DB `SELECT 1` or HTTP 503 `not_ready`
5. **Router** — `app.include_router(api_router, prefix="/api/v1")`

## Configuration

`backend/app/core/config.py` (`pydantic_settings`):

| Setting | Default (demo) | Role |
| --- | --- | --- |
| `database_url` | Postgres on `localhost:5434` | SQLAlchemy |
| `demo_auth_enabled` | `true` | Gate demo-login |
| `secret_key` | placeholder | HMAC tokens + portal pepper |
| `access_token_expire_minutes` | `240` | Staff TTL |
| `trust_x_forwarded_for` | `false` | Rate-limit IP source |
| `ai_provider` | `demo` | `demo` \| `ollama` |
| `portal_link_expire_hours` | `168` | Default portal TTL |
| `rate_limit_*_per_minute` | `20` | Login + portal |
| `insights_connector_key` | `None` | Optional connector header |

## Full request path (authenticated business call)

Example: technician `PATCH /api/v1/work-orders/{id}` with status.

```mermaid
sequenceDiagram
  participant C as Client
  participant MW as Middleware
  participant R as work_orders.update_work_order
  participant D as get_current_user
  participant P as permissions
  participant DB as Session/Postgres

  C->>MW: PATCH + Authorization Bearer
  MW->>R: routed handler
  R->>D: Depends(get_current_user)
  D->>D: parse_access_token HMAC+exp
  D->>DB: load User by email active
  R->>DB: load WorkOrder
  R->>P: require_work_order_access mutate
  alt technician not assigned
    P-->>C: 404 Work order
  end
  alt status change
    R->>R: require base_updated_at
    alt stale base
      R-->>C: 409 conflict + details.server
    end
  end
  R->>DB: update + JobActivity STATUS_CHANGE
  R-->>C: WorkOrderOut (rates redacted for tech)
```

### Dependency chain

| Dependency | File | Behavior |
| --- | --- | --- |
| `get_db` | `core/database.py` | SQLAlchemy session |
| `get_current_user` | `api/deps.py` | Bearer → `parse_access_token` → active `User` |
| `require_roles(...)` | `api/deps.py` | Role gate → 403 `forbidden_role` |
| `DispatcherUser` | `api/deps.py` | Admin **or** Dispatcher |
| `require_work_order_access` | `services/permissions.py` | Dispatcher/admin org-wide; tech = latest assignment match else **404** |

### Auth tokens

`backend/app/core/security.py`:

- Password: PBKDF2-SHA256, 120_000 iterations, format `pbkdf2_sha256$iters$salt$hex` (legacy 3-part still verified)
- Access token: `fs1.{b64url json}.{b64url hmac}` — payload `sub/org/role/email/iat/exp`
- Clients treat token as **opaque**
- No refresh endpoint — re-login after expiry
- Legacy unsigned demo tokens rejected after M6

### Login path

`POST /api/v1/auth/demo-login` (`api/v1/auth.py`):

1. Rate limit `login:{ip}`
2. Require `demo_auth_enabled`
3. Password policy check
4. Lookup user + `verify_password`
5. `create_access_token` → `DemoLoginResponse`

`GET /api/v1/auth/me` — current user from Bearer.

## Error envelope

`backend/app/api/errors.py` → HTTPException detail:

```json
{"error": {"code": "...", "message": "...", "details": ...}}
```

Helpers: `api_error`, `not_found`, `bad_request`, `conflict` (409).

## Domain handler highlights

### Work orders (`api/v1/work_orders.py`)

- List/create: techs see assigned only; create/archive/assign require dispatcher
- PATCH: tech limited to `status` + `base_updated_at` (`tech_allowed_update_fields`)
- Status PATCH: optimistic concurrency via `_same_instant(row.updated_at, base_updated_at)`
- Notes: `client_operation_id` idempotent per org; IntegrityError race → re-select
- Financial redact: `redact_financial_for_user` nulls estimate/labor for techs

### Checklists (`api/v1/checklists.py`)

- Item PATCH requires `base_updated_at`; mismatch → `conflict(..., details={server: ...})`

### Assignments / schedule

- Assign creates `WorkOrderAssignment`; overlap via `services/overlap.py` → `overlap_warning` + IDs (**warn, not block**)
- Cancelled excluded from active schedule statuses; incomplete windows skip overlap
- Agenda: `GET /assignments/agenda` — techs forced to self agenda (M7 hardening)

### Portal (`api/v1/portal.py`)

- Create/list/revoke: `DispatcherUser` only
- Raw token generated once; store `hash_portal_token(raw)` (pepper + SHA-256)
- Public: `GET .../public/job-status?token=` rate-limited; `build_customer_job_status` allowlists fields
- Audit events on create/revoke

### Reports / parts / time / assets / customers

- Reports: dispatcher-only
- Parts: hide `unit_cost` for technicians
- Time entries: tech can only act as self
- Customer/asset mutate: dispatcher; tech read limited to assigned-job customers/assets

### Attachments

`api/v1/attachments.py` → Coming Soon stub (`_coming_soon.py`). ORM `Attachment` metadata exists for approve-report storage key pattern.

### AI

See `AI_IMPLEMENTATION.md`. Handlers in `api/v1/ai.py` load org-scoped WO, call `get_ai_provider()`, confirm gates for approve/checklist.

### Insights connector

`api/v1/connectors_insights.py` — admin/dispatcher Bearer; optional `X-Connector-Key`; read-only aggregates.

## Rate limiting

`core/rate_limit.py` — in-process sliding window (`deque` + lock). Keys by IP (XFF only if trusted). Resets on process restart — portfolio-grade.

## Overlap rule (precise)

`services/overlap.py` `find_overlapping_work_orders`:

- Both intervals fully specified
- Same technician assignment
- Status in draft/scheduled/en_route/in_progress/waiting_for_parts
- Intervals overlap (`start_a < end_b and start_b < end_a`)
- Assignment still succeeds with warning flags on responses

## Soft archive

Entities with `SoftArchiveMixin` prefer `archived_at` over hard delete (e.g. work order DELETE sets archive).

## Request logging vs APM

Structured stdout logs only — “no paid APM” (comment in `main.py`).

## How to read a new endpoint quickly

1. Find router include in `api/v1/router.py`
2. Open handler — note `CurrentUser` vs `DispatcherUser`
3. Check `permissions.py` helpers for tech paths
4. Check schemas under `app/schemas/`
5. Check matching pytest under `backend/tests/`
