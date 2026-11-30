#!/usr/bin/env bash
# Field Service — Postgres dump helper
# Usage (from products/field-service):
#   ./scripts/backup_db.sh
#   OUT_DIR=./backups ./scripts/backup_db.sh

set -euo pipefail
OUT_DIR="${OUT_DIR:-./backups}"
mkdir -p "$OUT_DIR"
STAMP="$(date +%Y%m%d_%H%M%S)"
OUT_FILE="$OUT_DIR/field_service_${STAMP}.dump"

echo "Dumping field_service to $OUT_FILE ..."
docker compose exec -T db pg_dump -U field_service -d field_service -Fc > "$OUT_FILE"
echo "Done. Size: $(wc -c < "$OUT_FILE") bytes"
echo "Restore drill: see BACKUP.md"
