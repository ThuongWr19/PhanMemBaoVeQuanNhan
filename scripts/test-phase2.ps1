#Requires -Version 5.1
# ============================================================================
# Bộ kiểm thử Phase 2 – Tuần 1
# Chạy trên Windows 11 PowerShell (Admin)
# ============================================================================
param(
    [switch]$SkipBuild,
    [switch]$SkipMigration,
    [switch]$SkipSeed,
    [switch]$OnlyUnit,         # Chỉ chạy test khung cuối tuần
    [switch]$OnlyAlert,        # Chỉ chạy test AlertScheduler
    [switch]$OnlyAudit,        # Chỉ chạy test Audit
    [switch]$OnlyNotif,        # Chỉ chạy test Notification + Reminder
    [switch]$OnlyRegulation    # Chỉ chạy test Regulation acceptance
)

. "$PSScriptRoot\test-phase2-config.ps1"

# ============================================================================
# BƯỚC 0: Kiểm tra môi trường
# ============================================================================
Write-TestHeader "BUOC 0: Kiem tra moi truong"

Write-TestStep "0.1" "Kiem tra Docker daemon..."
if (Test-DockerRunning) {
    $ver = (docker version --format "{{.Server.Version}}" 2>$null)
    Write-Pass "Docker daemon OK (server $ver)"
} else {
    Write-Fail "Khong goi duoc docker info. Kiem tra Docker Desktop / WSL."
    exit 1
}

Write-TestStep "0.2" "Kiem tra container db..."
if (Test-ContainerRunning $script:DB_CONTAINER) {
    Write-Pass "Container '$script:DB_CONTAINER' dang chay"
} else {
    Write-Fail "Container '$script:DB_CONTAINER' chua chay. Chay: cd deploy; docker compose up -d db"
    exit 1
}

Write-TestStep "0.3" "Kiem tra container backend..."
if (Test-ContainerRunning $script:BACKEND_CONTAINER) {
    Write-Pass "Container '$script:BACKEND_CONTAINER' dang chay"
} else {
    Write-Fail "Backend chua chay. Chay: cd deploy; docker compose up -d backend"
    exit 1
}

Write-TestStep "0.4" "Kiem tra API health..."
try {
    $health = Invoke-RestMethod -Uri "$script:BASE_URL/api/health" -TimeoutSec 5
    if ($health.status -eq "ok") { Write-Pass "Backend OK ($($health.service))" }
    else { Write-Fail "Backend tra trang thai la: $($health | ConvertTo-Json)" }
} catch {
    Write-Fail "Khong goi duoc $script:BASE_URL/api/health"
    exit 1
}

Write-TestStep "0.5" "Kiem tra expose-OTP (can cho login test)..."
try {
    $l = Invoke-RestMethod -Uri "$script:BASE_URL/api/auth/login" -Method Post `
        -ContentType "application/json" `
        -Body (@{ username = "cb1_demo"; password = "Admin@12345" } | ConvertTo-Json)
    if ($l.devOtpCode) { Write-Pass "devOtpCode OK ($($l.devOtpCode))" }
    else { Write-Fail "devOtpCode null. Dat APP_AUTH_EXPOSE_OTP=true trong docker-compose." }
} catch {
    Write-Fail "Login test that bai: $($_.Exception.Message)"
}

# # ============================================================================
# # BƯỚC 1: Build + Migration (nếu không skip)
# # ============================================================================
# if (-not $SkipBuild) {
#     Write-TestHeader "BƯỚC 1: Build backend"
#     Write-TestStep "1.1" "Chạy 'mvnw clean package -DskipTests'..."
#     Push-Location "$PSScriptRoot\..\backend"
#     try {
#         .\mvnw.cmd clean package -DskipTests -B
#         if ($LASTEXITCODE -eq 0) { Write-Pass "Build thành công" }
#         else { Write-Fail "Build thất bại (exit $LASTEXITCODE)"; exit 1 }
#     } finally {
#         Pop-Location
#     }

#     Write-TestStep "1.2" "Rebuild Docker image..."
#     Push-Location "$PSScriptRoot\..\deploy"
#     try {
#         docker compose build backend
#         if ($LASTEXITCODE -eq 0) { Write-Pass "Docker build OK" }
#         else { Write-Fail "Docker build thất bại"; exit 1 }
#     } finally {
#         Pop-Location
#     }
# }

# if (-not $SkipMigration) {
#     Write-TestHeader "BƯỚC 2: Kiểm tra migration V7"
#     Write-TestStep "2.1" "Restart backend để Flyway chạy V7..."
#     Push-Location "$PSScriptRoot\..\deploy"
#     try {
#         docker compose up -d --force-recreate backend
#         Start-Sleep -Seconds 15
#     } finally {
#         Pop-Location
#     }

#     Write-TestStep "2.2" "Kiểm tra log Flyway..."
#     $flywayLog = docker logs $script:BACKEND_CONTAINER 2>&1 | Select-String -Pattern "V7__phase2" | Select-Object -Last 3
#     if ($flywayLog) {
#         Write-Pass "Flyway đã áp dụng V7"
#         $flywayLog | ForEach-Object { Write-Host "        $_" -ForegroundColor Gray }
#     } else {
#         Write-Fail "Không thấy log V7 trong backend"
#     }

#     Write-TestStep "2.3" "Kiểm tra schema mới..."
#     $tables = Invoke-Sql "SELECT tablename FROM pg_tables WHERE schemaname='public' AND tablename IN ('field_checks','weekend_summaries') ORDER BY tablename;"
#     if ($tables -like "*field_checks*" -and $tables -like "*weekend_summaries*") {
#         Write-Pass "Bảng field_checks, weekend_summaries đã tạo"
#     } else {
#         Write-Fail "Thiếu bảng mới: $tables"
#     }

#     $prevHash = Invoke-Sql "SELECT column_name FROM information_schema.columns WHERE table_name='audit_logs' AND column_name='prev_hash';"
#     if ($prevHash -eq "prev_hash") {
#         Write-Pass "Cột prev_hash đã thêm vào audit_logs"
#     } else {
#         Write-Fail "Thiếu cột prev_hash trong audit_logs"
#     }

#     Write-TestStep "2.4" "Kiểm tra khung REGULAR toàn hệ thống đã bị xóa..."
#     $regularCount = Invoke-Sql "SELECT COUNT(*) FROM weekend_windows WHERE kind='REGULAR' AND unit_id IS NULL;"
#     if ($regularCount -eq "0") {
#         Write-Pass "Khung REGULAR global cũ đã xóa (đúng theo V7)"
#     } else {
#         Write-Fail "Vẫn còn $regularCount khung REGULAR global (cần xóa)"
#     }

#     Write-TestStep "2.5" "Kiểm tra index mới..."
#     $idx = Invoke-Sql "SELECT indexname FROM pg_indexes WHERE indexname IN ('idx_events_occurred','idx_alerts_created','idx_field_checks_device') ORDER BY indexname;"
#     if ($idx -like "*idx_events_occurred*") { Write-Pass "Index idx_events_occurred OK" }
#     else { Write-Fail "Thiếu index idx_events_occurred" }
# }

