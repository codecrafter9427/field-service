# Field Service — Database Design

Sources: `backend/app/models/*`, `backend/app/models/base.py`, Alembic versions under `backend/alembic/versions/`.

## Conventions

| Convention | Implementation |
| --- | --- |
| Primary keys | UUID (`UUIDPrimaryKeyMixin`) |
| Timestamps | `created_at` / `updated_at` timezone-aware (`TimestampMixin`) |
| Multi-tenant | `organization_id` FK → `organizations` (`OrganizationScopedMixin`) |
| Soft archive | `archived_at` nullable (`SoftArchiveMixin`) on org, users, customers, locations, assets, work orders |
| Enums | Stored as strings (`models/enums.py`) |

## Migrations (Alembic)

| Revision file | Purpose |
| --- | --- |
| `20261126_0001_m1_initial_schema.py` | Core schema |
| `20261126_0002_m2_scheduled_windows.py` | `scheduled_start` / `scheduled_end` |
| `20261127_0003_m5_offline_sync.py` | `job_activities.client_operation_id` + partial unique |
| `20261127_0004_m6_portal_links.py` | `customer_portal_links` |

## Entity-relationship diagram

```mermaid
erDiagram
  organizations ||--o{ users : has
  organizations ||--o{ customers : has
  organizations ||--o{ work_orders : has
  customers ||--o{ service_locations : has
  customers ||--o{ assets : has
  service_locations ||--o{ assets : optional
  customers ||--o{ work_orders : requests
  service_locations ||--o{ work_orders : optional
  assets ||--o{ work_orders : optional
  users ||--o{ work_order_assignments : technician
  work_orders ||--o{ work_order_assignments : assigned
  work_orders ||--o{ checklists : has
  checklists ||--o{ checklist_items : contains
  work_orders ||--o{ job_activities : timeline
  work_orders ||--o{ time_entries : labor
  work_orders ||--o{ parts_used : parts
  work_orders ||--o{ attachments : meta
  work_orders ||--o{ customer_signoffs : ack
  work_orders ||--o{ customer_portal_links : portal
  organizations ||--o{ audit_events : audit
  users ||--o{ audit_events : actor

  organizations {
    uuid id PK
    string name
    string slug UK
    timestamptz archived_at
  }

  users {
    uuid id PK
    uuid organization_id FK
    string email
    string password_hash
    string role
    bool is_active
  }

  customers {
    uuid id PK
    uuid organization_id FK
    string name
  }

  service_locations {
    uuid id PK
    uuid customer_id FK
    string address_line1
    string city
  }

  assets {
    uuid id PK
    uuid customer_id FK
    uuid service_location_id FK
    string name
    string serial_number
  }

  work_orders {
    uuid id PK
    uuid organization_id FK
    uuid customer_id FK
    string status
    string priority
    timestamptz scheduled_start
    timestamptz scheduled_end
    numeric labor_rate
  }

  work_order_assignments {
    uuid id PK
    uuid work_order_id FK
    uuid technician_id FK
    timestamptz assigned_at
  }

  checklists {
    uuid id PK
    uuid work_order_id FK
    string name
  }

  checklist_items {
    uuid id PK
    uuid checklist_id FK
    bool is_completed
    timestamptz updated_at
  }

  job_activities {
    uuid id PK
    uuid work_order_id FK
    string activity_type
    uuid client_operation_id
  }

  customer_portal_links {
    uuid id PK
    uuid work_order_id FK
    string token_hash UK
    timestamptz expires_at
    timestamptz revoked_at
  }
```

## Table catalog

| Table | Model | Notes |
| --- | --- | --- |
| `organizations` | `Organization` | Unique `slug` |
| `users` | `User` | Unique `(organization_id, email)`; roles admin/dispatcher/technician |
| `customers` | `Customer` | Org-scoped |
| `service_locations` | `ServiceLocation` | FK customer CASCADE |
| `assets` | `Asset` | Optional location; warranty date; maintenance notes |
| `work_orders` | `WorkOrder` | Status/priority strings; schedule window; rates; soft archive |
| `work_order_assignments` | `WorkOrderAssignment` | Latest assignment by `assigned_at` drives tech access |
| `checklists` / `checklist_items` | `Checklist` / `ChecklistItem` | Item `updated_at` is concurrency token |
| `job_activities` | `JobActivity` | Notes/status/etc.; optional `client_operation_id` |
| `time_entries` | `TimeEntry` | Labor minutes; correction flag |
| `parts_used` | `PartUsed` | Name, qty, optional unit_cost |
| `attachments` | `Attachment` | **Metadata only** — binary upload not implemented |
| `customer_signoffs` | `CustomerSignoff` | Acknowledgement text; not certified e-sign |
| `audit_events` | `AuditEvent` | JSONB payload |
| `customer_portal_links` | `CustomerPortalLink` | `token_hash` unique; expiry + revoke |

## Work order statuses & priorities

From `models/enums.py`:

- Status: `draft` → `scheduled` → `en_route` → `in_progress` → `waiting_for_parts` → `completed` / `cancelled`
- Priority: `low` | `normal` | `high` | `urgent`

## Offline / sync schema details (M5)

Migration `20261127_0003_m5_offline_sync.py`:

- Columns on `job_activities`: `client_operation_id`, `client_occurred_at`
- Partial unique index: `(organization_id, client_operation_id)` **WHERE** `client_operation_id IS NOT NULL`

Optimistic concurrency for status/checklist uses existing `updated_at` columns — **no separate version column**.

## Portal schema details (M6)

- `token_hash` CHAR/string 64 (hex SHA-256 of peppered raw token — M7 pepper)
- Raw token never stored
- Scoped to single `work_order_id`

## Indexing patterns observed

- FK columns commonly indexed (`customer_id`, `work_order_id`, `status`, `scheduled_start`, …)
- Portal `token_hash` unique + indexed
- User email indexed; org+email unique

## Seed expectations

`backend/scripts/seed.py` (per README): 12 customers, 15 assets, 20 work orders with recurring history for Service Memory, 5+ technicians, checklists/activities/time/parts/signoffs/audit, one active portal link, second org for isolation tests.

## Design tradeoffs visible in schema

1. **String enums** — flexible for MVP; app validates allowed sets in handlers.
2. **Assignment history** — multiple rows; “current tech” = latest `assigned_at` (permissions helper).
3. **Attachment metadata without blob store** — table ready; API stubbed.
4. **Soft archive** — keeps history for Service Memory / reports without hard deletes on core entities.
