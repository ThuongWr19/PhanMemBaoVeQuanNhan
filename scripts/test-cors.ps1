$headers = @{
    "Origin" = "http://localhost"
    "Access-Control-Request-Method" = "POST"
    "Access-Control-Request-Headers" = "content-type"
}
$r = Invoke-WebRequest -Uri "http://localhost:8080/api/auth/login" -Method Options -Headers $headers -UseBasicParsing
$r.StatusCode
$r.Headers["Access-Control-Allow-Origin"]
$r.Headers["Access-Control-Allow-Methods"]