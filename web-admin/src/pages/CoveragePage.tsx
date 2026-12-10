import { useEffect, useMemo, useState } from 'react'
import { coverageApi, type CoverageItem, type CoverageResponse } from '../api/coverage'
import Badge from '../components/ui/Badge'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { formatDateTime } from '../lib/labels'

type TabKey = 'notInstalled' | 'pendingApproval' | 'inactiveLastFrame'

const TAB_ORDER: TabKey[] = ['notInstalled', 'pendingApproval', 'inactiveLastFrame']

const TAB_META: Record<TabKey, { label: string; hint: string; lastCol: string }> = {
  notInstalled: {
    label: 'Chưa cài đặt',
    hint: 'Có trong quân số nhưng chưa đăng ký thiết bị',
    lastCol: 'Tình trạng',
  },
  pendingApproval: {
    label: 'Chờ duyệt',
    hint: 'Đã đăng ký, đang chờ cán bộ duyệt hồ sơ',
    lastCol: 'Trạng thái hồ sơ',
  },
  inactiveLastFrame: {
    label: 'Không hoạt động',
    hint: 'Đã duyệt nhưng không gửi heartbeat 48 giờ gần nhất',
    lastCol: 'Hoạt động cuối',
  },
}

interface Row {
  key: string
  serviceNumber: string
  fullName: string
  unitName: string
  status: string | null
  lastSeen: string | null
}

function toRows(tab: TabKey, items: CoverageItem[] | undefined): Row[] {
  if (!items || !Array.isArray(items)) return []
  return items.map((it, i) => ({
    key: `${tab}-${it.service_number ?? 'null'}-${i}`,
    serviceNumber: it.service_number || 'Không có số hiệu',
    fullName: it.full_name || 'Không rõ họ tên',
    unitName: it.unit_name || 'Chưa gán đơn vị',
    status: it.status ?? null,
    lastSeen: it.last_seen_at ?? null,
  }))
}

function registrationStatusLabel(status: string | null): string {
  if (status === 'ROSTER_MISMATCH') return 'Không khớp quân số'
  return 'Chờ duyệt'
}

function renderLastCell(tab: TabKey, r: Row) {
  if (tab === 'notInstalled') {
    return <Badge color="red">Chưa cài app</Badge>
  }
  if (tab === 'pendingApproval') {
    return (
      <Badge color={r.status === 'ROSTER_MISMATCH' ? 'orange' : 'amber'}>
        {registrationStatusLabel(r.status)}
      </Badge>
    )
  }
  return (
    <div className="text-xs">
      <div className="text-text-primary">
        {r.lastSeen ? formatDateTime(r.lastSeen) : 'Chưa có heartbeat'}
      </div>
      <div className="text-text-secondary">Ngừng hoạt động quá 48 giờ</div>
    </div>
  )
}

export default function CoveragePage() {
  const [activeTab, setActiveTab] = useState<TabKey>('notInstalled')
  const [search, setSearch] = useState('')

  const [fetchState, setFetchState] = useState<{ data: CoverageResponse } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState && !error

  useEffect(() => {
    let ignore = false
    coverageApi
      .get()
      .then((data) => {
        if (!ignore) setFetchState({ data })
      })
      .catch((e) => {
        if (!ignore) setError(e?.response?.data?.message || 'Không tải được dữ liệu rà soát')
      })
    return () => {
      ignore = true
    }
  }, [])

  const rowsByTab = useMemo<Record<TabKey, Row[]>>(() => {
    const d = fetchState?.data
    return {
      notInstalled: toRows('notInstalled', d?.notInstalled),
      pendingApproval: toRows('pendingApproval', d?.pendingApproval),
      inactiveLastFrame: toRows('inactiveLastFrame', d?.inactiveLastFrame),
    }
  }, [fetchState])

  const rows = useMemo(() => {
    const base = rowsByTab[activeTab]
    const q = search.trim().toLowerCase()
    if (!q) return base
    return base.filter(
      (r) =>
        r.fullName.toLowerCase().includes(q) ||
        r.serviceNumber.toLowerCase().includes(q) ||
        r.unitName.toLowerCase().includes(q)
    )
  }, [rowsByTab, activeTab, search])

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Rà soát cài đặt</h1>
        <p className="text-olive-100 text-sm mt-1">
          Theo dõi tình trạng cài đặt và hoạt động của app theo quân số đơn vị
        </p>
      </div>

      {/* 3 thẻ tab */}
      <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
        {TAB_ORDER.map((tab) => {
          const active = tab === activeTab
          const count = rowsByTab[tab].length
          return (
            <button
              key={tab}
              type="button"
              onClick={() => setActiveTab(tab)}
              className={`relative overflow-hidden rounded-lg border px-4 py-3 text-left transition-colors ${
                active
                  ? 'border-olive-700 bg-olive-50'
                  : 'border-border-subtle bg-white hover:border-olive-300'
              }`}
            >
              <span
                className={`absolute inset-y-0 left-0 w-1 ${
                  tab === 'notInstalled'
                    ? 'bg-red-600'
                    : tab === 'pendingApproval'
                      ? 'bg-amber-600'
                      : 'bg-slate-300'
                }`}
                aria-hidden="true"
              />
              <div className="flex items-baseline justify-between gap-2">
                <span className="text-xs font-medium text-text-secondary">
                  {TAB_META[tab].label}
                </span>
                <span className="text-2xl font-bold tabular-nums text-text-primary">
                  {count}
                </span>
              </div>
              <div className="mt-1 text-[11px] text-text-secondary">{TAB_META[tab].hint}</div>
            </button>
          )
        })}
      </div>

      {/* Ô tìm kiếm */}
      <Card className="p-3 bg-white border border-border-subtle">
        <input
          className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg focus:ring-2 focus:ring-olive-500 outline-none"
          placeholder="Tìm theo họ tên, số hiệu, đơn vị..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <div className="mt-2 text-xs text-text-secondary">
          Đang hiển thị {rows.length} / {rowsByTab[activeTab].length} quân nhân thuộc nhóm{' '}
          {TAB_META[activeTab].label}
        </div>
      </Card>

      {error && (
        <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
          {error}
        </div>
      )}

      {/* key={activeTab} buộc remount toàn bộ bảng khi đổi tab,
          tránh React tái sử dụng nhầm dòng giữa các danh sách */}
      <Card className="overflow-hidden bg-white border border-border-subtle" key={activeTab}>
        {loading ? (
          <div className="p-10 flex justify-center">
            <Spinner size="lg" />
          </div>
        ) : rows.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">
            {search.trim()
              ? 'Không tìm thấy quân nhân phù hợp trong nhóm này'
              : 'Không có quân nhân nào trong nhóm này'}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700 border-b border-olive-100">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">STT</th>
                  <th className="text-left px-4 py-3 font-medium">Số hiệu</th>
                  <th className="text-left px-4 py-3 font-medium">Họ và tên</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">
                    {TAB_META[activeTab].lastCol}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {rows.map((r, i) => (
                  <tr key={r.key} className="hover:bg-olive-50/50 transition-colors">
                    <td className="px-4 py-3 text-text-secondary">{i + 1}</td>
                    <td className="px-4 py-3 font-mono text-xs text-text-primary">
                      {r.serviceNumber}
                    </td>
                    <td className="px-4 py-3 font-medium text-text-primary">{r.fullName}</td>
                    <td className="px-4 py-3 text-text-secondary">{r.unitName}</td>
                    <td className="px-4 py-3">{renderLastCell(activeTab, r)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  )
}