# ============================================================================
# Cấu hình + helper cho bộ test Phase 2 (bản sửa lỗi)
# ============================================================================
$script:BASE_URL          = "http://localhost:8080"
$script:DB_CONTAINER      = "baove-db"
$script:BACKEND_CONTAINER = "baove-backend"
$script:DB_USER  = "baove"
$script:DB_NAME  = "baove"

$script:USERS = @{
    QT  = @{ username = "admin";    password = "Admin@12345" }
    CB2 = @{ username = "cb2_demo"; password = "Admin@12345" }
    CB1 = @{ username = "cb1_demo"; password = "Admin@12345" }
}

$script:C_OK     = "Green"
$script:C_FAIL   = "Red"
$script:C_WARN   = "Yellow"
$script:C_INFO   = "Cyan"
$script:C_HEADER = "Magenta"

$script:STAT = @{ pass = 0; fail = 0; skip = 0 }

# ============================================================================
# Helper
# ============================================================================
function Write-TestHeader($text) {
    $line = "═══════════════════════════════════════════════════════"
    Write-Host ""
    Write-Host $line -ForegroundColor $script:C_HEADER
    Write-Host "  $text" -ForegroundColor $script:C_HEADER
    Write-Host $line -ForegroundColor $script:C_HEADER
    Write-Host ""
}

function Write-TestStep($num, $text) {
    Write-Host "[$num] $text" -ForegroundColor $script:C_INFO
}

function Write-Pass($text) {
    $script:STAT.pass++
    Write-Host "    OK  $text" -ForegroundColor $script:C_OK
}

function Write-Fail($text) {
    $script:STAT.fail++
    Write-Host "    FAIL $text" -ForegroundColor $script:C_FAIL
}

function Write-Skip($text) {
    $script:STAT.skip++
    Write-Host "    SKIP $text" -ForegroundColor $script:C_WARN
}

function Write-Summary {
    Write-TestHeader "KET QUA"
    Write-Host "  PASS : $($script:STAT.pass)" -ForegroundColor $script:C_OK
    Write-Host "  FAIL : $($script:STAT.fail)" -ForegroundColor $script:C_FAIL
    Write-Host "  SKIP : $($script:STAT.skip)" -ForegroundColor $script:C_WARN
}

# ============================================================================
# Docker helpers — SỬA LỖI: dùng $LASTEXITCODE, không redirect toàn bộ output
# ============================================================================
function Test-DockerRunning {
    # docker info trả exit code 0 khi daemon OK
    $null = docker info 2>$null
    return ($LASTEXITCODE -eq 0)
}

function Test-ContainerRunning($name) {
    # docker inspect trả exit code 0 khi container tồn tại
    $state = docker inspect -f "{{.State.Running}}" $name 2>$null
    if ($LASTEXITCODE -ne 0) { return $false }
    return ($state -eq "true")
}

function Invoke-Sql($query) {
    $out = docker exec -i $script:DB_CONTAINER `
        psql -U $script:DB_USER -d $script:DB_NAME -t -A -c $query 2>$null
    if ($LASTEXITCODE -ne 0) { return $null }
    return $out
}

function Invoke-SqlRaw($query) {
    # Cho UPDATE/INSERT — chỉ cần exit code
    docker exec -i $script:DB_CONTAINER `
        psql -U $script:DB_USER -d $script:DB_NAME -t -A -c $query 2>$null | Out-Null
    return ($LASTEXITCODE -eq 0)
}

# ============================================================================
# Auth helpers
# ============================================================================
function Get-Jwt($role) {
    $u = $script:USERS[$role]
    if (-not $u) { throw "Role khong hop le: $role" }

    $login = Invoke-RestMethod -Uri "$script:BASE_URL/api/auth/login" `
        -Method Post -ContentType "application/json" `
        -Body (@{ username = $u.username; password = $u.password } | ConvertTo-Json)

    if (-not $login.sessionToken) { throw "Login that bai (khong co sessionToken)" }

    if (-not $login.devOtpCode) {
        throw "devOtpCode = null. Backend phai chay voi APP_AUTH_EXPOSE_OTP=true (profile dev)."
    }

    $verify = Invoke-RestMethod -Uri "$script:BASE_URL/api/auth/otp" `
        -Method Post -ContentType "application/json" `
        -Body (@{ sessionToken = $login.sessionToken; otp = $login.devOtpCode } | ConvertTo-Json)

    if (-not $verify.accessToken) { throw "OTP verify that bai" }
    return $verify.accessToken
}

function Invoke-AuthGet($role, $path) {
    $jwt = Get-Jwt $role
    return Invoke-RestMethod -Uri "$script:BASE_URL$path" `
        -Headers @{ Authorization = "Bearer $jwt" } -Method Get
}

function Invoke-AuthPost($role, $path, $body = $null) {
    $jwt = Get-Jwt $role
    $params = @{
        Uri         = "$script:BASE_URL$path"
        Headers     = @{ Authorization = "Bearer $jwt" }
        Method      = "Post"
        ContentType = "application/json"
    }
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 5) }
    return Invoke-RestMethod @params
}

function Test-Http($desc, $scriptBlock, $expectStatus = 200) {
    try {
        $r = & $scriptBlock
        if ($null -eq $r -and $expectStatus -ne 204) {
            Write-Fail "$desc (response null)"
            return $null
        }
        Write-Pass $desc
        return $r
    } catch {
        $status = $null
        try { $status = $_.Exception.Response.StatusCode.value__ } catch {}
        if ($status -eq $expectStatus) {
            Write-Pass "$desc (HTTP $status dung nhu ky vong)"
            return $null
        }
        Write-Fail "$desc — HTTP $status : $($_.Exception.Message)"
        return $null
    }
}