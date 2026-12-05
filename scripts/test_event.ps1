# scripts\test_event.ps1
$ErrorActionPreference = "Stop"
$api = "http://localhost:8080"

Write-Host "1) Lay device tu DOCKER DB..." -ForegroundColor Cyan
$row = (docker exec baove-db psql -U baove -d baove -t -A -F '|' -c "SELECT machine_code, qr_signature FROM devices WHERE active = true ORDER BY id DESC LIMIT 1;").Trim()
if (-not $row) { throw "Khong co device active trong Docker DB. Chay .\seed-device.ps1 truoc." }

$parts = $row.Split('|')
$machineCode = $parts[0].Trim()
$qrSig = $parts[1].Trim()
Write-Host "   machineCode = $machineCode" -ForegroundColor Gray
Write-Host "   qrSig       = $qrSig" -ForegroundColor Gray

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

try {
    $resp = Invoke-RestMethod "$api/api/public/events" -Method Post -ContentType "application/json" -Body $body
    Write-Host "   => received=$($resp.received) accepted=$($resp.accepted) dup=$($resp.duplicated)" -ForegroundColor Green
} catch {
    $ex = $_.Exception
    Write-Host "   HTTP LOI: $($ex.Response.StatusCode)" -ForegroundColor Red
    try {
        $r = New-Object System.IO.StreamReader($ex.Response.GetResponseStream())
        Write-Host "   Body: $($r.ReadToEnd())" -ForegroundColor Red
    } catch {}
    throw
}

Write-Host "`n3) Xem log backend..." -ForegroundColor Cyan
docker logs baove-backend --tail 10 | Select-String "EVENT INGEST|WS PUSH"