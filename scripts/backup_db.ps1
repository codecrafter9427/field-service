# Field Service — Postgres dump helper (Windows PowerShell)
# Usage (from products/field-service):
#   .\scripts\backup_db.ps1
#   .\scripts\backup_db.ps1 -OutDir .\backups

param(
    [string]$OutDir = ".\backups"
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$stamp = Get-Date -Format "yyyyMMdd_HHmmss"
$outFile = Join-Path (Resolve-Path $OutDir) "field_service_$stamp.dump"

Write-Host "Dumping field_service to $outFile ..."
cmd /c "docker compose exec -T db pg_dump -U field_service -d field_service -Fc > `"$outFile`""
if (-not (Test-Path $outFile)) { throw "Dump failed — file not created" }
Write-Host "Done. Size: $((Get-Item $outFile).Length) bytes"
Write-Host "Restore drill: see BACKUP.md"
