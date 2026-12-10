# Lấy JWT CB2
$cb2Jwt = (Invoke-RestMethod "http://localhost:8080/api/auth/login" -Method Post -ContentType "application/json" -Body (@{username="cb2_demo"; password="Admin@12345"} | ConvertTo-Json)).sessionToken
$cb2Jwt = (Invoke-RestMethod "http://localhost:8080/api/auth/otp" -Method Post -ContentType "application/json" -Body (@{sessionToken=$cb2Jwt; otp="123456"} | ConvertTo-Json)).accessToken

# CB2 tạo khung EXTRA cho đơn vị 4
$body = @{
    unitId = 4
    kind = "EXTRA"
    startAt = (Get-Date).AddHours(-1).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    endAt = (Get-Date).AddHours(2).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    reason = "Test khung"
} | ConvertTo-Json

Invoke-RestMethod "http://localhost:8080/api/cb2/schedules/exceptions" `
    -Method Post -ContentType "application/json" `
    -Headers @{Authorization="Bearer $cb2Jwt"} -Body $body

# Kiểm tra log SYNC_SCHEDULE
docker logs baove-backend --tail 50 | Select-String "SYNC_SCHEDULE"