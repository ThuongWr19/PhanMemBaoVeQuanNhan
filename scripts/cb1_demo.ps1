$l = Invoke-RestMethod "http://localhost:8080/api/auth/login" -Method Post -ContentType "application/json" -Body (@{username="cb1_demo";password="Admin@12345"} | ConvertTo-Json)
$v = Invoke-RestMethod "http://localhost:8080/api/auth/otp" -Method Post -ContentType "application/json" -Body (@{sessionToken=$l.sessionToken;otp=$l.devOtpCode} | ConvertTo-Json)
$jwt = $v.accessToken
Write-Host $jwt