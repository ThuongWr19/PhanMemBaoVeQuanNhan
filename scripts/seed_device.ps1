# scripts/seed_device.ps1
# Mục đích: Gửi API Heartbeat để đánh dấu thiết bị đang hoạt động (cập nhật last_seen_at)

$BaseUrl = "http://localhost:8080"

# Thay đổi thông tin này khớp với thiết bị bạn đã đăng ký trong DB
$MachineCode = "beeb7cbd-b7c1-4233-9f40-e79613c842cf"
$QrSignature = "RCez4lTWoC-ofuBkRJeeJ0y_5r7SQ3iVEhYKRRiYoFE" 

$Body = @{
    machineCode      = $MachineCode
    qrSignature      = $QrSignature
    battery          = 85
    networkType      = "WIFI"
    appVersion       = "1.0.0"
    blocklistVersion = 1
    vpnStatus        = "ON"
    adminStatus      = "ON"
} | ConvertTo-Json

Write-Host "Dang gui Heartbeat cho thiet bi: $MachineCode ..." -ForegroundColor Cyan

try {
    # Gọi API Heartbeat (Lưu ý: kiểm tra lại đường dẫn API trong PublicEventController, thường là /api/public/events/heartbeat)
    $Response = Invoke-RestMethod -Uri "$BaseUrl/api/public/heartbeat" `
                                  -Method Post `
                                  -Body $Body `
                                  -ContentType "application/json"
    
    Write-Host "=> Thanh cong! Phan hoi tu Server:" -ForegroundColor Green
    $Response | Format-List
} catch {
    Write-Host "=> Loi goi API: $_" -ForegroundColor Red
    Write-Host "Vui long kiem tra lai Backend da chay chua, hoac duong dan API co dung khong." -ForegroundColor Yellow
}