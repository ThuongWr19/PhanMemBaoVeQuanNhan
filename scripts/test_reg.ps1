# Tạo file test-roster-match.ps1 với nội dung:
$body = @{
    fullName = "Nguyễn Văn An"          # ← CÓ DẤU
    serviceNumber = "QN001"
    birthDate = "2000-01-15"
    rank = "Binh nhất"
    position = "Chiến sĩ"
    unitId = 4
    phone = "0901111111"
    deviceBrand = "Samsung"
    deviceModel = "Galaxy A54"
    androidVersion = "14"
    androidId = "test-$(Get-Random)"
    imei = "123456789012345"
    appVersion = "1.0.0"
    rulesVersion = "v1.0"
} | ConvertTo-Json

$r = Invoke-RestMethod "http://localhost:8080/api/public/registrations" `
    -Method Post -ContentType "application/json" -Body $body

Write-Host "Status: $($r.status)"
Write-Host "RosterMatch: $($r.rosterMatch)"  # ← Phải là TRUE
Write-Host "Message: $($r.message)"