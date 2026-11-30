# Field Service — Product Overview

**Portfolio product (Agent C).** Scheduling, dispatch, and job execution MVP for maintenance, repair, and installation businesses.  
**Current milestone:** 7 · **API version:** `0.7.0` · **Ports:** Postgres `5434`, API `8003`, web `3003`.

Sources: `README.md`, `MVP_SPEC.md`, `backend/app/main.py`.

## Problem it solves

Dispatchers need to manage customers, assets, work orders, and technician schedules. Technicians need an agenda and the ability to update job status, notes, and checklists — including when offline. Customers need a read-only status view without staff login.

## Who uses it

| Role | Surface | Capabilities (as implemented) |
| --- | --- | --- |
| Admin / Dispatcher | Next.js web (`web/`) | Customers, locations, assets, work orders, assign, schedule overlap warnings, reports, printable service report, portal link create/revoke, AI Assist, Insights connector |
| Technician | KMP Android app (`mobile/androidApp`) + API | Assigned jobs only; agenda; notes; checklist toggles; status changes; offline UUID queue; financial fields redacted |
| Customer (link) | Public web `/status/[token]` | Read-only redacted job status; no login |

Seeded demo users (password `demo`): `admin@demo.local`, `dispatcher@demo.local`, `tech@demo.local` … `tech5@demo.local`, plus `other@demo.local` for tenant isolation.

## Core workflows

1. **Dispatch:** Create customer → location/asset → work order → assign technician → schedule with optional overlap warning (warn, do not block).
2. **Execute (online):** Tech opens agenda → job detail → add notes, toggle checklist, PATCH status.
3. **Execute (offline M5):** Queue note / checklist / status locally → drain on reconnect → handle `409` conflicts explicitly (Keep local / Take server).
4. **Close-out (web):** Acknowledgement signoff (not certified e-sign), printable report (browser print), AI service-report draft + human approve.
5. **Customer visibility (M6):** Dispatcher creates portal link → customer opens `/status/{raw_token}` → redacted payload only.
6. **Insights (M6):** Sibling product pulls org aggregates via `/api/v1/connectors/insights/v1/*` (admin/dispatcher Bearer).

## Differentiator — Service Memory

Search recorded job history by asset/customer/query; keyword theme counts; AI summarizes recurring failures and suggests follow-up from **recorded history only** (`backend/app/services/service_memory.py`, `POST /api/v1/ai/service-memory`).

## Stack (actual)

| Layer | Technology |
| --- | --- |
| Web | Next.js + TypeScript (`web/`) |
| Backend | FastAPI, Pydantic, SQLAlchemy, Alembic (`backend/`) |
| DB | PostgreSQL 16 via Docker Compose host port **5434** |
| Mobile | Kotlin Multiplatform shared + Jetpack Compose Android (`mobile/`) |
| AI | `AIProvider` + `DemoAIProvider` default; optional local Ollama — **no paid APIs** |

## Milestone summary

| Milestone | Delivered |
| --- | --- |
| M1 | Postgres, models, Alembic, demo auth, seed, health |
| M2 | CRUD, assign, overlap warnings, agenda API, dispatcher web |
| M3 | DemoAI + optional Ollama, service report / job prep / Service Memory |
| M4 | Printable report, acknowledgement, assets, labor/parts reports, KMP clients |
| M5 | Offline UUID op queue; note idempotency; status/checklist `base_updated_at` → 409 |
| M6 | Portal links, signed staff tokens, rate limits, Insights connector, CI/backup docs |
| M7 | Tech role hardening, peppered portal hashes, TTL 240, readiness, CI web+Android assemble, release signing path |

## Honest limits (current code)

- Acknowledgement is **not** a certified electronic signature (`CustomerSignoff` model comment; README).
- Print = browser Print / Save as PDF — no server PDF engine.
- Offline sync = **notes + checklist + status only** — not attachments, signoff, or time.
- Auth = portfolio-grade HMAC bearer (`fs1.…`) — not a full IdP; **not** a security certification.
- In-memory rate limits reset per process (`backend/app/core/rate_limit.py`).
- Attachments API is Coming Soon stub (`backend/app/api/v1/attachments.py`); metadata table exists.
- iOS HTTP transport throws 501 stub; iOS UI deferred (`mobile/shared/src/iosMain/.../HttpTransport.ios.kt`).
- Android release APK uses debug signing unless local `keystore.properties` — not store-published.
- No paid maps, push, or PDF SDKs.

## What “done” means for interviews

You can demo: seed → login → dispatch → overlap warning → tech agenda (Android or API) → offline drain/conflict → portal status page → Service Memory → Insights summary — all without paid AI.
