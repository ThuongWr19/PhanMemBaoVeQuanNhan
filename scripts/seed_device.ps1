# scripts\seed-device.ps1
$ErrorActionPreference = "Stop"

$secret = "dev-hmac-secret-please-change-in-prod-32bytes-min"

# 1. Sinh machineCode + qrSig
$machineCode = [guid]::NewGuid().ToString()
$hmac = New-Object System.Security.Cryptography.HMACSHA256
$hmac.Key = [System.Text.Encoding]::UTF8.GetBytes($secret)
$hash = $hmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($machineCode))
$base64 = [System.Convert]::ToBase64String($hash)
$qrSig = $base64.Replace('+','-').Replace('/','_').TrimEnd('=')

Write-Host "machineCode = $machineCode" -ForegroundColor Cyan
Write-Host "qrSig       = $qrSig" -ForegroundColor Cyan

# 2. Lấy soldierId QN001 từ DOCKER Postgres
$soldierIdRaw = docker exec baove-db psql -U baove -d baove -t -A -c "SELECT id FROM soldiers WHERE service_number='QN001' LIMIT 1;"
if (-not $soldierIdRaw) {
    Write-Host "LOI: Khong co soldier QN001 trong Docker DB." -ForegroundColor Red
    Write-Host "Chay: docker exec -i baove-db psql -U baove -d baove < scripts\seed-soldiers.sql" -ForegroundColor Yellow
    exit 1
}
$soldierId = $soldierIdRaw.Trim()
Write-Host "soldierId   = $soldierId" -ForegroundColor Cyan

# 3. Insert device vào DOCKER Postgres
$sql = "INSERT INTO devices (soldier_id, platform, brand, model, android_version, android_id, imei, machine_code, qr_signature, qr_signature_issued_at, app_version, active) VALUES ($soldierId, 'ANDROID', 'Test', 'TestDevice', '14', 'seed-android-id', '000000000000000', '$machineCode', '$qrSig', now(), '1.0.0', true) RETURNING id;"

$sql | docker exec -i baove-db psql -U baove -d baove -t -A

Write-Host "`nDevice da tao trong Docker DB." -ForegroundColor Green
Write-Host "Chay tiep: .\test_event.ps1" -ForegroundColor Green