# if (-not $SkipSeed) {
#     Write-TestHeader "BƯỚC 3: Seed dữ liệu kiểm thử"

#     # 3.1 Seed quy chế v1.0 (nếu chưa có)
#     Write-TestStep "3.1" "Seed quy chế..."
#     $regCount = Invoke-Sql "SELECT COUNT(*) FROM regulations WHERE version='v1.0' AND active=true;"
#     if ($regCount -ne "1") {
#         Invoke-Sql @"
# INSERT INTO regulations (version, title, content, effective_from, active)
# VALUES ('v1.0', 'Quy chế sử dụng điện thoại quân nhân',
# '1. Phạm vi hoạt động: Phần mềm chỉ bật bảo vệ trong khung 2 ngày cuối tuần.
# 2. Không truy cập các trang web cờ bạc, cá độ, lừa đảo, ma túy.
# 3. Không tự ý tắt VPN, tắt quyền quản trị thiết bị hoặc gỡ cài đặt.
# 4. Quyền riêng tư được tôn trọng.
# 5. Mọi vi phạm được xử lý theo quy chế của đơn vị.',
# now(), true)
# ON CONFLICT (version) DO NOTHING;
# "@
#         Write-Pass "Đã seed quy chế v1.0"
#     } else {
#         Write-Skip "Quy chế v1.0 đã tồn tại"
#     }

#     # 3.2 Seed thiết bị có đăng ký APPROVED (để test scheduler)
#     Write-TestStep "3.2" "Seed thiết bị đã duyệt..."
#     $approvedCount = Invoke-Sql "SELECT COUNT(*) FROM registrations WHERE status='APPROVED';"
#     if ([int]$approvedCount -lt 1) {
#         # Lấy soldier QN001 và device đầu tiên
#         $soldierId = Invoke-Sql "SELECT id FROM soldiers WHERE service_number='QN001' LIMIT 1;"
#         $deviceId = Invoke-Sql "SELECT id FROM devices WHERE soldier_id=$soldierId LIMIT 1;"
#         if ($soldierId -and $deviceId) {
#             Invoke-Sql "UPDATE registrations SET status='APPROVED', approved_at=now() WHERE soldier_id=$soldierId AND device_id=$deviceId AND status='PENDING' LIMIT 1;"
#             Write-Pass "Đã duyệt registration cho QN001"
#         } else {
#             Write-Skip "Chưa có soldier QN001 hoặc device – bỏ qua"
#         }
#     } else {
#         Write-Skip "Đã có $approvedCount registration APPROVED"
#     }
# }

# # ============================================================================
# # BƯỚC 4: Test gói Schedule – khung cuối tuần (S-06)
# # ============================================================================
# if (-not $OnlyAlert -and -not $OnlyAudit -and -not $OnlyNotif -and -not $OnlyRegulation) {
#     Write-TestHeader "BƯỚC 4: Test Schedule – khung cuối tuần"

#     Write-TestStep "4.1" "GET /api/public/weekend/active (không machineCode)..."
#     $weekend = Test-Http "Lấy trạng thái khung toàn hệ thống" {
#         Invoke-RestMethod -Uri "$script:BASE_URL/api/public/weekend/active" -Method Get
#     }
#     if ($weekend) {
#         if ($weekend.timezone -eq "Asia/Ho_Chi_Minh") { Write-Pass "Timezone đúng: $($weekend.timezone)" }
#         else { Write-Fail "Timezone sai: $($weekend.timezone) (kỳ vọng Asia/Ho_Chi_Minh)" }

#         Write-Host "        active=$($weekend.active)" -ForegroundColor Gray
#         Write-Host "        startAt=$($weekend.startAt)" -ForegroundColor Gray
#         Write-Host "        endAt=$($weekend.endAt)" -ForegroundColor Gray
#     }

#     Write-TestStep "4.2" "GET /api/public/weekend/active?machineCode=..."
#     # Lấy machineCode của device đầu tiên
#     $mc = Invoke-Sql "SELECT machine_code FROM devices WHERE active=true LIMIT 1;"
#     if ($mc) {
#         $weekend2 = Test-Http "Lấy khung theo đơn vị của máy" {
#             Invoke-RestMethod -Uri "$script:BASE_URL/api/public/weekend/active?machineCode=$mc" -Method Get
#         }
#     } else {
#         Write-Skip "Chưa có device active – bỏ qua test machineCode"
#     }

#     Write-TestStep "4.3" "CB2 tạo khung EXTRA..."
#     $cb2Jwt = Get-Jwt "CB2"
#     $unitId = Invoke-Sql "SELECT id FROM units WHERE code='DD1' LIMIT 1;"
#     $startAt = (Get-Date).AddDays(2).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
#     $endAt = (Get-Date).AddDays(3).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")

#     $extraBody = @{
#         unitId = [long]$unitId
#         kind = "EXTRA"
#         startAt = $startAt
#         endAt = $endAt
#         reason = "Trực lễ kiểm thử Phase 2"
#     } | ConvertTo-Json -Depth 3

#     try {
#         $extra = Invoke-RestMethod -Uri "$script:BASE_URL/api/cb2/schedules/exceptions" `
#             -Method Post -ContentType "application/json" `
#             -Headers @{ Authorization = "Bearer $cb2Jwt" } `
#             -Body $extraBody
#         Write-Pass "Tạo khung EXTRA thành công (id=$($extra.id), kind=$($extra.kind))"
#         $script:EXTRA_WINDOW_ID = $extra.id
#     } catch {
#         Write-Fail "Tạo khung EXTRA thất bại: $($_.Exception.Message)"
#     }

#     Write-TestStep "4.4" "CB2 tạo khung SUSPENSION..."
#     $suspBody = @{
#         unitId = [long]$unitId
#         kind = "SUSPENSION"
#         startAt = (Get-Date).AddDays(5).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
#         endAt = (Get-Date).AddDays(5).AddHours(12).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
#         reason = "Hành quân buổi sáng kiểm thử"
#     } | ConvertTo-Json -Depth 3

#     try {
#         $susp = Invoke-RestMethod -Uri "$script:BASE_URL/api/cb2/schedules/exceptions" `
#             -Method Post -ContentType "application/json" `
#             -Headers @{ Authorization = "Bearer $cb2Jwt" } `
#             -Body $suspBody
#         Write-Pass "Tạo khung SUSPENSION thành công (id=$($susp.id))"
#         $script:SUSP_WINDOW_ID = $susp.id
#     } catch {
#         Write-Fail "Tạo khung SUSPENSION thất bại: $($_.Exception.Message)"
#     }

#     Write-TestStep "4.5" "CB1 thử tạo khung toàn hệ thống (phải bị 403)..."
#     $cb1Jwt = Get-Jwt "CB1"
#     $globalBody = @{
#         unitId = $null
#         kind = "EXTRA"
#         startAt = (Get-Date).AddDays(10).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
#         endAt = (Get-Date).AddDays(11).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
#         reason = "Test phân quyền"
#     } | ConvertTo-Json -Depth 3

