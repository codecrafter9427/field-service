# Field Service — Android / KMP Mobile Deep Dive

Sources: `mobile/README.md`, `mobile/shared/**`, `mobile/androidApp/**`, backend M5/M7 sync contracts.

## Module layout

| Module | Path | Role |
| --- | --- | --- |
| Shared KMP | `mobile/shared/` | commonMain logic + androidMain / iosMain actuals |
| Android UI | `mobile/androidApp/` | Jetpack Compose; `MainActivity` → `AgendaScreen` |
| Root Gradle | `mobile/settings.gradle.kts`, `build.gradle.kts` | Multi-module project |

Open in Android Studio: folder `products/field-service/mobile` (contains `settings.gradle.kts`).  
App version (M7): `versionName 0.7.0` / `versionCode 7` (see `mobile/README.md`).

## commonMain vs platform actuals

### commonMain (`mobile/shared/src/commonMain/kotlin/com/businessai/fieldservice/`)

| Package / file | Responsibility |
| --- | --- |
| `models/Models.kt` | Agenda, JobDetail, SyncOp, badges, conflict enums |
| `api/ApiClient.kt` | Login, agenda, job detail, note/status/checklist writes |
| `api/HttpTransport.kt` | `expect class HttpTransport` |
| `api/JsonLite.kt` | Lightweight JSON field extraction (no kotlinx.serialization dependency for queue codec) |
| `agenda/AgendaRepository.kt` | Agenda load with demo stub fallback |
| `sync/OfflineQueue.kt` | FIFO queue, statuses, codec, `QueueStore` interface |
| `sync/SyncRepository.kt` | Offline apply, drain, conflict resolve, job cache overlay |
| `Platform.kt` | `expect` helpers (`randomUuid`, `currentTimeIso`, …) |

### androidMain

| File | Responsibility |
| --- | --- |
| `api/HttpTransport.android.kt` | Real HTTP via platform networking |
| `sync/FileQueueStore.kt` | Persist queue to app files (`offline_sync_queue.txt`) |
| `Platform.android.kt` | Android actuals for UUID / time |

### iosMain (stub / deferred)

| File | Behavior |
| --- | --- |
| `api/HttpTransport.ios.kt` | Throws `HttpException(501, "iOS HTTP transport Coming Soon…")` |
| `Platform.ios.kt` | Platform stubs only |

**There is no iOS UI target in this repo.** Android is the live demo path.

## ApiClient contract

Default base URL: `http://10.0.2.2:8003/api/v1` (emulator → host).

| Method | HTTP | Notes |
| --- | --- | --- |
| `demoLogin` | `POST /auth/demo-login` | Stores opaque Bearer; do not parse `fs1.…` |
| `fetchAgenda` | `GET /assignments/agenda` | Maps assignment rows to `WorkOrderSummary` |
| `fetchJobDetail` | `GET /work-orders/{id}` + activities + checklists | Assembles `JobDetail` including `updated_at` |
| `postNote` | `POST /work-orders/{id}/notes` | Sends `client_operation_id` + `client_occurred_at` |
| `patchStatus` | `PATCH /work-orders/{id}` | Requires `base_updated_at` |
| `patchChecklistItem` | `PATCH /checklists/items/{id}` | Requires `base_updated_at` |

`ConflictException` / `HttpException.toConflictOrRethrow()` parse HTTP **409** bodies for `details.server`.

## Offline queue design

### SyncOp shape (`Models.kt`)

- `id` — UUID (also used as note `client_operation_id`)
- `entityType` — `NOTE` | `CHECKLIST_ITEM` | `WORK_ORDER_STATUS`
- `entityId`, `workOrderId`, `operation` (`CREATE` / `UPDATE`)
- `payloadJson`, `baseUpdatedAt`, `localTimestamp`
- `status` — `PENDING` → `SYNCING` → `SYNCED` | `FAILED` | `CONFLICT`
- `retryCount`, `lastError`, `serverSnapshotJson`

### OfflineQueue (`OfflineQueue.kt`)

- Pluggable `QueueStore` (tests: `InMemoryQueueStore`; Android: `FileQueueStore`)
- FIFO `drainCandidates()` = PENDING + FAILED (not CONFLICT)
- Conflicts are **never auto-cleared**
- `resolveKeepLocal` → PENDING with refreshed base
- `resolveTakeServer` → remove op
- Persistence codec: line-oriented `SyncOpCodec` with `\u001f` separators (no kotlinx.serialization required)

### SyncRepository orchestration

1. **Offline mutations** update in-memory `jobCache` optimistically and enqueue ops.
2. **drain()** logs in if needed; for each candidate:
   - Skip work orders already blocked by a conflict
   - Call API; on success `markSynced`; on 409 `markConflict` + block WO; else `markFailed`
3. `removeSynced()` after drain
4. **resolveConflict**: TAKE_SERVER drops op + refresh; KEEP_LOCAL refreshes base from server then re-queues

Badges: `NONE` / `PENDING` / `SYNCING` / `CONFLICT` / `FAILED` (`badgeFor`).

## Server sync contract (must match backend)

| Op | Idempotency / concurrency | Conflict |
| --- | --- | --- |
| Note CREATE | `client_operation_id` unique per org (partial unique index) | Replay returns same activity (200), not 409 |
| Status UPDATE | `base_updated_at` must match WO `updated_at` | Stale → **409** `{error:{code:"conflict", details:{server}}}` |
| Checklist UPDATE | `base_updated_at` must match item `updated_at` | Same 409 shape |

Technicians may only PATCH status (+ `base_updated_at`) on assigned jobs (M7 `tech_allowed_update_fields`).

## Offline scope — honest limits

**In scope:** notes, checklist item completion, work-order status.  
**Out of scope (explicit backlog):** attachments, signoff, time entries offline.

Job must be opened online first (`requireJob` → “not cached — open detail online first”).

## Android UI

- `MainActivity` hosts `AgendaScreen` under MaterialTheme
- UI features (per README + Compose): agenda → job detail, offline edits, sync badges, Drain queue / Sync now, conflict Keep local / Take server
- If API down at login: demo stub jobs (`source=demo`); queued edits still persist locally

## Build / release (M7)

```bash
cd mobile
./gradlew :shared:testDebugUnitTest
./gradlew :androidApp:assembleDebug
./gradlew :androidApp:assembleRelease
```

- Unit test: `shared/src/commonTest/.../OfflineQueueTest.kt`
- Release: optional `keystore.properties` (gitignored); else debug signing fallback
- Debug: cleartext HTTP allowed (emulator/LAN); Release: cleartext off, `allowBackup` false

## Interview talking points

1. **Why KMP?** Share sync/API/models; keep Compose native for Android; defer iOS UI.
2. **Why UUID ops?** Note idempotency + conflict identity across retries.
3. **Why never silent overwrite?** Field techs and dispatchers both mutate; 409 + explicit resolve protects trust.
4. **Why file queue?** Survive process death without a heavy local DB for MVP scope.
5. **Why opaque tokens?** M6 signed format; clients must not parse payload.
