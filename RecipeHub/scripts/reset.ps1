# DANGER: delete ALL RecipeHub data (database and uploaded images) and stop the containers. Your .env is kept.
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
Write-Host 'WARNING: this permanently deletes every user, recipe, review, comment and uploaded image.' -ForegroundColor Red
Write-Host 'It cannot be undone. Run scripts\backup.ps1 first if you might want the data back.' -ForegroundColor Red
$answer = Read-Host 'Type DELETE to wipe all data'
if ($answer -cne 'DELETE') { Write-Host 'Cancelled. Nothing was changed.'; exit 1 }
docker compose down --volumes
Write-Host 'All data deleted. Run scripts\start.ps1 to start fresh.'
