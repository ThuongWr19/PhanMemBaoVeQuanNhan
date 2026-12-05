# scripts\register-and-test.ps1
$ErrorActionPreference = "Stop"
$api = "http://localhost:8080"

Write-Host "1) Dang ky thiet bi qua API..." -ForegroundColor Cyan
$regBody = @{
    fullName = "Nguyen Van An"
    serviceNumber = "QN001"
    birthDate = "2000-01-15"
    rank = "Binh nhat"
    position = "Chien sy"
    unitId = 4
    phone = "0901111111"
    deviceBrand = "Samsung"
    deviceModel = "Galaxy A54"
    androidVersion = "14"
    androidId = "abc123def456"
    imei = "123456789012345"
    appVersion = "1.0.0"
} | ConvertTo-Json

$reg = Invoke-RestMethod "$api/api/public/registrations" -Method Post -ContentType "application/json" -Body $regBody
$machineCode = $reg.machineCode
$qrSig = $reg.qrSignature
Write-Host "   => registrationId = $($reg.registrationId)" -ForegroundColor Green
Write-Host "   => machineCode    = $machineCode" -ForegroundColor Green
Write-Host "   => qrSig          = $qrSig" -ForegroundColor Green

Write-Host "`n2) Gui event RED..." -ForegroundColor Cyan
$body = @{
    machineCode = $machineCode
    qrSignature = $qrSig
    events = @(
        @{
            eventCode = "test-evt-" + (Get-Random)
            eventType = "DELIBERATE_ACCESS"
            severity = "RED"
            domain = "vn88.com"
            category = "GAMBLING"
            occurredAt = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
            detail = '{"test":true}'
        }
    )
} | ConvertTo-Json -Depth 5

$resp = Invoke-RestMethod "$api/api/public/events" -Method Post -ContentType "application/json" -Body $body
Write-Host "   => received=$($resp.received) accepted=$($resp.accepted) dup=$($resp.duplicated)" -ForegroundColor Green

Write-Host "`n3) Xem log backend..." -ForegroundColor Cyan
Start-Sleep -Seconds 1
docker logs baove-backend --tail 10 | Select-String "EVENT INGEST|WS PUSH"