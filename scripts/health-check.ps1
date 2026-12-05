$ErrorActionPreference = "Stop"
$api = "http://localhost:8080/api/health"
Write-Host "Kiem tra backend..." -NoNewline
try {
    $r = Invoke-WebRequest -Uri $api -UseBasicParsing -TimeoutSec 5
    if ($r.StatusCode -eq 200) { Write-Host " OK" -ForegroundColor Green }
    else { Write-Host " FAIL ($($r.StatusCode))" -ForegroundColor Red; exit 1 }
} catch {
    Write-Host " FAIL ($($_.Exception.Message))" -ForegroundColor Red
    exit 1
}