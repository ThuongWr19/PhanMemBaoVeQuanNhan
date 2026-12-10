export const SEVERITY_LABELS: Record<string, string> = {
  RED: 'Đỏ',
  YELLOW: 'Vàng',
  RECORD: 'Ghi nhận',
}

export const ALERT_STATUS_LABELS: Record<string, string> = {
  NEW: 'Mới',
  ACKED: 'Đã nhận',
  ESCALATED: 'Chuyển cấp',
  CONFISCATED: 'Đã thu máy',
  RESOLVED: 'Đã xử lý',
  DISMISSED: 'Đã bỏ qua',
}

export const EVENT_TYPE_LABELS: Record<string, string> = {
  DELIBERATE_ACCESS: 'Cố tình truy cập web cấm',
  BLOCKED_VISIT: 'Chặn truy cập',
  NAIVE_REPEAT_3: 'Vào nhầm từ 3 lần',
  VPN_OFF: 'Tắt VPN',
  ADMIN_OFF: 'Tắt quyền quản trị',
  APP_REMOVED_UNAUTH: 'Gỡ app trái phép',
  DEVICE_OFF: 'Tắt nguồn',
  HEARTBEAT_LOST_15: 'Mất liên lạc quá 15 phút',
  PROTECT_LATE_60: 'Bật bảo vệ trễ quá 60 phút',
}

export const REGISTRATION_STATUS_LABELS: Record<string, string> = {
  PENDING: 'Chờ duyệt',
  ROSTER_MISMATCH: 'Không khớp quân số',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Từ chối',
}

export const REMOVAL_STATUS_LABELS: Record<string, string> = {
  PENDING: 'Chờ duyệt',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Từ chối',
  COMPLETED: 'Hoàn thành',
  CANCELED: 'Đã hủy',
}

export const REMOVAL_REASON_LABELS: Record<string, string> = {
  DISCHARGE: 'Xuất ngũ',
  TRANSFER_REGION: 'Chuyển quân khu',
  END_TOUR: 'Hết đợt công tác',
  CHANGE_DEVICE: 'Đổi máy',
}

export const BLOCK_STATUS_LABELS: Record<string, string> = {
  PENDING: 'Chờ duyệt',
  ACTIVE: 'Đang chặn',
  INACTIVE: 'Ngừng chặn',
  REJECTED: 'Từ chối',
}

export const BLOCK_CATEGORY_LABELS: Record<string, string> = {
  GAMBLING: 'Cờ bạc',
  BETTING: 'Cá độ',
  SCAM: 'Lừa đảo',
  DRUG: 'Ma túy',
}

export function label(map: Record<string, string>, value: string | null | undefined, fallback = 'Không rõ'): string {
  if (!value) return fallback
  return map[value] ?? value
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return 'Chưa có'
  try {
    return new Date(iso).toLocaleString('vi-VN')
  } catch {
    return iso
  }
}

export function textOr(value: string | null | undefined, fallback: string): string {
  if (!value || value.trim() === '') return fallback
  return value
}