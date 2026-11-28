# Restore a backup made by backup.ps1 / backup.sh.  Usage: .\scripts\restore.ps1 backups\<timestamp>
# WARNING: this REPLACES the current database and uploaded images with the backup's contents.
param([Parameter(Mandatory = $true)][string]$Source)
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if (-not (Test-Path (Join-Path $Source 'recipehub.dump'))) {
  Write-Error "No recipehub.dump in '$Source'. Pass a folder created by the backup script, e.g. backups\20260101-120000"
}

Write-Host "WARNING: this will REPLACE all current RecipeHub data with the backup in '$Source'." -ForegroundColor Yellow
Write-Host 'Data created after that backup will be permanently lost. Consider running scripts\backup.ps1 first.' -ForegroundColor Yellow
$answer = Read-Host 'Type RESTORE to continue'
if ($answer -cne 'RESTORE') { Write-Host 'Cancelled. Nothing was changed.'; exit 1 }

docker compose stop backend frontend
docker compose up -d db
docker compose cp (Join-Path $Source 'recipehub.dump') db:/tmp/recipehub.dump
Write-Host 'Restoring database...'
docker compose exec -T db sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists --no-owner --role="$POSTGRES_USER" /tmp/recipehub.dump && rm -f /tmp/recipehub.dump'
if ($LASTEXITCODE -ne 0) { Write-Error 'pg_restore failed. See the output above.' }

$uploads = Join-Path $Source 'uploads'
if (Test-Path $uploads) {
  Write-Host 'Restoring uploaded images...'
  docker compose cp "$uploads/." backend:/app/data/uploads/
}
docker compose up -d
Write-Host 'Restore complete. The app is starting again.'
