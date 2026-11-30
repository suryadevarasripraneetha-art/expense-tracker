# Creates the expense_app user and the two databases in your local PostgreSQL.
# Usage (from the project folder):   powershell -ExecutionPolicy Bypass -File db\setup-db.ps1
# psql will ask for the *postgres* superuser password - type it yourself.

$root = Split-Path $PSScriptRoot -Parent
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { Write-Error ".env not found. Copy .env.example to .env first."; exit 1 }

# Read DB_PASSWORD from .env into this process only (not printed).
foreach ($line in Get-Content $envFile) {
    if ($line -match '^\s*DB_PASSWORD\s*=\s*(.+?)\s*$') { $env:DB_PASSWORD = $Matches[1] }
}
if (-not $env:DB_PASSWORD) { Write-Error "DB_PASSWORD missing in .env"; exit 1 }

$psql = 'D:\DevTools\PostgreSQL\16\bin\psql.exe'
if (-not (Test-Path $psql)) { $psql = 'psql' }

& $psql -h localhost -U postgres -d postgres -f (Join-Path $PSScriptRoot 'create-databases.sql')
if ($LASTEXITCODE -eq 0) { Write-Host "`nDatabase setup complete." -ForegroundColor Green }
else { Write-Host "`nDatabase setup failed (exit $LASTEXITCODE)." -ForegroundColor Red }
