# Field Service — UI Changelog (Phase 2)

**Date:** 2026-11-30  
**Identity:** Field Ops Steel (cool paper + charcoal navy + field green + safety orange)  
**Constraint honored:** Portal, offline sync, and tech-role API behavior unchanged. Shared KMP logic untouched. No commit/push / store publish.

## Plan

See [`UI_REDESIGN_PLAN.md`](./UI_REDESIGN_PLAN.md).

## Files changed

### Docs
- `docs/UI_REDESIGN_PLAN.md` (new)
- `docs/UI_CHANGELOG.md` (new)

### Web
- `web/src/app/globals.css` — full design tokens, status badges, shell, metrics, print, mobile nav
- `web/src/app/layout.tsx` — metadata refresh; fonts via CSS `@import` (avoids `next/font` Google fetch at build)
- `web/src/components/AppShell.tsx` — brand mark, role chip, clearer footer / mobile nav chrome
- `web/src/components/StatusBadge.tsx` (new) — semantic job-status pills
- `web/src/app/login/page.tsx` — brand-first login composition
- `web/src/app/(app)/page.tsx` — ops metric strip + quick actions
- `web/src/app/status/[token]/page.tsx` — large status signal on customer portal page
- `web/src/app/(app)/schedule/page.tsx` — StatusBadge + overlap row highlight
- `web/src/app/(app)/work-orders/page.tsx` — StatusBadge, selection/overlap rows, quick status actions
- `web/src/app/(app)/reports/page.tsx` — title polish
- `web/src/app/(app)/reports/print/[id]/page.tsx` — StatusBadge on printable report
- `web/src/app/(app)/ai/page.tsx` — subtitle polish

### Android (UI only)
- `mobile/androidApp/.../ui/theme/FieldServiceTheme.kt` (new) — Material 3 Field Ops palette
- `mobile/androidApp/.../MainActivity.kt` — apply theme + edge-to-edge
- `mobile/androidApp/.../ui/AgendaScreen.kt` — sync bar, status chips, high-vis status/note actions, conflict cards

### Not changed (intentionally)
- `mobile/shared/**` sync/API/models
- Backend / Alembic / portal contracts
- `docs/interview-preparation/**`

## Validation results

| Check | Result |
| --- | --- |
| `web` lint | Pass (clean after font approach fix) |
| `web` typecheck | Pass |
| `web` build | Pass |
| `backend` pytest | **72 passed** |
| `mobile` `:shared:testDebugUnitTest` | Pass (UP-TO-DATE) |
| `mobile` `:androidApp:assembleDebug` | **BUILD SUCCESSFUL** |

Notes:
- Initial `next/font/google` attempt failed at build with `UNABLE_TO_VERIFY_LEAF_SIGNATURE` (local TLS interception). Switched to CSS `@import` with Trebuchet/Segoe fallbacks so production build does not depend on Google at compile time.
- Gradle reported SDK XML version warning (Studio vs cmdline tools) — non-blocking.

## Remaining debt

1. Vendor Barlow/Source Sans locally under `web/public/fonts` for fully offline demos (no Google at runtime either).
2. Customers / Assets pages inherit new CSS but were not deeply restructured (forms still MVP density).
3. Android: no navigation beyond agenda↔detail; no automated Compose UI tests.
4. Work-order “quick status” buttons show a subset of alternate statuses — full list remains in the select (behavior unchanged).
5. Dark theme tokens exist on Android; web stays light ops floor by design.
6. Optional: assembleRelease not re-run this pass (debug assemble validated).
