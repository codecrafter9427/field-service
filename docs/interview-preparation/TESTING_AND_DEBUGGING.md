# Field Service — Testing and Debugging

Sources: `backend/tests/*`, `backend/tests/conftest.py`, `mobile/shared/src/commonTest/**`, `.github/workflows/ci.yml`, README quality gates.

## Backend pytest suite

Run (DB up, migrated, seeded — or as CI does migrate+seed):

```bash
cd backend
pytest -q
```

### Test files → focus

| File | Focus |
| --- | --- |
| `test_health.py` | `/health`, readiness |
| `test_auth.py` | Demo login, tokens, `/me` |
| `test_tenant.py` | Cross-org isolation |
| `test_crud_tenant.py` | CRUD + tenant boundaries |
| `test_overlap.py` | Schedule overlap warnings |
| `test_ai.py` | AI drafts, approve, job prep, Service Memory |
| `test_m4_polish.py` | Signoff, reports, assets polish |
| `test_m5_offline_sync.py` | Note idempotency; status/checklist 409 |
| `test_m6_portal.py` | Portal create/resolve/revoke/expiry/redaction |
| `test_m6_hardening.py` | Signed tokens, rate limits, env guards |
| `test_m6_insights_connector.py` | Insights aggregates + role gate |
| `test_m7_permissions.py` | Tech assigned-only; no rates; forbidden fields |
| `test_m7_sync_tech.py` | Sync contract with `tech_token` |
| `test_m7_portal_rate_limit.py` | Portal public rate limit |

### Fixtures (`conftest.py`)

Typical patterns (from suite usage): `client` TestClient, `dispatcher_token`, `tech_token`, seeded DB. Rate limiter reset helper exists (`reset_rate_limits`).

### Debugging API locally

1. `docker compose up -d` → Postgres `:5434`
2. `alembic upgrade head` + `python -m scripts.seed`
3. `uvicorn app.main:app --reload --port 8003`
4. OpenAPI: `http://localhost:8003/docs`
5. Watch structured logs: `request_id=… method=… path=… status=… duration_ms=…`
6. Readiness: `GET /health/ready` when DB issues suspected

Common failures:

| Symptom | Likely cause |
| --- | --- |
| 401 Invalid/expired token | TTL 240 min; wrong SECRET_KEY vs token issuer |
| 403 forbidden_role | Tech hitting dispatcher-only route (portal, reports, Insights) |
| 404 Work order (as tech) | Not latest assigned technician |
| 409 conflict | Stale `base_updated_at` |
| 429 rate_limited | Login/portal burst; process-local buckets |
| Startup exit | Prod-like env + placeholder SECRET_KEY |

## Web quality gates

```bash
cd web
npm run lint
npm run typecheck
npm run build
```

Debug: set `NEXT_PUBLIC_API_BASE_URL` if API not on default; check browser network for Bearer + error envelope `detail.error`.

Public portal: `http://localhost:3003/status/demo-portal-status-token-m6-northwind` (seeded token path per README).

## Mobile tests & assemble

```bash
cd mobile
./gradlew :shared:testDebugUnitTest
./gradlew :androidApp:assembleDebug
./gradlew :androidApp:assembleRelease
```

- Unit: `OfflineQueueTest.kt` — queue FIFO, conflict resolve, codec
- Emulator API: `10.0.2.2:8003`; airplane-mode demo in `mobile/README.md`
- Physical device: LAN IP + cleartext only on debug builds
- Release cleartext off → need HTTPS for pilot devices

Logcat / Compose: sync badges, `lastDrainMessage`, conflict UI paths.

## CI (`.github/workflows/ci.yml`)

Three jobs:

1. **backend** — Postgres service on 5434, migrate, seed, `pytest -q`
2. **web** — Node 20, `npm ci`, lint, typecheck, build
3. **mobile** — JDK 17, `testDebugUnitTest`, `assembleDebug`, `assembleRelease` (skips lintVital* for CI TLS quirks; debug signing fallback)

Env highlights: `AI_PROVIDER=demo`, `ACCESS_TOKEN_EXPIRE_MINUTES=240`, `TRUST_X_FORWARDED_FOR=false`.

## Debugging sync 409 end-to-end

1. Load job on Android; note `updated_at`
2. Change status on web dispatcher for same WO
3. On device (or queued), PATCH with old base → expect 409 + server snapshot
4. Backend: `test_m5_offline_sync.py` / `test_m7_sync_tech.py` as executable specs
5. Mobile: `SyncRepository.drain` marks CONFLICT; UI Keep local refreshes base

## Backup / restore drills

See root `BACKUP.md` + `scripts/backup_db.*` — ops path for data, not pytest.

## What is not covered by automated tests (honest)

- Full Compose UI instrumentation / Espresso
- iOS (stub only)
- Real Ollama integration in CI (demo provider)
- Store signing / Play publish
- Load/perf beyond rate-limit unit behavior
