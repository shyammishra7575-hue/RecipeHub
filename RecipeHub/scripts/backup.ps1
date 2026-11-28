# Back up the RecipeHub database and uploaded images into .\backups\<timestamp>\ (Windows PowerShell).
# Safe to run while the app is up. Requires the stack to be running.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$dest = Join-Path 'backups' $stamp
New-Item -ItemType Directory -Force -Path $dest | Out-Null

Write-Host 'Dumping database...'
# The dump is written inside the container and copied out, so PowerShell never re-encodes the binary file.
docker compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom --file=/tmp/recipehub.dump'
if ($LASTEXITCODE -ne 0) { Write-Error 'pg_dump failed. Is the stack running? (docker compose ps)' }
docker compose cp db:/tmp/recipehub.dump (Join-Path $dest 'recipehub.dump')
docker compose exec -T db rm -f /tmp/recipehub.dump

Write-Host 'Copying uploaded images...'
docker compose cp backend:/app/data/uploads (Join-Path $dest 'uploads')

Write-Host "Backup written to $dest"
Write-Host 'Keep backups somewhere safe: they contain user accounts (password hashes) and email addresses.'
