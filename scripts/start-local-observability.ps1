$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$observability = Join-Path $root 'observability'
$envFile = Join-Path $observability '.env'
$tokenFile = Join-Path $observability 'prometheus-token'

if (-not (Test-Path -LiteralPath $envFile)) {
    $token = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
    $password = 'Kbl!' + [guid]::NewGuid().ToString('N')
    $values = @(
        'OBSERVABILITY_TOKEN="' + $token + '"'
        'GRAFANA_ADMIN_PASSWORD="' + $password + '"'
    )
    [System.IO.File]::WriteAllLines($envFile, $values, [System.Text.UTF8Encoding]::new($false))
}

$settings = @{}
foreach ($line in Get-Content -LiteralPath $envFile) {
    $parts = $line -split '=', 2
    if ($parts.Count -eq 2) { $settings[$parts[0].Trim()] = $parts[1].Trim().Trim('"') }
}
if ([string]::IsNullOrWhiteSpace($settings['OBSERVABILITY_TOKEN']) -or
    [string]::IsNullOrWhiteSpace($settings['GRAFANA_ADMIN_PASSWORD'])) {
    throw 'observability/.env must contain non-empty OBSERVABILITY_TOKEN and GRAFANA_ADMIN_PASSWORD values.'
}

[System.IO.File]::WriteAllText($tokenFile, $settings['OBSERVABILITY_TOKEN'], [System.Text.UTF8Encoding]::new($false))
$listener = Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listener) { throw "Port 8081 is already in use by process $($listener.OwningProcess). Stop that local process before starting the observability backend." }

Push-Location $root
try {
    docker compose --env-file $envFile --profile observability up -d postgres prometheus grafana
    if ($LASTEXITCODE -ne 0) { throw 'Could not start local PostgreSQL, Prometheus and Grafana.' }
} finally {
    Pop-Location
}

$env:OBSERVABILITY_TOKEN = $settings['OBSERVABILITY_TOKEN']
$env:SPRING_PROFILES_ACTIVE = 'local-observability'
$env:SERVER_PORT = '8081'
Write-Host 'Starting the local KRICKBUZZ backend on port 8081.'
Write-Host 'Grafana: http://localhost:3000 (admin password is in observability/.env).'
Write-Host 'Realtime check: in another terminal run node scripts/ws-realtime-check.mjs.'

Push-Location (Join-Path $root 'backend')
try {
    .\mvnw.cmd spring-boot:run
} finally {
    Pop-Location
}
