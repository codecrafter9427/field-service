# Field Service — Technical Decisions and Tradeoffs

Grounded in what the codebase actually chose (and what it explicitly deferred).

## Architecture decisions

### 1. Separate host ports per portfolio product

**Choice:** Postgres `5434`, API `8003`, web `3003`.  
**Why:** Sibling products share a machine; avoid default 5432/8000/3000 clashes (`docker-compose.yml`, README).  
**Tradeoff:** Developers must remember non-default ports; docs carry the burden.

### 2. Compose runs DB only

**Choice:** Docker for Postgres; API/web on host.  
**Why:** Fast reload for FastAPI/Next during portfolio demos.  
**Tradeoff:** More processes to start; not a full containerized prod topology.

### 3. FastAPI + SQLAlchemy + Alembic

**Choice:** Explicit REST JSON, typed Pydantic schemas, migrations.  
**Why:** Clear OpenAPI for web/mobile; interview-readable request path.  
**Tradeoff:** More boilerplate than a batteries-included BaaS.

### 4. Multi-tenant org_id on every business row

**Choice:** `OrganizationScopedMixin` + query filters; cross-tenant → 404.  
**Why:** Soft isolation without separate DBs per tenant.  
**Tradeoff:** Every handler must remember org scoping; bugs are security bugs.

### 5. HMAC opaque staff tokens (not JWT library / not IdP)

**Choice:** Custom `fs1.` HMAC tokens (`core/security.py`); TTL env-driven.  
**Why:** Zero paid auth vendor; mobile treats token as opaque; M6 cut over from unsigned demo tokens.  
**Tradeoff:** Not OAuth2/OIDC; no refresh; portfolio-grade only; rotating `SECRET_KEY` invalidates all tokens and changes portal hash pepper.

### 6. Overlap warns but does not block

**Choice:** `overlap_warning` + overlapping IDs; assignment still commits.  
**Why:** Dispatchers often intentionally double-book emergencies; hard block frustrates demos.  
**Tradeoff:** Possible real double-booking; UI must surface warning.

### 7. Soft archive over hard delete

**Choice:** `archived_at` on core entities.  
**Why:** Preserve Service Memory / history / audit.  
**Tradeoff:** Queries must filter `archived_at IS NULL`.

## Mobile / sync decisions

### 8. Kotlin Multiplatform shared + Android UI first

**Choice:** Shared models/API/sync; Compose Android; iOS transport stub.  
**Why:** One sync contract; ship Android demo without pretending iOS is ready.  
**Tradeoff:** iOS not demoable; expect/actual surface must stay thin.

### 9. UUID offline op queue with file persistence

**Choice:** `OfflineQueue` + `FileQueueStore` / `SyncOpCodec` line format.  
**Why:** Survive process death without Room/SQLDelight for three op types.  
**Tradeoff:** Custom codec; limited queryability; not a general offline DB.

### 10. Optimistic concurrency via `updated_at` (409)

**Choice:** Clients send `base_updated_at`; mismatch → conflict with server snapshot.  
**Why:** No silent overwrite when dispatcher and tech both edit.  
**Tradeoff:** Clock/format equality via `_same_instant`; clients must refresh bases after Keep local.

### 11. Note idempotency via `client_operation_id`

**Choice:** Partial unique index per org; replay returns existing row.  
**Why:** Drain retries must not duplicate notes.  
**Tradeoff:** Append-only notes only; not a general CRDT.

### 12. Offline scope deliberately narrow

**Choice:** Notes / checklist / status only.  
**Why:** Highest tech value for airplane-mode; attachments/signoff/time need binary + legal carefulness.  
**Tradeoff:** Incomplete field workflow offline.

## AI decisions

### 13. Provider interface + DemoAIProvider default

**Choice:** `AIProvider` ABC; demo deterministic; Ollama optional with fallback.  
**Why:** CI and demos never depend on paid APIs or GPU.  
**Tradeoff:** Demo quality is stub-like; Ollama quality varies by local model.

### 14. Confirm-gated mutations

**Choice:** Approve report requires `edited=true`; checklist confirm adds only confirmed items.  
**Why:** Keep AI assistive, not authoritative.  
**Tradeoff:** Extra clicks; handlers must reject unconfirmed paths.

### 15. Retrieve-then-summarize for Service Memory

**Choice:** SQL search + keyword themes → AI summary.  
**Why:** Tenant-safe retrieval; prevents hallucinated jobs if prompts obeyed.  
**Tradeoff:** Keyword themes are English heuristic list, not ML embeddings.

## Security / portal decisions

### 16. Portal token hash at rest + pepper (M7)

**Choice:** SHA-256(`SECRET_KEY | raw`); raw shown once.  
**Why:** DB leak of hashes harder to reverse; pepper ties to app secret.  
**Tradeoff:** Changing SECRET_KEY breaks existing portal links (and staff tokens).

### 17. In-process rate limits

**Choice:** Sliding window in memory.  
**Why:** No Redis dependency for MVP.  
**Tradeoff:** Per-process; useless across multi-worker without sticky/shared store; resets on restart.

### 18. Technician role hardening (M7)

**Choice:** Assigned jobs only; redact rates; self-agenda; staff-only portal/reports/customer mutate.  
**Why:** Demo realism without full ABAC engine.  
**Tradeoff:** “Latest assignment wins” model — historical assignees lose access when reassigned.

### 19. Trust X-Forwarded-For off by default

**Choice:** `TRUST_X_FORWARDED_FOR=false`.  
**Why:** Prevent rate-limit key spoofing without a trusted proxy.  
**Tradeoff:** Behind reverse proxy you must opt in carefully.

## Web / product decisions

### 20. Browser print instead of server PDF

**Choice:** Printable page + browser Print.  
**Why:** No paid PDF engine.  
**Tradeoff:** Layout fidelity varies by browser.

### 21. Acknowledgement ≠ certified e-sign

**Choice:** Explicit copy in model default text and README.  
**Why:** Legal honesty for portfolio.  
**Tradeoff:** Not usable where certified e-sign is required.

### 22. Insights connector over shared DB

**Choice:** HTTP read-only aggregates (`CONNECTORS.md`).  
**Why:** Loose coupling between portfolio products.  
**Tradeoff:** Eventual consistency / polling; no transactional cross-product joins.

## Explicit non-goals (current)

- Store publish / production IdP
- Paid maps, push, SMS, PDF, AI APIs
- Full attachment binary pipeline
- iOS UI
- Offline attachments / signoff / time
