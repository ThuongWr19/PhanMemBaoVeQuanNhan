# scripts/test_event.ps1
# Mục đích: Giả lập app gửi Event vi phạm lên Backend để test luồng tạo Alert & WebSocket

$BaseUrl = "http://localhost:8080"

# LƯU Ý QUAN TRỌNG: 
# 1. Lấy 1 machine_code bất kỳ đang có trong bảng devices của Docker
# 2. Lấy qr_signature tương ứng của máy đó (chạy lệnh SQL trong Docker: SELECT machine_code, qr_signature FROM devices;)
$MachineCode = "beeb7cbd-b7c1-4233-9f40-e79613c842cf" 
$QrSignature = "RCez4lTWoC-ofuBkRJeeJ0y_5r7SQ3iVEhYKRRiYoFE" # <-- BẠN CẦN THAY BẰNG QR_SIGNATURE THẬT

# Sinh mã event ngẫu nhiên để không bị lỗi duplicated
$RandomEventCode = [guid]::NewGuid().ToString()

# Tạo dữ liệu Event vi phạm (Cố tình truy cập - Cảnh báo đỏ)
$EventItem = @{
    eventCode  = $RandomEventCode
    eventType  = "DELIBERATE_ACCESS"
    severity   = "RED"
    domain     = "facebook.com"
    category   = "SCAM"
    occurredAt = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    detail     = '{"via":"test_script", "note":"Co tinh vao lai trong 2 phut"}'
}

$Body = @{
    machineCode = $MachineCode
    qrSignature = $QrSignature
    events      = @($EventItem)
} | ConvertTo-Json -Depth 5

Write-Host "Dang gui Event vi phạm (DELIBERATE_ACCESS) cho thiet bi: $MachineCode ..." -ForegroundColor Cyan

try {
    # Gọi API /events
    $Response = Invoke-RestMethod -Uri "$BaseUrl/api/public/events" `
                                  -Method Post `
                                  -Body $Body `
                                  -ContentType "application/json"
    
    Write-Host "=> Thanh cong! Phan hoi tu Server:" -ForegroundColor Green
    $Response | Format-List
    
    Write-Host "Hay nhin sang tab Web Admin xem co nghe thay tieng Bip va hien Alert khong!" -ForegroundColor Yellow
} catch {
    Write-Host "=> Loi goi API: $_" -ForegroundColor Red
    Write-Host "Kiem tra lai: qrSignature co dung voi DB Docker khong?" -ForegroundColor Yellow
}