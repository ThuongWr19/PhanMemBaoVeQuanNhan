import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  dashboardApi,
  type DetailedDashboardStats,
  type WeekendState,
} from '../api/dashboard'
import Badge from '../components/ui/Badge'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import {
  EVENT_TYPE_LABELS,
  SEVERITY_LABELS,
  formatDateTime,
  label,
  textOr,
} from '../lib/labels'

type Tone = 'olive' | 'red' | 'amber' | 'blue' | 'gray'

const TONE_BAR: Record<Tone, string> = {
  olive: 'bg-olive-600',
  red: 'bg-red-600',
  amber: 'bg-amber-600',
  blue: 'bg-blue-600',
  gray: 'bg-slate-300',
}

const TONE_TEXT: Record<Tone, string> = {
  olive: 'text-olive-700',
  red: 'text-red-600',
  amber: 'text-amber-700',
  blue: 'text-blue-700',
  gray: 'text-text-primary',
}

interface StatTile {
  key: string
  title: string
  value: number
  sub: string
  tone: Tone
  path: string
}

function StatCard({ tile }: { tile: StatTile }) {
  const nav = useNavigate()
  return (
    <button
      type="button"
      title={tile.title}
      onClick={() => nav(tile.path)}
      className="relative w-full overflow-hidden rounded-lg border border-border-subtle bg-white px-4 py-3 text-left transition-colors hover:border-olive-600 focus:outline-none focus:ring-2 focus:ring-olive-500"
    >
      <span
        className={`absolute inset-y-0 left-0 w-1 ${TONE_BAR[tile.tone]}`}
        aria-hidden="true"
      />
      <div className="flex items-baseline justify-between gap-2">
        <span className="truncate text-xs font-medium text-text-secondary">
          {tile.title}
        </span>
        <span className={`text-2xl font-bold tabular-nums ${TONE_TEXT[tile.tone]}`}>
          {tile.value.toLocaleString('vi-VN')}
        </span>
      </div>
      <div className="mt-1 truncate text-[11px] text-text-secondary">{tile.sub}</div>
    </button>
  )
}

function severityBadgeColor(severity: string) {
  if (severity === 'RED') return 'red' as const
  if (severity === 'YELLOW') return 'amber' as const
  return 'olive' as const
}