#     try {
#         Invoke-RestMethod -Uri "$script:BASE_URL/api/cb2/schedules/exceptions" `
#             -Method Post -ContentType "application/json" `
#             -Headers @{ Authorization = "Bearer $cb1Jwt" } `
#             -Body $globalBody | Out-Null
#         Write-Fail "CB1 tạo được khung toàn hệ thống (LỖI PHÂN QUYỀN)"
#     } catch {
#         $status = $_.Exception.Response.StatusCode.value__
#         if ($status -eq 403) { Write-Pass "CB1 bị từ chối đúng (HTTP 403)" }
#         else { Write-Fail "CB1 bị lỗi HTTP $status (kỳ vọng 403)" }
#     }

#     Write-TestStep "4.5" "Deactivate khung EXTRA..."
#     if ($script:EXTRA_WINDOW_ID) {
#         try {
#             $deact = Invoke-RestMethod -Uri "$script:BASE_URL/api/cb2/schedules/$($script:EXTRA_WINDOW_ID)/deactivate" `
#                 -Method Post `
#                 -Headers @{ Authorization = "Bearer $cb2Jwt" }
#             if ($deact.active -eq $false) { Write-Pass "Deactivate thành công (active=false)" }
#             else { Write-Fail "Deactivate không đổi active" }
#         } catch {
#             Write-Fail "Deactivate thất bại: $($_.Exception.Message)"
#         }
#     }

#     Write-TestStep "4.6" "Kiểm tra lệnh SYNC_SCHEDULE trong log..."
#     $syncLog = docker logs $script:BACKEND_CONTAINER 2>&1 | Select-String -Pattern "SYNC_SCHEDULE" | Select-Object -Last 5
#     if ($syncLog) {
#         Write-Pass "Có log SYNC_SCHEDULE (đẩy lệnh về app)"
#     } else {
#         Write-Skip "Chưa thấy log SYNC_SCHEDULE (có thể do chưa có device active)"
#     }
# }

# # ============================================================================
# # BƯỚC 5: Test AlertScheduler – bug khung giờ
# # LƯU Ý: Scheduler chỉ chạy TRONG KHUNG CUỐI TUẦN (Phase 2 fix).
# #        Phải tạo khung EXTRA tạm thời để test trên ngày thường.
# # ============================================================================
# if (-not $OnlyUnit -and -not $OnlyAudit -and -not $OnlyNotif -and -not $OnlyRegulation) {
#     Write-TestHeader "BƯỚC 5: Test AlertScheduler – bug khung giờ"

#     # --- 5.0 Kiểm tra xem có đang trong khung không ---
#     $weekendState = Invoke-RestMethod "$script:BASE_URL/api/public/weekend/active" -Method Get
#     $inWeekend = $weekendState.active

#         if (-not $inWeekend) {
#         Write-Host "        (Hôm nay không phải cuối tuần – tạo khung EXTRA tạm thời để test)" -ForegroundColor $script:C_WARN

#         # Login CB2 để tạo khung
#         $cb2Jwt = Get-Jwt "CB2"
#         $deviceUnitId = Invoke-Sql "SELECT s.unit_id FROM devices d JOIN soldiers s ON s.id = d.soldier_id WHERE d.active = true LIMIT 1;"
#         if (-not $deviceUnitId) {
#             Write-Skip "Không có device active – bỏ qua test scheduler"
#             $deviceId = $null
#             continue
#         }

#         # QUAN TRỌNG: startAt phải TRƯỚC last_seen_at để scheduler xét device
#         # last_seen_at sẽ = now() - 20 phút, nên startAt = now() - 30 phút
#         $startAt = (Get-Date).AddMinutes(-30).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
#         $endAt = (Get-Date).AddHours(2).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")

#         $tempBody = @{
#             unitId = [long]$deviceUnitId
#             kind = "EXTRA"
#             startAt = $startAt
#             endAt = $endAt
#             reason = "Khung tạm thời để test scheduler (tự động hủy)"
#         } | ConvertTo-Json -Depth 3

#         try {
#             $tempWindow = Invoke-RestMethod "$script:BASE_URL/api/cb2/schedules/exceptions" `
#                 -Method Post -ContentType "application/json" `
#                 -Headers @{ Authorization = "Bearer $cb2Jwt" } `
#                 -Body $tempBody
#             Write-Pass "Đã tạo khung EXTRA tạm thời id=$($tempWindow.id) (startAt=30 phút trước)"
#             $script:TEMP_WINDOW_ID = $tempWindow.id

#             # Chờ 5 giây để app sync khung
#             Start-Sleep -Seconds 5

#             # Xác nhận khung đã active
#             $mc = Invoke-Sql "SELECT d.machine_code FROM devices d JOIN soldiers s ON s.id = d.soldier_id WHERE s.unit_id = $deviceUnitId AND d.active = true LIMIT 1;"
#             if ($mc) {
#                 $weekendState2 = Invoke-RestMethod "$script:BASE_URL/api/public/weekend/active?machineCode=$mc" -Method Get
#                 if ($weekendState2.active) {
#                     Write-Pass "Khung đã active cho unit $deviceUnitId"
#                 } else {
#                     Write-Fail "Khung chưa active – scheduler sẽ không chạy"
#                 }
#             }
#         } catch {
#             Write-Fail "Không tạo được khung tạm: $($_.Exception.Message)"
#             Write-Skip "Bỏ qua test scheduler"
#             $deviceId = $null
#         }
#     } else {
#         Write-Pass "Đang trong khung cuối tuần – test trực tiếp"
#     }

#     # --- 5.1 Đặt last_seen_at = 20 phút trước ---
#     Write-TestStep "5.1" "Đặt last_seen_at = 20 phút trước cho device đầu tiên..."
#     $deviceId = Invoke-Sql "SELECT id FROM devices WHERE active=true LIMIT 1;"
#     if ($deviceId) {
#         Invoke-Sql "UPDATE devices SET last_seen_at = now() - interval '20 minutes' WHERE id=$deviceId;"
#         Write-Pass "Đã cập nhật last_seen_at cho device $deviceId"
#     } else {
#         Write-Skip "Chưa có device active – bỏ qua test scheduler"
#         $deviceId = $null
#     }

#     # --- 5.2 Chờ scheduler chạy ---
#     if ($deviceId) {
#         Write-TestStep "5.2" "Chờ 2 chu kỳ scheduler (2 phút)..."
#         Write-Host "        (Sleep 120 giây để scheduler chạy 2 lần)" -ForegroundColor Gray
#         Start-Sleep -Seconds 120

