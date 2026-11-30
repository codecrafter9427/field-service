# Field Service — UI Redesign Plan (Phase 2)

**Scope:** Visual/UX modernization of web (`web/`) and Android Compose UI (`mobile/androidApp/`).  
**Out of scope:** Interview docs regeneration, API/contract changes, shared KMP sync logic changes, store publish, commit/push.

## Goals

1. Professional **field ops** look — schedule/job status readable at a glance  
2. High-visibility technician actions (status changes, sync, conflicts)  
3. Strong mobile usability (web responsive shell + Android touch targets)  
4. Offline/sync status always obvious  
5. Readable service reports (screen + print)  
6. Preserve portal, offline sync, and tech-role behavior exactly  

## Visual identity — “Field Ops Steel”

| Token | Role |
| --- | --- |
| Cool paper `#F2F5F7` | App working surface (not cream/terracotta AI default) |
| Charcoal navy `#1A2332` | Primary ink |
| Field green `#0B6E4F` | Brand / success / completed |
| Safety orange `#E85D04` | High-visibility primary actions |
| Steel `#3D5A6C` | Secondary chrome / borders |
| Semantic status hues | draft gray · scheduled blue · en_route amber · in_progress teal · waiting purple-brown · completed green · cancelled muted |

**Typography:** Barlow (display/brand) + Source Sans 3 (UI body) via `next/font`.  
**Android:** Material 3 color scheme aligned to the same tokens; shared Kotlin logic untouched.

**Avoid:** Excess glass/blur, multi-layer neon gradients, purple-on-white, cream+serif terracotta, dense broadsheet rules.

## Web workstreams

| Area | Change | Preserve |
| --- | --- | --- |
| `globals.css` + root layout fonts | New tokens, status badge system, shell, tables, print | All class hooks used by pages |
| `AppShell` | Clearer brand, role chip, mobile nav scroll, denser ops chrome | Auth gate, nav routes, logout |
| Login | Brand-first single composition, clearer demo hint | `demoLogin` / session save |
| Dashboard | Metric strip + quick actions (ops board, not dashboard soup) | Same API loads |
| Schedule / Work Orders | StatusBadge component on status cells | All CRUD/portal/sync fields |
| Customer `/status/[token]` | Large status signal, scannable visit card | Public API payload only |
| Reports print | Typography + section hierarchy; print CSS | Signoff + print flows |
| AI / Customers / Assets / Reports list | Inherit new CSS; light heading polish | Existing handlers |

## Android workstreams

| Area | Change | Preserve |
| --- | --- | --- |
| `Theme.kt` + `MainActivity` | Field Ops Material 3 theme | Entry → AgendaScreen |
| `AgendaScreen` (+ small UI helpers) | Sync bar, status chips, large status actions, conflict cards, job list readability | `AgendaRepository` / queue / drain / conflict resolve APIs |
| Shared KMP | **No logic changes** | OfflineQueue, SyncRepository, ApiClient |

## Validation

1. `cd web && npm run lint && npm run typecheck && npm run build`  
2. `cd backend && pytest -q` (if DB available)  
3. `cd mobile && gradlew :shared:testDebugUnitTest :androidApp:assembleDebug` (if JDK/SDK available)

## Deliverables

- This plan  
- Implemented UI changes  
- `docs/UI_CHANGELOG.md` with files changed, results, remaining debt  
