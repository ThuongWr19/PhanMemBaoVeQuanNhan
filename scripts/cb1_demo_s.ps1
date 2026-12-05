# scripts\test-event.ps1

# 1. Lấy machineCode + qrSignature từ DB
$row = docker exec -it baove-db psql -U baove -d baove -t -A -F ',' -c "SELECT machine_code, qr_signature FROM devices WHERE active = true ORDER BY id DESC LIMIT 1;"
$parts = $row.Trim().Split(',')
$machineCode = $parts[0]
$qrSig = $parts[1]

Write-Host "machineCode = $machineCode"
Write-Host "qrSig       = $qrSig"

# 2. Gửi event RED
$body = @{
    machineCode = $machineCode
    qrSignature = $qrSig
    events = @(
        @{
            eventCode = "evt-" + (Get-Random)
            eventType = "DELIBERATE_ACCESS"
            severity = "RED"
            domain = "vn88.com"
            category = "GAMBLING"
            occurredAt = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
            detail = '{"test":true,"source":"powershell"}'
        }
    )
} | ConvertTo-Json -Depth 5

Invoke-RestMethod "http://localhost:8080/api/public/events" -Method Post -ContentType "application/json" -Body $body