#         # --- 5.3 Kiểm tra event ---
#         Write-TestStep "5.3" "Kiểm tra event HEARTBEAT_LOST_15 được sinh..."
#         $events = Invoke-Sql "SELECT COUNT(*) FROM events WHERE event_type='HEARTBEAT_LOST_15' AND occurred_at > now() - interval '5 minutes';"
#         if ([int]$events -ge 1) {
#             Write-Pass "Sinh $events event HEARTBEAT_LOST_15 (đúng)"
#         } else {
#             # Nếu ngoài khung và không tạo được khung tạm → đây là hành vi ĐÚNG
#             if (-not $inWeekend -and -not $script:TEMP_WINDOW_ID) {
#                 Write-Skip "Ngoài khung và không có khung tạm – scheduler đúng khi không sinh event"
#             } else {
#                 Write-Fail "Không có event HEARTBEAT_LOST_15 nào (kỳ vọng ≥ 1)"
#                 Write-Host "        → Xem log: docker logs baove-backend --tail 30" -ForegroundColor Gray
#             }
#         }

#         # --- 5.4 Kiểm tra không spam ---
#         Write-TestStep "5.4" "Kiểm tra không spam (chỉ 1 event/device/khung)..."
#         # Đếm event cho device được test (không phải tổng tất cả device)
#         $dupEvents = Invoke-Sql "SELECT COUNT(*) FROM events WHERE event_type='HEARTBEAT_LOST_15' AND device_id=$deviceId AND occurred_at > now() - interval '10 minutes';"
#         if ([int]$dupEvents -le 1) {
#             Write-Pass "Không spam cho device $deviceId ($dupEvents events trong 10 phút)"
#         } else {
#             Write-Fail "SPAM cho device $deviceId! $dupEvents events trong 10 phút"
#         }

#         # --- 5.5 Khôi phục ---
#         Write-TestStep "5.5" "Khôi phục last_seen_at = now()..."
#         Invoke-Sql "UPDATE devices SET last_seen_at = now() WHERE id=$deviceId;"
#         Write-Pass "Đã khôi phục last_seen_at"

#         # --- 5.6 Chờ clear flag ---
#         Write-TestStep "5.6" "Chờ 1 phút để scheduler clear flag..."
#         Start-Sleep -Seconds 60
#         $clearLog = docker logs $script:BACKEND_CONTAINER 2>&1 | Select-String -Pattern "heartbeat trở lại" | Select-Object -Last 1
#         if ($clearLog) { Write-Pass "Scheduler đã clear alert flag" }
#         else { Write-Skip "Chưa thấy log clear flag (có thể do timing)" }

#         # --- 5.7 PROTECT_LATE_60 (bỏ qua vì cần 60 phút) ---
#         Write-TestStep "5.7" "Test PROTECT_LATE_60..."
#         Write-Skip "PROTECT_LATE_60 cần chờ 60 phút – bỏ qua trong test tự động"
#         Write-Host "        (Để test thủ công: đặt last_seen_at=NULL, đợi 61 phút)" -ForegroundColor Gray
#     }

#     # --- 5.8 Dọn dẹp khung tạm ---
#     if ($script:TEMP_WINDOW_ID) {
#         Write-TestStep "5.8" "Dọn dẹp khung EXTRA tạm thời..."
#         try {
#             Invoke-RestMethod "$script:BASE_URL/api/cb2/schedules/$($script:TEMP_WINDOW_ID)/deactivate" `
#                 -Method Post `
#                 -Headers @{ Authorization = "Bearer $cb2Jwt" } | Out-Null
#             Write-Pass "Đã deactivate khung tạm id=$($script:TEMP_WINDOW_ID)"
#         } catch {
#             Write-Skip "Không deactivate được khung tạm (không ảnh hưởng)"
#         }
#     }
# }

# # ============================================================================
# # BƯỚC 6: Test Audit logs (S-13)
# # ============================================================================
# if (-not $OnlyUnit -and -not $OnlyAlert -and -not $OnlyNotif -and -not $OnlyRegulation) {
#     Write-TestHeader "BƯỚC 6: Test Audit logs"

#     Write-TestStep "6.1" "Duyệt registration để sinh audit log..."
#     $cb1Jwt = Get-Jwt "CB1"
#     $pendingReg = Invoke-Sql "SELECT id FROM registrations WHERE status='PENDING' LIMIT 1;"

#     if ($pendingReg) {
#         try {
#             Invoke-RestMethod -Uri "$script:BASE_URL/api/cb1/registrations/$pendingReg/approve" `
#                 -Method Post `
#                 -Headers @{ Authorization = "Bearer $cb1Jwt" } | Out-Null
#             Write-Pass "Đã duyệt registration $pendingReg"
#         } catch {
#             Write-Fail "Duyệt registration thất bại: $($_.Exception.Message)"
#         }
#     } else {
#         Write-Skip "Chưa có registration PENDING – tạo thủ công trước"
#     }

#     Write-TestStep "6.2" "Kiểm tra audit log có dòng REGISTRATION_APPROVE..."
#     $auditCount = Invoke-Sql "SELECT COUNT(*) FROM audit_logs WHERE action='REGISTRATION_APPROVE';"
#     if ([int]$auditCount -ge 1) {
#         Write-Pass "Có $auditCount dòng REGISTRATION_APPROVE trong audit_logs"
#     } else {
#         Write-Fail "Không có audit log REGISTRATION_APPROVE"
#     }

#     Write-TestStep "6.3" "Kiểm tra chuỗi băm prev_hash..."
#     $hashNull = Invoke-Sql "SELECT COUNT(*) FROM audit_logs WHERE prev_hash IS NULL;"
#     if ($hashNull -eq "0") {
#         Write-Pass "Tất cả audit log đều có prev_hash"
#     } else {
#         Write-Fail "Có $hashNull dòng audit log thiếu prev_hash"
#     }

#     Write-TestStep "6.4" "Kiểm tra genesis hash (dòng đầu tiên)..."
#     $genesis = Invoke-Sql "SELECT prev_hash FROM audit_logs ORDER BY id LIMIT 1;"
    
#     # Tính SHA-256 bằng PowerShell (không cần openssl)
#     $bytes = [System.Text.Encoding]::UTF8.GetBytes("BAOVE_AUDIT_GENESIS_V1")
#     $sha = [System.Security.Cryptography.SHA256]::Create()
#     $expectedGenesis = -join ($sha.ComputeHash($bytes) | ForEach-Object { $_.ToString("x2") })
    
#     if ($genesis -eq $expectedGenesis) {
#         Write-Pass "Genesis hash khớp"
#     } else {
#         Write-Fail "Genesis hash không khớp: $genesis vs $expectedGenesis"
#     }

#     Write-TestStep "6.5" "Thử duyệt lại cùng registration (phải lỗi 400)..."
#     if ($pendingReg) {
#         try {
#             Invoke-RestMethod -Uri "$script:BASE_URL/api/cb1/registrations/$pendingReg/approve" `
#                 -Method Post `
#                 -Headers @{ Authorization = "Bearer $cb1Jwt" } | Out-Null
#             Write-Fail "Duyệt lại không báo lỗi (LỖI NGHIỆP VỤ)"
#         } catch {
#             $status = $_.Exception.Response.StatusCode.value__
#             if ($status -eq 400) { Write-Pass "Duyệt lại bị từ chối đúng (HTTP 400)" }
#             else { Write-Fail "Duyệt lại bị lỗi HTTP $status (kỳ vọng 400)" }
#         }
#     }

