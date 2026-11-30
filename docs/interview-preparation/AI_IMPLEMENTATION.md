# Field Service — AI Implementation

Sources: `backend/app/ai/*`, `backend/app/api/v1/ai.py`, `backend/app/services/service_memory.py`, `backend/app/services/checklist_templates.py`, `web/src/app/(app)/ai/page.tsx`, README AI section.

## Design principles (enforced in code)

1. **Backend-only** — clients call `/api/v1/ai/*`; no client-side model keys.
2. **No paid APIs** — default `DemoAIProvider`; optional **local** Ollama.
3. **Human confirmation** — drafts require edit/approve; checklist suggestions need confirm.
4. **AI cannot** complete jobs, certify safety, or sign for customers (prompts + approve path).
5. **Service Memory** summarizes **recorded history only** — search runs in SQL first.

## Provider pattern

```mermaid
flowchart LR
  Settings["settings.ai_provider"] --> Factory["get_ai_provider()"]
  Factory -->|demo or default| Demo["DemoAIProvider"]
  Factory -->|ollama| Ollama["OllamaAIProvider"]
  Ollama -->|ping fail / error| Demo
```

Files:

| File | Role |
| --- | --- |
| `ai/provider.py` | `AIProvider` ABC + `get_ai_provider()` factory |
| `ai/demo.py` | Deterministic structured stubs using context |
| `ai/ollama.py` | Local `/api/chat` JSON; fallback to demo |

Interface:

```python
async def generate_structured(*, task: str, input_text: str, context: dict | None) -> dict
```

Tasks: `service_report`, `job_prep`, `service_memory`.

### DemoAIProvider

- Rule/keyword flavoring (e.g. filter/leak notes) grounded in passed context
- Always sets `provider: "demo"`, `labeled_ai: True`
- Works with zero external services

### OllamaAIProvider

- Ping `GET {base}/api/tags` (2s timeout)
- Chat with `format: "json"` and task-specific system/user prompts
- On any failure → DemoAIProvider with `provider: "demo-fallback"`
- Env: `AI_PROVIDER=ollama`, `OLLAMA_BASE_URL`, `OLLAMA_MODEL` (defaults in config)

## HTTP endpoints (`api/v1/ai.py`)

| Method | Path | Behavior |
| --- | --- | --- |
| POST | `/ai/service-report` | Draft sections from notes/transcript + stored notes + parts |
| POST | `/ai/service-report/approve` | Requires `edited=true`; stores attachment metadata + audit; **does not** complete/sign |
| POST | `/ai/job-prep` | History highlights + suggested checklist by job type |
| POST | `/ai/job-prep/confirm-checklist` | Adds **confirmed** items only to checklist |
| POST | `/ai/service-memory` | Search history → theme counts → AI summary |

Access: work-order AI paths use `require_work_order_access` (techs: assigned jobs). Service Memory search is dispatcher-gated in handler (`DispatcherUser` on search endpoint — see `ai.py` around service-memory route).

Responses include `sources` (`AISource`), `requires_confirmation` / explanation text, and `provider` string for UI labeling.

## Service Memory pipeline

`services/service_memory.py`:

1. **Search** org-scoped work orders joined to note/status activities (and asset/customer)
2. Optional filters: `query` (ilike title/description/note/asset), `asset_id`, `customer_id`
3. Build hits + note texts + sources
4. **Theme counts** from fixed `THEME_KEYWORDS` (filter, leak, gasket, …)
5. Pass context (`theme_counts`, `hit_count`, names, titles) into AI provider task `service_memory`

AI must not invent jobs — Ollama prompt and demo provider both ground on context; empty history returns an explicit “no matching” message.

## Job prep + checklist templates

`services/checklist_templates.py` (used by Demo job prep):

- `resolve_job_type` from title / skill / asset type / explicit
- `suggest_checklist_items(job_type)` → label + reason pairs
- Suggestions marked `confirmed: False` until confirm endpoint

## Web UI

`web/src/app/(app)/ai/page.tsx` — dispatcher/tech-facing AI Assist page calling the above endpoints via `web/src/lib/api.ts`. Drafts are labeled for review.

## Tests

`backend/tests/test_ai.py` — drafts, approve gates, job prep confirm, service memory with seed history; runs with `AI_PROVIDER=demo` in CI.

## Interview framing

- **Why DemoAIProvider?** Portfolio demos and CI must never depend on paid APIs or a running LLM.
- **Why confirm gates?** Separates generative assistance from system-of-record mutations.
- **Why SQL search before LLM?** Retrieval is deterministic and tenant-scoped; LLM only summarizes retrieved context.
- **Why attachment metadata on approve?** Persist edited report without claiming e-sign or job completion.
