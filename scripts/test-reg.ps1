# Tạo đơn đăng ký mới từ API (giả lập Android)
$body = @{
    fullName="Le Test"
    serviceNumber="QN002"
    birthDate="2001-03-20"
    unitId=4
    deviceBrand="Xiaomi"
    deviceModel="Redmi Note 12"
} | ConvertTo-Json
$r = Invoke-RestMethod "http://localhost:8080/api/public/registrations" -Method Post `
    -ContentType "application/json" -Body $body
Write-Host "Tạo đơn id=$($r.registrationId), status=$($r.status)"