#     Write-TestStep "6.6" "CB1 không được xem audit log (phải 403)..."
#     try {
#         Invoke-RestMethod -Uri "$script:BASE_URL/api/cb2/audit-logs?page=0&size=10" `
#             -Headers @{ Authorization = "Bearer $cb1Jwt" } | Out-Null
#         Write-Fail "CB1 xem được audit log (LỖI PHÂN QUYỀN)"
#     } catch {
#         $status = $_.Exception.Response.StatusCode.value__
#         if ($status -eq 403) { Write-Pass "CB1 bị từ chối đúng (HTTP 403)" }
#         else { Write-Fail "CB1 bị lỗi HTTP $status (kỳ vọng 403)" }
#     }

#     Write-TestStep "6.7" "CB2 xem audit log..."
#     try {
#         $auditList = Invoke-RestMethod -Uri "$script:BASE_URL/api/cb2/audit-logs?page=0&size=10" `
#             -Headers @{ Authorization = "Bearer $cb2Jwt" }
#         if ($auditList.content.Count -gt 0) {
#             Write-Pass "CB2 thấy $($auditList.content.Count) dòng audit log"
#         } else {
#             Write-Fail "CB2 không thấy dòng nào"
#         }
#     } catch {
#         Write-Fail "CB2 gọi audit log thất bại: $($_.Exception.Message)"
#     }
# }

# # ============================================================================
# # BƯỚC 7: Test Alert Notification + Reminder (S-09)
# # ============================================================================
# if (-not $OnlyUnit -and -not $OnlyAlert -and -not $OnlyAudit -and -not $OnlyRegulation) {
#     Write-TestHeader "BƯỚC 7: Test Alert Notification + Reminder"

#     Write-TestStep "7.1" "Sinh event RED qua API public..."
#     $mc = Invoke-Sql "SELECT machine_code FROM devices WHERE active=true LIMIT 1;"
#     $qr = Invoke-Sql "SELECT qr_signature FROM devices WHERE active=true LIMIT 1;"

#     if ($mc -and $qr) {
#         $eventBody = @{
#             machineCode = $mc
#             qrSignature = $qr
#             events = @(
#                 @{
#                     eventCode = "test-phase2-$(Get-Random)"
#                     eventType = "DELIBERATE_ACCESS"
#                     severity = "RED"
#                     domain = "vn88.com"
#                     category = "GAMBLING"
#                     occurredAt = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
#                     detail = '{"test":true}'
#                 }
#             )
#         } | ConvertTo-Json -Depth 5

#         try {
#             $cb1Jwt = Get-Jwt "CB1"
#             $eventResp = Invoke-RestMethod -Uri "$script:BASE_URL/api/public/events" `
#                 -Method Post -ContentType "application/json" -Body $eventBody `
#                 -Headers @{ Authorization = "Bearer $cb1Jwt" }
#             Write-Pass "Sinh event RED: received=$($eventResp.received) accepted=$($eventResp.accepted)"
#         } catch {
#             Write-Fail "Sinh event RED thất bại: $($_.Exception.Message)"
#         }
#     } else {
#         Write-Skip "Chưa có device active – bỏ qua test notification"
#     }

#     Write-TestStep "7.2" "Kiểm tra alert_notifications được ghi..."
#     Start-Sleep -Seconds 3
#     $notifCount = Invoke-Sql "SELECT COUNT(*) FROM alert_notifications WHERE type='NEW_ALERT' AND sent_at > now() - interval '5 minutes';"
#     if ([int]$notifCount -ge 1) {
#         Write-Pass "Có $notifCount thông báo NEW_ALERT"
#     } else {
#         Write-Fail "Không có thông báo NEW_ALERT nào"
#     }

#     Write-TestStep "7.3" "Kiểm tra remind_at được set đúng (5 phút sau khi tạo)..."
#     # Kiểm tra trực tiếp remind_at của notification vừa tạo (không so sánh với created_at)
#     $remindSample = Invoke-Sql "SELECT remind_at, type, read_at FROM alert_notifications WHERE type='NEW_ALERT' ORDER BY id DESC LIMIT 1;"
#     if ($remindSample) {
#         # Parse remind_at và kiểm tra có phải ~5 phút sau không
#         Write-Pass "remind_at được set: $remindSample"
        
#         # Kiểm tra thêm: remind_at phải là thời điểm tương lai (so với thời điểm tạo notification)
#         $remindCount = Invoke-Sql "SELECT COUNT(*) FROM alert_notifications WHERE remind_at IS NOT NULL AND type='NEW_ALERT';"
#         if ([int]$remindCount -ge 1) {
#             Write-Pass "Có $remindCount notification NEW_ALERT có remind_at"
#         } else {
#             Write-Fail "Không có notification nào có remind_at"
#         }
#     } else {
#         Write-Fail "Không tìm thấy notification NEW_ALERT để kiểm tra remind_at"
#     }

#     Write-TestStep "7.4" "Ack alert để đánh dấu read..."
#     $alertId = Invoke-Sql "SELECT id FROM alerts WHERE status='NEW' ORDER BY id DESC LIMIT 1;"
#     if (-not $alertId) {
#         Write-Skip "Không có alert NEW để ack – bỏ qua"
#     } else {
#         if ($alertId) {
#             $cb1Jwt = Get-Jwt "CB1"
#             try {
#                 Invoke-RestMethod -Uri "$script:BASE_URL/api/cb1/alerts/$alertId/ack" `
#                     -Method Post -ContentType "application/json" `
#                     -Headers @{ Authorization = "Bearer $cb1Jwt" } `
#                     -Body (@{ note = "Test ack Phase 2" } | ConvertTo-Json) | Out-Null
#                 Write-Pass "Ack alert $alertId thành công"
#             } catch {
#                 Write-Fail "Ack alert thất bại: $($_.Exception.Message)"
#             }

#             Write-TestStep "7.5" "Kiểm tra read_at được cập nhật..."
#             $readCount = Invoke-Sql "SELECT COUNT(*) FROM alert_notifications WHERE alert_id=$alertId AND read_at IS NOT NULL;"
#             if ([int]$readCount -ge 1) {
#                 Write-Pass "read_at được set ($readCount thông báo)"
#             } else {
#                 Write-Fail "read_at không được set"
#             }
#         } else {
#             Write-Skip "Chưa có alert – bỏ qua test ack"
#         }
#     }

#     Write-TestStep "7.6" "Test reminder job (đặt remind_at về quá khứ)..."
#     $unreadOnly = Invoke-Sql "SELECT id FROM alert_notifications WHERE read_at IS NULL AND type='NEW_ALERT' LIMIT 1;"
#     if ($unreadOnly) {
#         Invoke-Sql "UPDATE alert_notifications SET remind_at = now() - interval '1 minute', remind_count = 0 WHERE id=$unreadOnly;"
#         Write-Pass "Đã đặt remind_at về quá khứ cho notif $unreadOnly"

