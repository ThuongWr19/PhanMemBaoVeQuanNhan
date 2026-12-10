import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { soldierApi, type SoldierDetail } from '../api/soldier'
import type { ViolationItem } from '../api/violation'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import Pagination from '../components/ui/Pagination'
import { SEVERITY_LABELS, EVENT_TYPE_LABELS, ALERT_STATUS_LABELS, label, formatDateTime, textOr } from '../lib/labels'

function severityColor(severity: string) {
  if (severity === 'RED') return 'red' as const
  if (severity === 'YELLOW') return 'orange' as const
  return 'gray' as const
}

export default function SoldierDetailPage() {
  const { id } = useParams()
  const nav = useNavigate()
  const soldierId = Number(id)
  const [page, setPage] = useState(0)
  const [error, setError] = useState<string | null>(null)

  type FetchResult = { detail: SoldierDetail; violations: ViolationItem[]; totalPages: number; totalElements: number }
  const [fetchState, setFetchState] = useState<{ page: number; result: FetchResult } | null>(null)
  const isLoading = !fetchState || fetchState.page !== page || !fetchState.result.detail
  const detail = fetchState?.result.detail || null
  const violations = isLoading ? [] : fetchState!.result.violations
  const totalPages = isLoading ? 0 : fetchState!.result.totalPages
  const totalElements = isLoading ? 0 : fetchState!.result.totalElements

  useEffect(() => {
    if (!soldierId) return
    let ignore = false
    Promise.all([soldierApi.detail(soldierId), soldierApi.violations(soldierId, page, 20)])
      .then(([d, v]) => {
        if (!ignore) {
          setFetchState({ page, result: { detail: d, violations: v.content, totalPages: v.totalPages, totalElements: v.totalElements } })
          setError(null)
        }
      })
      .catch((err) => {
        if (!ignore) {
          const e = err as { response?: { data?: { message?: string } } }
          setError(e.response?.data?.message || 'Lỗi tải thông tin quân nhân')
        }
      })
    return () => { ignore = true }
  }, [soldierId, page])

  if (error && !detail) return <div className="p-10 text-red-600 bg-red-50 rounded-lg border border-red-200">{error}</div>
  if (isLoading || !detail) return <div className="p-20 flex justify-center"><Spinner size="lg" /></div>

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h1 className="text-xl font-semibold">Hồ sơ quân nhân</h1>
            <p className="text-olive-100 text-sm mt-1">Thông tin cá nhân, thiết bị, trạng thái bảo vệ và lịch sử vi phạm.</p>
          </div>
          <Button variant="secondary" onClick={() => nav(-1)}>Quay lại</Button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <Card className="p-5 bg-white border border-border-subtle" title="Thông tin cá nhân">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Họ tên</span><b className="text-text-primary">{detail.fullName}</b></div>
            <div className="flex justify-between"><span className="text-text-secondary">Số hiệu</span><span>{textOr(detail.serviceNumber, 'Không có')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Ngày sinh</span><span>{textOr(detail.birthDate, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Cấp bậc</span><span>{textOr(detail.rank, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Chức vụ</span><span>{textOr(detail.position, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Đơn vị</span><span>{textOr(detail.unitName, 'Chưa gán đơn vị')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Trạng thái</span>
              {detail.active ? <Badge color="olive">Đang hoạt động</Badge> : <Badge color="red">Không hoạt động</Badge>}
            </div>
          </div>
        </Card>

        <Card className="p-5 bg-white border border-border-subtle" title="Thiết bị">
          {detail.device ? (
            <div className="space-y-2 text-sm mt-2">
              <div className="flex justify-between"><span className="text-text-secondary">Máy</span><span>{textOr(detail.device.brand, 'Không rõ')} {textOr(detail.device.model, '')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Android</span><span>{textOr(detail.device.androidVersion, 'Không rõ')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">IMEI</span><span className="font-mono text-xs">{textOr(detail.device.imei, 'Không có')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Mã máy</span><span className="font-mono text-xs text-olive-700">{textOr(detail.device.machineCode, 'Không có')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Lần cuối thấy</span><span className="text-xs">{formatDateTime(detail.device.lastSeenAt)}</span></div>
            </div>
          ) : (
            <div className="text-sm text-text-secondary mt-2">Chưa có thiết bị</div>
          )}
        </Card>

        <Card className="p-5 bg-white border border-border-subtle" title="Bảo vệ và Vi phạm">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Trực tuyến</span>
              {detail.protection.online ? <Badge color="olive">Trực tuyến</Badge> : <Badge color="red">Ngoại tuyến</Badge>}
            </div>
            <div className="flex justify-between"><span className="text-text-secondary">VPN</span><span>{textOr(detail.protection.vpnStatus, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Quản trị</span><span>{textOr(detail.protection.adminStatus, 'Không rõ')}</span></div>
            <div className="pt-3 border-t border-border-subtle mt-3">
              <div className="flex justify-between py-1"><span className="text-text-secondary">Cảnh báo đỏ</span><b className="text-red-600">{detail.summary.redCount}</b></div>
              <div className="flex justify-between py-1"><span className="text-text-secondary">Cảnh báo vàng</span><b className="text-amber-600">{detail.summary.yellowCount}</b></div>
              <div className="flex justify-between py-1"><span className="text-text-secondary">Ghi nhận</span><b>{detail.summary.recordCount}</b></div>
            </div>
          </div>
        </Card>
      </div>

      <Card className="overflow-hidden bg-white border border-border-subtle" title="Lịch sử vi phạm">
        {violations.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">Chưa có vi phạm</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700 border-b border-olive-100">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Thời gian</th>
                  <th className="text-left px-4 py-3 font-medium">Mức</th>
                  <th className="text-left px-4 py-3 font-medium">Hành vi</th>
                  <th className="text-left px-4 py-3 font-medium">Tên miền</th>
                  <th className="text-left px-4 py-3 font-medium">Cảnh báo</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {violations.map((v) => (
                  <tr key={v.eventId} className="hover:bg-olive-50/50">
                    <td className="px-4 py-3 whitespace-nowrap text-xs text-text-secondary">{formatDateTime(v.occurredAt)}</td>
                    <td className="px-4 py-3"><Badge color={severityColor(v.severity)}>{label(SEVERITY_LABELS, v.severity)}</Badge></td>
                    <td className="px-4 py-3 font-medium">{label(EVENT_TYPE_LABELS, v.eventType)}</td>
                    <td className="px-4 py-3 font-mono text-xs">{textOr(v.domain, 'Không có tên miền')}</td>
                    <td className="px-4 py-3">
                      {v.alertStatus ? <Badge color="blue">{label(ALERT_STATUS_LABELS, v.alertStatus)}</Badge> : <span className="text-text-secondary text-xs">Chưa có cảnh báo</span>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <Pagination page={page} totalPages={totalPages} totalElements={totalElements} onPageChange={setPage} />
    </div>
  )
}