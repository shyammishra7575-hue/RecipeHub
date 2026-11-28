# Start RecipeHub with Docker Compose (Windows PowerShell 5.1+ or PowerShell 7).
# First run: creates .env from .env.example with strong random secrets. Existing .env files are never overwritten.
# If scripts are blocked:  powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { Write-Error 'Docker is not installed. See README > Prerequisites.'; exit 1 }
docker info *> $null
if ($LASTEXITCODE -ne 0) { Write-Error 'Docker is installed but not running. Start Docker Desktop and retry.'; exit 1 }

function New-Secret {
  $bytes = New-Object byte[] 36
  [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
  ([Convert]::ToBase64String($bytes) -replace '[/+=]', '').Substring(0, 40)
}

if (-not (Test-Path .env)) {
  Write-Host 'Creating .env with random secrets...'
  $lines = Get-Content .env.example
  foreach ($key in 'POSTGRES_PASSWORD', 'DB_APP_PASSWORD', 'JWT_SECRET') {
    $secret = New-Secret
    $lines = $lines -replace "^$key=CHANGE_ME$", "$key=$secret"
  }
  # UTF-8 without BOM and LF endings so Docker Compose reads it cleanly.
  [System.IO.File]::WriteAllText((Join-Path (Get-Location) '.env'), (($lines -join "`n") + "`n"))
}

if (Select-String -Path .env -Pattern '^(POSTGRES_PASSWORD|DB_APP_PASSWORD|JWT_SECRET)=CHANGE_ME$' -Quiet) {
  Write-Error 'Your .env still contains CHANGE_ME placeholders. Replace them, or delete .env to regenerate it.'; exit 1
}

$port = (Select-String -Path .env -Pattern '^APP_PORT=(.*)$').Matches.Groups[1].Value
if (-not $port) { $port = '3000' }

Write-Host 'Building and starting containers (the first build can take several minutes)...'
docker compose up --build -d
if ($LASTEXITCODE -ne 0) { Write-Error 'docker compose failed. See the output above.'; exit 1 }

Write-Host 'Waiting for the app to become healthy...'
for ($i = 0; $i -lt 90; $i++) {
  $id = docker compose ps -q frontend
  $status = if ($id) { docker inspect -f '{{.State.Health.Status}}' $id } else { 'starting' }
  if ($status -eq 'healthy') {
    Write-Host "`nRecipeHub is running: http://localhost:$port"
    if (Select-String -Path .env -Pattern '^APP_SEED_ENABLED=true' -Quiet) {
      $demo = (Select-String -Path .env -Pattern '^APP_SEED_DEMO_PASSWORD=(.*)$').Matches.Groups[1].Value
      Write-Host "Demo login: maria@recipehub.local / $demo  (admin: admin@recipehub.local)"
    }
    exit 0
  }
  Start-Sleep -Seconds 2
}
Write-Error 'The app did not become healthy in time. Check: docker compose ps   and   docker compose logs backend'
exit 1