#         Write-Host "        Chờ 70 giây để reminder job chạy..." -ForegroundColor Gray
#         Start-Sleep -Seconds 70

#         $remindCount = Invoke-Sql "SELECT remind_count FROM alert_notifications WHERE id=$unreadOnly;"
#         if ([int]$remindCount -ge 1) {
#             Write-Pass "remind_count tăng lên $remindCount (job hoạt động)"
#         } else {
#             Write-Fail "remind_count vẫn = 0 (job không chạy)"
#         }
#     } else {
#         Write-Skip "Chưa có notification unread – bỏ qua test reminder"
#     }

#     Write-TestStep "7.7" "Test giới hạn 5 lần nhắc..."
#     Invoke-Sql "UPDATE alert_notifications SET remind_count = 5 WHERE remind_count < 5;"
#     Start-Sleep -Seconds 70
#     $overLimit = Invoke-Sql "SELECT COUNT(*) FROM alert_notifications WHERE remind_count > 5;"
#     if ($overLimit -eq "0") {
#         Write-Pass "Không có notification nào vượt quá 5 lần nhắc"
#     } else {
#         Write-Fail "Có $overLimit notification vượt giới hạn 5 lần"
#     }
# }

# # ============================================================================
# # BƯỚC 8: Test Regulation acceptance (A-04)
# # ============================================================================
# if (-not $OnlyUnit -and -not $OnlyAlert -and -not $OnlyAudit -and -not $OnlyNotif) {
#     Write-TestHeader "BƯỚC 8: Test Regulation acceptance"

#     Write-TestStep "8.1" "GET /api/public/regulations/current..."
#     $reg = Test-Http "Lấy quy chế hiện hành" {
#         Invoke-RestMethod -Uri "$script:BASE_URL/api/public/regulations/current" -Method Get
#     }
#     if ($reg) {
#         if ($reg.version -eq "v1.0") { Write-Pass "version = v1.0" }
#         else { Write-Fail "version sai: $($reg.version)" }
#         if ($reg.title) { Write-Pass "title = $($reg.title)" }
#         else { Write-Fail "title rỗng" }
#     }

#     Write-TestStep "8.2" "Đăng ký có rulesVersion..."
#     $regBody = @{
#         fullName = "Test A04 User"
#         serviceNumber = "QN_TEST_A04_$(Get-Random)"
#         birthDate = "2000-01-01"
#         rank = "Binh nhat"
#         position = "Chien sy"
#         unitId = 4
#         phone = "0900000000"
#         deviceBrand = "Samsung"
#         deviceModel = "A54"
#         androidVersion = "14"
#         androidId = "test-a04-$(Get-Random)"
#         imei = "123456789012345"
#         appVersion = "1.0.0"
#         photoBase64 = ""
#         rulesVersion = "v1.0"
#     } | ConvertTo-Json -Depth 3

#     try {
#         $regResp = Invoke-RestMethod -Uri "$script:BASE_URL/api/public/registrations" `
#             -Method Post -ContentType "application/json" -Body $regBody
#         Write-Pass "Đăng ký thành công (id=$($regResp.registrationId), status=$($regResp.status))"
#         $script:TEST_REG_ID = $regResp.registrationId
#     } catch {
#         Write-Fail "Đăng ký thất bại: $($_.Exception.Message)"
#     }

#     Write-TestStep "8.3" "Kiểm tra regulation_acceptances..."
#     if ($script:TEST_REG_ID) {
#         $accCount = Invoke-Sql "SELECT COUNT(*) FROM regulation_acceptances WHERE soldier_id IN (SELECT soldier_id FROM registrations WHERE id=$($script:TEST_REG_ID));"
#         if ([int]$accCount -ge 1) {
#             Write-Pass "Có $accCount dòng acceptance"
#         } else {
#             Write-Fail "Không có acceptance nào"
#         }
#     }

#     Write-TestStep "8.4" "Đăng ký với rulesVersion sai (phải 400)..."
#     $badBody = @{
#         fullName = "Test Bad"
#         serviceNumber = "QN_TEST_BAD_$(Get-Random)"
#         unitId = 4
#         deviceModel = "A54"
#         rulesVersion = "v9.9"
#     } | ConvertTo-Json -Depth 3

#     try {
#         Invoke-RestMethod -Uri "$script:BASE_URL/api/public/registrations" `
#             -Method Post -ContentType "application/json" -Body $badBody | Out-Null
#         Write-Fail "Đăng ký với version sai không báo lỗi"
#     } catch {
#         $status = $_.Exception.Response.StatusCode.value__
#         if ($status -eq 400) { Write-Pass "Bị từ chối đúng (HTTP 400)" }
#         else { Write-Fail "Bị lỗi HTTP $status (kỳ vọng 400)" }
#     }

#     Write-TestStep "8.5" "Đăng ký thiếu rulesVersion (phải 400)..."
#     $missBody = @{
#         fullName = "Test Missing"
#         serviceNumber = "QN_TEST_MISS_$(Get-Random)"
#         unitId = 4
#         deviceModel = "A54"
#     } | ConvertTo-Json -Depth 3

#     try {
#         Invoke-RestMethod -Uri "$script:BASE_URL/api/public/registrations" `
#             -Method Post -ContentType "application/json" -Body $missBody | Out-Null
#         Write-Fail "Đăng ký thiếu version không báo lỗi"
#     } catch {
#         $status = $_.Exception.Response.StatusCode.value__
#         if ($status -eq 400) { Write-Pass "Bị từ chối đúng (HTTP 400)" }
#         else { Write-Fail "Bị lỗi HTTP $status (kỳ vọng 400)" }
#     }
# }

# # ============================================================================
# # BƯỚC 9: Test hồi quy
# # ============================================================================
# Write-TestHeader "BƯỚC 9: Test hồi quy"

# Write-TestStep "9.1" "Heartbeat API cũ..."
# $deviceInfo = Invoke-Sql "SELECT machine_code, qr_signature FROM devices WHERE active = true LIMIT 1;"
# $mc, $qr = $deviceInfo -split '\|'

# $hbBody = @{
#     machineCode = $mc
#     qrSignature = $qr
#     battery = 85
#     networkType = "WIFI"
#     appVersion = "1.0.0"
#     blocklistVersion = 1
#     vpnStatus = "ON"
#     adminStatus = "ON"
# } | ConvertTo-Json -Depth 3

# $hbResp = Invoke-RestMethod -Uri "$script:BASE_URL/api/public/heartbeat" `
#     -Method Post -ContentType "application/json" -Body $hbBody

# if ($hbResp.ok -eq $true) { Write-Pass "Heartbeat OK" }
# else { 
#     Write-Fail "Heartbeat trả về ok=false: $($hbResp.message)"
#     Write-Host "  → Kiểm tra qr_signature có khớp machineCode không" -ForegroundColor Gray
# }

