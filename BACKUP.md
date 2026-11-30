# Field Service — Backup & restore

Portfolio demo guidance for the local Postgres volume (Docker Compose host port **5434**).

## Dump (scripted)

From `products/field-service` with Compose running:

```bash
# macOS / Linux
chmod +x scripts/backup_db.sh
./scripts/backup_db.sh

# Windows PowerShell
.\scripts\backup_db.ps1
```

Manual equivalent:

```bash
docker compose exec -T db pg_dump -U field_service -d field_service -Fc > field_service_backup.dump
```

Plain SQL alternative:

```bash
docker compose exec -T db pg_dump -U field_service -d field_service > field_service_backup.sql
```

## Restore

```bash
# Custom format
docker compose exec -T db pg_restore -U field_service -d field_service --clean --if-exists < field_service_backup.dump

# Or SQL
docker compose exec -T db psql -U field_service -d field_service < field_service_backup.sql
```

After restore, re-run migrations only if the dump is older than `alembic` head:

```bash
cd backend
alembic upgrade head
```

## Restore drill (M7 — do once per pilot setup)

1. `docker compose up -d` and confirm `/health/ready` → `database: ok`
2. Run `./scripts/backup_db.sh` (or `.ps1`) → note dump path + size
3. Optional destructive check on a **scratch** volume/container only: restore dump with `--clean --if-exists`
4. `alembic upgrade head` if needed; `python -m scripts.seed` only if you intentionally want demo data reset
5. Confirm `GET /health` and a dispatcher login still work
6. **Portal links:** raw tokens are never in the DB (SHA-256 + pepper). After restore, previously shared customer URLs only work if the same `SECRET_KEY` is used **and** the hashed rows are present. Otherwise create new portal links from the dispatcher UI.

## Notes

- Default credentials are local placeholders from `.env.example` — not production secrets.
- Volume name: `field_service_pgdata` (see `docker-compose.yml`).
- Customer portal **raw tokens are never stored**; only peppered SHA-256 hashes (`SECRET_KEY` pepper since M7). Restoring a DB does not recover previously shared raw links unless you kept them outside the DB.
- Changing `SECRET_KEY` invalidates existing portal hashes — re-seed or re-issue links after a secret rotation.
- This is a prototype backup path — not a HA / PITR runbook. No store publish / production deploy without further approval.
