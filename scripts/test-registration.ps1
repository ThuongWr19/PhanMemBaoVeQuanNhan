$ErrorActionPreference = "Stop"
$api = "http://localhost:8080"

Write-Host "1) Lay danh sach don vi..." -ForegroundColor Cyan
$units = Invoke-RestMethod "$api/api/public/units"
$units | Format-Table -AutoSize

Write-Host "`n2) QN dang ky (QN001 - dung trong quan so)..." -ForegroundColor Cyan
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
$reg1 = Invoke-RestMethod "$api/api/public/registrations" -Method Post `
    -ContentType "application/json" -Body $regBody
$reg1 | ConvertTo-Json

$machineCode1 = $reg1.machineCode
Write-Host "`n   => registrationId=$($reg1.registrationId), status=$($reg1.status), rosterMatch=$($reg1.rosterMatch)"

Write-Host "`n3) QN dang ky (QN999 - KHONG co trong quan so)..." -ForegroundColor Cyan
$badBody = @{
    fullName = "Nguoi La"
    serviceNumber = "QN999"
    unitId = 4
    deviceBrand = "Xiaomi"
    deviceModel = "Redmi Note 12"
} | ConvertTo-Json
$reg2 = Invoke-RestMethod "$api/api/public/registrations" -Method Post `
    -ContentType "application/json" -Body $badBody
Write-Host "   => registrationId=$($reg2.registrationId), status=$($reg2.status), rosterMatch=$($reg2.rosterMatch)"

Write-Host "`n4) QN check status..." -ForegroundColor Cyan
$status = Invoke-RestMethod "$api/api/public/registrations/status/$machineCode1"
Write-Host "   => $($status.status) : $($status.message)"

Write-Host "`n5) Login cb1_demo..." -ForegroundColor Cyan
$login = Invoke-RestMethod "$api/api/auth/login" -Method Post `
    -ContentType "application/json" `
    -Body (@{ username="cb1_demo"; password="Admin@12345" } | ConvertTo-Json)
$v = Invoke-RestMethod "$api/api/auth/otp" -Method Post `
    -ContentType "application/json" `
    -Body (@{ sessionToken=$login.sessionToken; otp=$login.devOtpCode } | ConvertTo-Json)
$jwt = $v.accessToken
Write-Host "   => role=$($v.role)"

Write-Host "`n6) CB1 xem danh sach pending..." -ForegroundColor Cyan
$headers = @{ Authorization = "Bearer $jwt" }
$list = Invoke-RestMethod "$api/api/cb1/registrations?status=PENDING" -Headers $headers
$list | Format-Table -AutoSize

Write-Host "`n7) CB1 duyet reg1..." -ForegroundColor Cyan
$approved = Invoke-RestMethod "$api/api/cb1/registrations/$($reg1.registrationId)/approve" `
    -Method Post -Headers $headers
Write-Host "   => $($approved.status)"

Write-Host "`n8) QN check status lai..." -ForegroundColor Cyan
$status2 = Invoke-RestMethod "$api/api/public/registrations/status/$machineCode1"
Write-Host "   => $($status2.status) : $($status2.message)"

Write-Host "`n9) CB1 reject reg2..." -ForegroundColor Cyan
$rejected = Invoke-RestMethod "$api/api/cb1/registrations/$($reg2.registrationId)/reject" `
    -Method Post -Headers $headers `
    -ContentType "application/json" `
    -Body (@{ reason="Khong co trong quan so" } | ConvertTo-Json)
Write-Host "   => $($rejected.status)"

Write-Host "`n==> TAT CA OK" -ForegroundColor Green