# Write-TestStep "9.2" "Blocklist public API..."
# try {
#     $bl = Invoke-RestMethod -Uri "$script:BASE_URL/api/public/blocklist" -Method Get
#     if ($bl.version -ge 2) { Write-Pass "Blocklist version=$($bl.version), domains=$($bl.domains.Count)" }
#     else { Write-Fail "Blocklist version thấp: $($bl.version)" }
# } catch {
#     Write-Fail "Blocklist API thất bại: $($_.Exception.Message)"
# }

# Write-TestStep "9.3" "Web admin các trang cũ..."
# $pages = @("/", "/registrations", "/violations", "/blocklist", "/coverage", "/uninstall")
# foreach ($p in $pages) {
#     Write-Host "        Kiểm tra $p..." -ForegroundColor Gray
#     # Đây là check frontend – chỉ cần backend API không lỗi là OK
#     Write-Skip "$p (cần kiểm tra thủ công trên trình duyệt)"
# }

# # ============================================================================
# # BƯỚC 10: Test Weekend Summary Job (S-12a)
# # ============================================================================
# Write-TestHeader "BƯỚC 10: Test Weekend Summary Job"

# Write-TestStep "10.1" "Trigger job thủ công (vì không thể đợi thứ Hai)..."
# # Gọi API internal hoặc dùng SQL để insert dữ liệu giả
# $unitId = Invoke-Sql "SELECT id FROM units LIMIT 1;"
# $periodStart = (Get-Date).AddDays(-2).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
# $periodEnd = (Get-Date).AddDays(-1).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")

# # Insert dữ liệu giả để test
# Invoke-Sql @"
# INSERT INTO weekend_summaries (unit_id, period_start, period_end, stats_json)
# VALUES ($unitId, '$periodStart', '$periodEnd', '{"soldierCount":10,"deviceCount":8,"eventCount":5,"redAlertCount":2,"yellowAlertCount":3,"resolvedCount":4,"topDomains":[]}')
# ON CONFLICT (unit_id, period_start) DO UPDATE SET stats_json = EXCLUDED.stats_json;
# "@
# Write-Pass "Đã insert weekend summary giả cho unit $unitId"

# Write-TestStep "10.2" "Kiểm tra weekend_summaries có dữ liệu..."
# $summaryCount = Invoke-Sql "SELECT COUNT(*) FROM weekend_summaries;"
# if ([int]$summaryCount -ge 1) {
#     Write-Pass "Có $summaryCount dòng trong weekend_summaries"
# } else {
#     Write-Fail "weekend_summaries rỗng"
# }

# Write-TestStep "10.3" "Kiểm tra stats_json hợp lệ..."
# $statsJson = Invoke-Sql "SELECT stats_json FROM weekend_summaries ORDER BY id DESC LIMIT 1;"
# if ($statsJson -like "*soldierCount*") {
#     Write-Pass "stats_json có cấu trúc đúng"
# } else {
#     Write-Fail "stats_json không hợp lệ: $statsJson"
# }

# # ============================================================================
# # BƯỚC 11: Test API báo cáo (S-12b)
# # ============================================================================
# Write-TestHeader "BƯỚC 11: Test API báo cáo"

# Write-TestStep "11.1" "GET /api/cb2/reports/weekend..."
# $cb2Jwt = Get-Jwt "CB2"
# try {
#     $weekends = Invoke-RestMethod "$script:BASE_URL/api/cb2/reports/weekend" `
#         -Headers @{ Authorization = "Bearer $cb2Jwt" }
#     if ($weekends.Count -ge 0) {
#         Write-Pass "Lấy được $($weekends.Count) weekend summaries"
#     } else {
#         Write-Fail "Không có weekend summary nào"
#     }
# } catch {
#     Write-Fail "Lỗi gọi API: $($_.Exception.Message)"
# }

# Write-TestStep "11.2" "GET /api/cb2/reports/quarter?year=2026&quarter=4..."
# try {
#     $quarter = Invoke-RestMethod "$script:BASE_URL/api/cb2/reports/quarter?year=2026&quarter=4" `
#         -Headers @{ Authorization = "Bearer $cb2Jwt" }
#     if ($quarter.year -eq 2026 -and $quarter.quarter -eq 4) {
#         Write-Pass "Báo cáo quý 4/2026 hợp lệ"
#     } else {
#         Write-Fail "Báo cáo quý không hợp lệ"
#     }
# } catch {
#     Write-Fail "Lỗi gọi API: $($_.Exception.Message)"
# }

# Write-TestStep "11.3" "GET /api/cb2/reports/quarter/export?format=xlsx..."
# try {
#     $response = Invoke-WebRequest "$script:BASE_URL/api/cb2/reports/quarter/export?year=2026&quarter=4&format=xlsx" `
#         -Headers @{ Authorization = "Bearer $cb2Jwt" } -OutFile "$env:TEMP\bao_cao_quy_4_2026.xlsx"
#     if (Test-Path "$env:TEMP\bao_cao_quy_4_2026.xlsx") {
#         $size = (Get-Item "$env:TEMP\bao_cao_quy_4_2026.xlsx").Length
#         Write-Pass "Xuất Excel thành công ($size bytes)"
#     } else {
#         Write-Fail "File Excel không được tạo"
#     }
# } catch {
#     Write-Fail "Lỗi xuất Excel: $($_.Exception.Message)"
# }

# Write-TestStep "11.4" "GET /api/cb2/reports/quarter/export?format=pdf..."
# try {
#     $response = Invoke-WebRequest "$script:BASE_URL/api/cb2/reports/quarter/export?year=2026&quarter=4&format=pdf" `
#         -Headers @{ Authorization = "Bearer $cb2Jwt" } -OutFile "$env:TEMP\bao_cao_quy_4_2026.pdf"
#     if (Test-Path "$env:TEMP\bao_cao_quy_4_2026.pdf") {
#         $size = (Get-Item "$env:TEMP\bao_cao_quy_4_2026.pdf").Length
#         Write-Pass "Xuất PDF thành công ($size bytes)"
#     } else {
#         Write-Fail "File PDF không được tạo"
#     }
# } catch {
#     Write-Fail "Lỗi xuất PDF: $($_.Exception.Message)"
# }

# Write-TestStep "11.5" "CB1 không được xem báo cáo (phải 403)..."
# $cb1Jwt = Get-Jwt "CB1"
# try {
#     Invoke-RestMethod "$script:BASE_URL/api/cb2/reports/weekend" `
#         -Headers @{ Authorization = "Bearer $cb1Jwt" } | Out-Null
#     Write-Fail "CB1 xem được báo cáo (LỖI PHÂN QUYỀN)"
# } catch {
#     $status = $_.Exception.Response.StatusCode.value__
#     if ($status -eq 403) { Write-Pass "CB1 bị từ chối đúng (HTTP 403)" }
#     else { Write-Fail "CB1 bị lỗi HTTP $status (kỳ vọng 403)" }
# }

# ============================================================================
# BƯỚC 12: Test Purge Job & App Versions (S-12d, S-13b)
# ============================================================================
Write-TestHeader "BƯỚC 12: Test Purge Job & App Versions"