export default function Dashboard() {
  const navigate = useNavigate()
  const [fetchState, setFetchState] = useState<{ data: DetailedDashboardStats } | null>(null)
  const [weekend, setWeekend] = useState<WeekendState | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState && !error

  useEffect(() => {
    let ignore = false
    dashboardApi
      .getDetailedStats()
      .then((data) => {
        if (!ignore) setFetchState({ data })
      })
      .catch((err) => {
        if (!ignore) setError(err?.response?.data?.message || 'Không thể tải dữ liệu tổng quan')
      })
    return () => {
      ignore = true
    }
  }, [])

  useEffect(() => {
    let ignore = false
    dashboardApi
      .weekend()
      .then((w) => {
        if (!ignore) setWeekend(w)
      })
      .catch(() => {
        /* không chặn màn hình nếu lỗi lấy khung cuối tuần */
      })
    return () => {
      ignore = true
    }
  }, [])

  if (loading) {
    return (
      <div className="p-20 flex justify-center">
        <Spinner size="lg" />
      </div>
    )
  }
  if (error || !fetchState) {
    return (
      <div className="p-10 text-red-600 bg-red-50 rounded-lg border border-red-200">
        {error || 'Lỗi không xác định'}
      </div>
    )
  }

  const s = fetchState.data
  const rateWidth = Math.min(100, Math.max(0, s.installRate))

  const peopleTiles: StatTile[] = [
    {
      key: 'soldiers',
      title: 'Tổng quân nhân',
      value: s.totalSoldiers,
      sub: 'đã đăng ký trên hệ thống',
      tone: 'olive',
      path: '/coverage',
    },
    {
      key: 'devices',
      title: 'Thiết bị đã đăng ký',
      value: s.totalDevices,
      sub: `tỷ lệ cài đặt ${s.installRate}%`,
      tone: 'olive',
      path: '/coverage',
    },
    {
      key: 'active',
      title: 'Thiết bị hoạt động',
      value: s.activeDevices,
      sub: 'còn hiệu lực quản lý',
      tone: 'olive',
      path: '/coverage',
    },
    {
      key: 'lost',
      title: 'Mất liên lạc',
      value: s.lostContactDevices,
      sub: 'không heartbeat quá 15 phút',
      tone: s.lostContactDevices > 0 ? 'amber' : 'gray',
      path: '/coverage',
    },
  ]

  const alertTiles: StatTile[] = [
    {
      key: 'protected',
      title: 'Đang bật bảo vệ',
      value: s.protectedDevices,
      sub: 'VPN bật trong 15 phút gần nhất',
      tone: 'olive',
      path: '/coverage',
    },
    {
      key: 'red',
      title: 'Cảnh báo đỏ chờ xử lý',
      value: s.newRedAlerts,
      sub: 'cố tình truy cập, ngắt bảo vệ',
      tone: s.newRedAlerts > 0 ? 'red' : 'gray',
      path: '/violations?severity=RED&alertStatus=NEW',
    },
    {
      key: 'yellow',
      title: 'Cảnh báo vàng chờ xử lý',
      value: s.newYellowAlerts,
      sub: 'mất liên lạc, vào nhầm nhiều lần',
      tone: s.newYellowAlerts > 0 ? 'amber' : 'gray',
      path: '/violations?severity=YELLOW&alertStatus=NEW',
    },
    {
      key: 'acked',
      title: 'Đã nhận xử lý',
      value: s.acknowledgedAlerts,
      sub: 'cán bộ đã xác nhận cảnh báo',
      tone: 'blue',
      path: '/violations?alertStatus=ACKED',
    },
    {
      key: 'confiscated',
      title: 'Đã thu máy',
      value: s.confiscatedAlerts,
      sub: 'đã ghi nhận hình thức xử lý',
      tone: 'blue',
      path: '/violations?alertStatus=CONFISCATED',
    },
    {
      key: 'pendingReg',
      title: 'Chờ duyệt đăng ký',
      value: s.pendingRegistrations,
      sub: 'hồ sơ mới và không khớp quân số',
      tone: s.pendingRegistrations > 0 ? 'amber' : 'gray',
      path: '/registrations?status=PENDING',
    },
  ]

  return (
    <div className="space-y-4">
      {/* ===== Hero gọn: tiêu đề + khung cuối tuần + tỷ lệ cài ===== */}
      <div className="rounded-xl bg-olive-950 p-5 text-white">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold">Tổng quan hệ thống</h1>
            <p className="mt-1 text-xs text-olive-100">
              Cập nhật lúc {formatDateTime(new Date().toISOString())}
              {weekend ? ` · Giờ máy chủ ${weekend.timezone}` : ''}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Badge color={weekend?.active ? 'olive' : 'gray'}>
              {weekend
                ? weekend.active
                  ? 'Đang trong khung cuối tuần'
                  : 'Ngoài khung cuối tuần'
                : 'Đang tải khung cuối tuần'}
            </Badge>
            {weekend && (
              <span className="text-xs text-olive-100">
                {weekend.active ? 'Kết thúc' : 'Bắt đầu'}:{' '}
                {formatDateTime(weekend.active ? weekend.endAt : weekend.startAt)}
              </span>
            )}
          </div>
        </div>
        <div className="mt-4">
          <div className="flex items-center justify-between text-xs text-olive-100">
            <span>Tỷ lệ cài đặt toàn đơn vị</span>
            <span className="font-bold text-white">{s.installRate}%</span>
          </div>
          <div className="mt-1 h-2 rounded-full bg-olive-700">
            <div
              className="h-2 rounded-full bg-olive-100"
              style={{ width: `${rateWidth}%` }}
            />
          </div>
        </div>
      </div>

      {/* ===== Nhóm 1: Quân nhân và thiết bị ===== */}
      <section className="space-y-2">
        <h2 className="text-xs font-semibold uppercase tracking-wide text-text-secondary">
          Quân nhân và thiết bị
        </h2>
        <div className="grid grid-cols-2 gap-3 xl:grid-cols-4">
          {peopleTiles.map((t) => (
            <StatCard key={t.key} tile={t} />
          ))}
        </div>
      </section>

      {/* ===== Nhóm 2: Bảo vệ, cảnh báo và duyệt ===== */}
      <section className="space-y-2">
        <h2 className="text-xs font-semibold uppercase tracking-wide text-text-secondary">
          Bảo vệ, cảnh báo và duyệt
        </h2>
        <div className="grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-6">
          {alertTiles.map((t) => (
            <StatCard key={t.key} tile={t} />
          ))}
        </div>
      </section>

      {/* ===== Bảng chi tiết ===== */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card title="Tên miền bị chặn nhiều nhất" className="h-full">
          {s.topDomains.length === 0 ? (
            <div className="text-center text-text-secondary py-10">Chưa có dữ liệu</div>
          ) : (
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-2 font-medium">Tên miền</th>
                  <th className="text-right px-4 py-2 font-medium">Số lần chặn</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {s.topDomains.map((d) => (
                  <tr key={d.domain} className="hover:bg-olive-50/50">
                    <td className="px-4 py-2 font-mono text-text-primary">{d.domain}</td>
                    <td className="px-4 py-2 text-right font-bold text-olive-700">
                      {d.count.toLocaleString('vi-VN')}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Card>

        <Card
          title="Vi phạm gần đây"
          className="h-full"
          extra={
            <button
              onClick={() => navigate('/violations')}
              className="text-xs text-olive-700 hover:underline font-medium"
            >
              Xem tất cả
            </button>
          }
        >
          {s.recentViolations.length === 0 ? (
            <div className="text-center text-text-secondary py-10">Không có vi phạm</div>
          ) : (
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-2 font-medium">Thời gian</th>
                  <th className="text-left px-4 py-2 font-medium">Mức</th>
                  <th className="text-left px-4 py-2 font-medium">Quân nhân</th>
                  <th className="text-left px-4 py-2 font-medium">Hành vi</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {s.recentViolations.map((v) => (
                  <tr
                    key={v.eventId}
                    className="hover:bg-olive-50/50 cursor-pointer"
                    onClick={() => navigate(`/violations/${v.eventId}`)}
                  >
                    <td className="px-4 py-2 text-text-secondary whitespace-nowrap text-xs">
                      {formatDateTime(v.occurredAt)}
                    </td>
                    <td className="px-4 py-2">
                      <Badge color={severityBadgeColor(v.severity)}>
                        {label(SEVERITY_LABELS, v.severity)}
                      </Badge>
                    </td>
                    <td className="px-4 py-2 font-medium text-text-primary">
                      {textOr(v.soldierName, 'Không rõ')}
                    </td>
                    <td className="px-4 py-2 text-text-secondary text-xs">
                      {label(EVENT_TYPE_LABELS, v.eventType)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Card>
      </div>

      {/* ===== Thống kê theo đơn vị ===== */}
      <Card title="Thống kê theo đơn vị">
        {s.unitStats.length === 0 ? (
          <div className="text-center text-text-secondary py-10">Chưa có dữ liệu đơn vị</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-2 font-medium">Đơn vị</th>
                  <th className="text-right px-4 py-2 font-medium">Quân nhân</th>
                  <th className="text-right px-4 py-2 font-medium">Thiết bị</th>
                  <th className="text-right px-4 py-2 font-medium">Tỷ lệ cài</th>
                  <th className="text-right px-4 py-2 font-medium">Cảnh báo đỏ</th>
                  <th className="text-right px-4 py-2 font-medium">Cảnh báo vàng</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {s.unitStats.map((u) => {
                  const rate = u.soldiers > 0 ? Math.round((u.devices / u.soldiers) * 100) : 0
                  return (
                    <tr key={u.unitId} className="hover:bg-olive-50/50">
                      <td className="px-4 py-2 font-medium text-text-primary">{u.unitName}</td>
                      <td className="px-4 py-2 text-right text-text-secondary">{u.soldiers}</td>
                      <td className="px-4 py-2 text-right text-text-secondary">{u.devices}</td>
                      <td className="px-4 py-2 text-right">
                        <span
                          className={`font-bold ${rate === 100 ? 'text-olive-700' : 'text-amber-700'}`}
                        >
                          {rate}%
                        </span>
                      </td>
                      <td className="px-4 py-2 text-right text-red-600 font-medium">
                        {u.redAlerts > 0 ? u.redAlerts : 'Không có'}
                      </td>
                      <td className="px-4 py-2 text-right text-amber-600 font-medium">
                        {u.yellowAlerts > 0 ? u.yellowAlerts : 'Không có'}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  )
}