# Field Service — Improvement Backlog

Items below are **explicitly missing or limited in the current code/docs** — not invented wishlists. Sources: README Limitations, MVP_SPEC backlog, Coming Soon stubs, iOS stubs, test gaps.

## Documented product backlog

| Item | Evidence |
| --- | --- |
| iOS UI layer | README M7 checklist; `HttpTransport.ios.kt` throws 501; no iOS app module UI |
| Offline attachments / signoff / time | README Limitations; SyncEntityType only NOTE / CHECKLIST_ITEM / WORK_ORDER_STATUS |
| Attachment binary upload adapter | `api/v1/attachments.py` Coming Soon; `Attachment` metadata-only model |
| Certified e-sign / paid PDF / store publish | README out of scope — needs further approval |

## Security / auth (portfolio → stronger)

| Gap | Current behavior |
| --- | --- |
| Not a full IdP / OAuth2 / refresh tokens | HMAC bearer only; re-login after TTL |
| In-memory rate limits | Reset per process; not shared across workers |
| Demo secrets in `.env` | Placeholder SECRET_KEY allowed in demo mode |
| Release signing | Debug signing fallback without `keystore.properties` |
| Cleartext HTTP | Allowed on debug Android builds for LAN/emulator |

## Sync / mobile

| Gap | Notes |
| --- | --- |
| No background WorkManager sync | Drain is explicit UI/action-driven |
| Job must be cached online first | `SyncRepository.requireJob` errors if never opened |
| Custom SyncOpCodec | No encrypted-at-rest queue file |
| Agenda customer naming quirk | `ApiClient.fetchAgenda` maps technician_name into customerName display string — coarse summary mapping |
| No instrumentation UI tests | Only `OfflineQueueTest` unit tests in shared |

## Data / API

| Gap | Notes |
| --- | --- |
| Latest-assignment access model | Reassignment immediately drops previous tech access |
| Overlap non-blocking | Double-booking possible by design |
| Soft archive filter discipline | Every list must remember `archived_at` |
| Portal SECRET_KEY coupling | Pepper change invalidates links |
| No server-side PDF | Browser print only |
| Financial fields | Tech redaction is API-layer, not column-level security |

## AI

| Gap | Notes |
| --- | --- |
| DemoAI is deterministic stubs | Not production NLP quality |
| Theme keywords English list | No embeddings / vector search |
| Ollama optional | Not in CI; fallback masks outages |
| Approve stores metadata | Does not push into a rich report entity beyond attachment/audit pattern |

## Web UX (Phase 2 candidate — not started)

Phase 1 does **not** modernize UI. Observed surface for a future phase:

- Dispatcher pages under `web/src/app/(app)/` are functional MVP
- `ComingSoon.tsx` for unfinished pieces
- Signature pad for acknowledgement (`SignaturePad.tsx`) — still not certified e-sign
- Public status page is redacted read-only

Any UI modernization is **Phase 2+** and out of scope for this document set.

## Ops / observability

| Gap | Notes |
| --- | --- |
| Logs only | No paid APM; structured stdout |
| Single-region demo DB | Compose volume local |
| Insights polling | No push events to sibling product |

## Suggested prioritization (if continuing product)

1. Attachment binary adapter (unlocks photo proof)
2. Expand offline ops carefully (time entries next; signoff last)
3. Shared rate-limit store if multi-worker
4. iOS HttpTransport + minimal SwiftUI shell
5. Stronger auth (refresh / external IdP) only with explicit security scope

Do not treat this list as committed roadmap — it is an honest gap inventory for interviews.