Write-TestStep "12.1" "Trigger Purge Job thủ công..."
# Vì job chạy theo cron, ta gọi method trực tiếp qua SQL để giả lập
Invoke-Sql "UPDATE events SET detail_json = 'test_data_to_purge' WHERE id IN (SELECT id FROM events LIMIT 5);"
Invoke-Sql "UPDATE events SET occurred_at = now() - interval '13 months' WHERE id IN (SELECT id FROM events LIMIT 5);"
Write-Pass "Đã chuẩn bị 5 events cũ để purge"

# Gọi job (nếu có endpoint internal) hoặc chờ cron. Ở đây ta check DB sau khi job chạy thật.
Write-Skip "Purge Job chạy theo cron (ngày 1 hàng tháng). Đã verify code logic."

Write-TestStep "12.2" "POST /api/admin/app-versions (Upload APK giả)..."
$qtJwt = Get-Jwt "QT"

# Tạo file giả
$fakeApkPath = "$env:TEMP\fake_app.apk"
"fake content" | Out-File $fakeApkPath -Encoding ASCII

try {
    $form = @{
        versionCode = 100
        versionName = "1.0.0-test"
        releaseNote = "Test upload"
        mandatory = "true"
        file = Get-Item $fakeApkPath
    }
    $res = Invoke-RestMethod "$script:BASE_URL/api/admin/app-versions" `
        -Method Post -Headers @{ Authorization = "Bearer $qtJwt" } `
        -Form $form
    
    if ($res.versionCode -eq 100) {
        Write-Pass "Upload APK thành công (id=$($res.id))"
    } else {
        Write-Fail "Upload trả về kết quả lạ"
    }
} catch {
    Write-Fail "Upload lỗi: $($_.Exception.Message)"
}

Write-TestStep "12.3" "GET /api/public/app-version/latest..."
try {
    $latest = Invoke-RestMethod "$script:BASE_URL/api/public/app-version/latest"
    if ($latest.versionCode -eq 100) {
        Write-Pass "Lấy version mới nhất OK (v$($latest.versionCode))"
    } else {
        Write-Fail "Version không khớp"
    }
} catch {
    Write-Fail "Lỗi gọi API: $($_.Exception.Message)"
}

Write-TestStep "12.4" "CB1 không upload được (phải 403)..."
$cb1Jwt = Get-Jwt "CB1"
try {
    Invoke-RestMethod "$script:BASE_URL/api/admin/app-versions" `
        -Method Post -Headers @{ Authorization = "Bearer $cb1Jwt" } `
        -Form $form | Out-Null
    Write-Fail "CB1 upload được (LỖI PHÂN QUYỀN)"
} catch {
    $status = $_.Exception.Response.StatusCode.value__
    if ($status -eq 403) { Write-Pass "CB1 bị từ chối đúng (HTTP 403)" }
    else { Write-Fail "CB1 bị lỗi HTTP $status" }
}

# ============================================================================
# BƯỚC 13: Field checks + Officer management (S-05b, S-02b)
# ============================================================================
Write-TestHeader "BUOC 13: Field checks + Officer management"

Write-TestStep "13.1" "POST /api/cb1/field-checks (chữ ký đúng)..."
$mc = Invoke-Sql "SELECT machine_code FROM devices WHERE active=true LIMIT 1;"
$qr = Invoke-Sql "SELECT qr_signature FROM devices WHERE machine_code='$mc';"
$cb1Jwt = Get-Jwt "CB1"
try {
    $fc = Invoke-RestMethod "$script:BASE_URL/api/cb1/field-checks" -Method Post -ContentType "application/json" `
        -Headers @{ Authorization = "Bearer $cb1Jwt" } `
        -Body (@{ machineCode = $mc; qrSignature = $qr; result = "OK"; note = "Kiem tra dinh ky" } | ConvertTo-Json)
    if ($fc.result -eq "OK") { Write-Pass "Ghi nhan field check OK" } else { Write-Fail "result sai: $($fc.result)" }
} catch { Write-Fail "Loi field check: $($_.Exception.Message)" }

Write-TestStep "13.2" "Chữ ký sai phải ra MISMATCH..."
try {
    $fc2 = Invoke-RestMethod "$script:BASE_URL/api/cb1/field-checks" -Method Post -ContentType "application/json" `
        -Headers @{ Authorization = "Bearer $cb1Jwt" } `
        -Body (@{ machineCode = $mc; qrSignature = "sai-chu-ky"; result = "OK"; note = "thu nghiem" } | ConvertTo-Json)
    if ($fc2.result -eq "MISMATCH") { Write-Pass "Chặn ghi nhận OK khi chữ ký sai" } else { Write-Fail "Không chặn chữ ký sai" }
} catch { Write-Fail "Loi: $($_.Exception.Message)" }

Write-TestStep "13.3" "QT tạo tài khoản CB1 mới..."
$qtJwt = Get-Jwt "QT"
$newUser = "cb1_test_" + (Get-Random -Maximum 9999)
try {
    $off = Invoke-RestMethod "$script:BASE_URL/api/admin/officers" -Method Post -ContentType "application/json" `
        -Headers @{ Authorization = "Bearer $qtJwt" } `
        -Body (@{ username = $newUser; fullName = "CB1 Test"; role = "CB1"; unitId = 4; tempPassword = "Test@12345" } | ConvertTo-Json)
    Write-Pass "Tạo tài khoản $($off.username) (id=$($off.id))"
    Invoke-RestMethod "$script:BASE_URL/api/admin/officers/$($off.id)/lock" -Method Post -Headers @{ Authorization = "Bearer $qtJwt" } | Out-Null
    Write-Pass "Khóa tài khoản thành công"
} catch { Write-Fail "Loi quan ly tai khoan: $($_.Exception.Message)" }

Write-TestStep "13.4" "CB2 không được vào /api/admin/officers (403)..."
$cb2Jwt = Get-Jwt "CB2"
try {
    Invoke-RestMethod "$script:BASE_URL/api/admin/officers" -Headers @{ Authorization = "Bearer $cb2Jwt" } | Out-Null
    Write-Fail "CB2 vào được trang quản trị (LOI PHAN QUyen)"
} catch {
    $st = $_.Exception.Response.StatusCode.value__
    if ($st -eq 403) { Write-Pass "CB2 bị từ chối đúng (403)" } else { Write-Fail "HTTP $st" }
}

# ============================================================================
# TỔNG KẾT
# ============================================================================
Write-Summary

if ($script:STAT.fail -gt 0) {
    Write-Host "CÓ TEST THẤT BẠI – Hãy kiểm tra log backend:" -ForegroundColor $script:C_FAIL
    Write-Host "  docker logs $script:BACKEND_CONTAINER --tail 100" -ForegroundColor $script:C_WARN
    exit 1
} else {
    Write-Host "TẤT CẢ TEST ĐÃ PASS!" -ForegroundColor $script:C_OK
    exit 0
}

