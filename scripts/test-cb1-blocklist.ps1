$ErrorActionPreference = "Stop"
$api = "http://localhost:8080"

Write-Host "1) Login cb1_demo..." -ForegroundColor Cyan
$login = Invoke-RestMethod "$api/api/auth/login" -Method Post `
    -ContentType "application/json" `
    -Body (@{ username="cb1_demo"; password="Admin@12345" } | ConvertTo-Json)
Write-Host "   sessionToken = $($login.sessionToken)"
Write-Host "   devOtpCode   = $($login.devOtpCode)"

Write-Host "`n2) Verify OTP..." -ForegroundColor Cyan
$v = Invoke-RestMethod "$api/api/auth/otp" -Method Post `
    -ContentType "application/json" `
    -Body (@{ sessionToken=$login.sessionToken; otp=$login.devOtpCode } | ConvertTo-Json)
Write-Host "   role = $($v.role)"
$jwt = $v.accessToken
$h = @{ Authorization = "Bearer $jwt" }

Write-Host "`n3) Xac nhan JWT hoat dong - /api/auth/me..." -ForegroundColor Cyan
$me = Invoke-RestMethod "$api/api/auth/me" -Headers $h
Write-Host "   -> $($me.username) / $($me.role) / unitId=$($me.unitId)"

Write-Host "`n4) CB1 xem proposals..." -ForegroundColor Cyan
$proposals = Invoke-RestMethod "$api/api/cb1/blocklist/proposals" -Headers $h
Write-Host "   So proposals: $($proposals.Count)"
$proposals | Format-Table -AutoSize

Write-Host "`n5) CB1 propose domain moi..." -ForegroundColor Cyan
$uniqueDomain = "test-" + (Get-Date -Format "yyyyMMddHHmmss") + ".vn"
$propose = Invoke-RestMethod "$api/api/cb1/blocklist/propose" -Method Post `
    -Headers $h -ContentType "application/json" `
    -Body (@{ domain=$uniqueDomain; category="GAMBLING"; note="Test tu CB1" } | ConvertTo-Json)
Write-Host "   id=$($propose.id) domain=$($propose.domain) status=$($propose.status)"

Write-Host "`n6) CB1 KHONG duoc goi endpoint admin (mong doi 403)..." -ForegroundColor Cyan
try {
    Invoke-RestMethod "$api/api/admin/blocklist/proposals" -Headers $h
    Write-Host "   LOI: CB1 goi duoc admin endpoint!" -ForegroundColor Red
    exit 1
} catch {
    Write-Host "   OK: bi tu choi ($($_.Exception.Response.StatusCode.value__))" -ForegroundColor Green
}

Write-Host "`n7) Admin duyet proposal..." -ForegroundColor Cyan
$la = Invoke-RestMethod "$api/api/auth/login" -Method Post `
    -ContentType "application/json" `
    -Body (@{ username="admin"; password="Admin@12345" } | ConvertTo-Json)
$va = Invoke-RestMethod "$api/api/auth/otp" -Method Post `
    -ContentType "application/json" `
    -Body (@{ sessionToken=$la.sessionToken; otp=$la.devOtpCode } | ConvertTo-Json)
$hAdmin = @{ Authorization = "Bearer $($va.accessToken)" }

$approved = Invoke-RestMethod "$api/api/admin/blocklist/$($propose.id)/approve" -Method Post -Headers $hAdmin
Write-Host "   status=$($approved.status), versionAdded=$($approved.versionAdded)"

Write-Host "`n8) Kiem tra blocklist public version moi..." -ForegroundColor Cyan
$bl = Invoke-RestMethod "$api/api/public/blocklist"
Write-Host "   version=$($bl.version), totalDomains=$($bl.domains.Count)"

Write-Host "`n==> TAT CA OK" -ForegroundColor Green