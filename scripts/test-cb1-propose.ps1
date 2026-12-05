# Login cb1_demo
$l = Invoke-RestMethod "http://localhost:8080/api/auth/login" -Method Post -ContentType "application/json" `
    -Body (@{ username="cb1_demo"; password="Admin@12345" } | ConvertTo-Json)
$v = Invoke-RestMethod "http://localhost:8080/api/auth/otp" -Method Post -ContentType "application/json" `
    -Body (@{ sessionToken=$l.sessionToken; otp=$l.devOtpCode } | ConvertTo-Json)
$jwt = $v.accessToken
$h = @{ Authorization = "Bearer $jwt" }

# Propose domain mới
$propose = Invoke-RestMethod "http://localhost:8080/api/cb1/blocklist/propose" -Method Post `
    -Headers $h -ContentType "application/json" `
    -Body (@{ domain="new-casino.vn"; category="GAMBLING"; note="Trang cờ bạc mới" } | ConvertTo-Json)
$propose | ConvertTo-Json