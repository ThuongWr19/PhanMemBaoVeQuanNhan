import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { violationApi, type ViolationItem } from '../api/violation'
import { alertApi } from '../api/alert'
import { useAuthStore } from '../store/authStore'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import {
  SEVERITY_LABELS, EVENT_TYPE_LABELS, ALERT_STATUS_LABELS,
  label, formatDateTime, textOr,
} from '../lib/labels'

function severityColor(severity: string) {
  if (severity === 'RED') return 'red' as const
  if (severity === 'YELLOW') return 'amber' as const
  return 'olive' as const
}

function alertStatusColor(status: string | null) {
  if (!status) return 'gray' as const
  if (status === 'NEW') return 'red' as const
  if (status === 'ACKED') return 'blue' as const
  if (status === 'ESCALATED') return 'amber' as const
  if (status === 'CONFISCATED') return 'olive' as const
  return 'gray' as const
}

function tryFormatJson(json: string | null) {
  if (!json) return 'Không có dữ liệu'
  try {
    return JSON.stringify(JSON.parse(json), null, 2)
  } catch {
    return json
  }
}

export default function ViolationDetailPage() {
  const { eventId } = useParams()
  const nav = useNavigate()
  const { user } = useAuthStore()
  const id = Number(eventId)

  type FetchResult = { item: ViolationItem }
  const [fetchState, setFetchState] = useState<{ id: number; result: FetchResult } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState || fetchState.id !== id
  const item = fetchState?.result.item ?? null

  const [busy, setBusy] = useState(false)
  const [note, setNote] = useState('')
  const [handlingForm, setHandlingForm] = useState('Tịch thu thiết bị')

  useEffect(() => {
    if (!id) return
    let ignore = false
    violationApi.detail(id).then((data) => {
      if (!ignore) { setFetchState({ id, result: { item: data } }); setError(null) }
    }).catch((err) => {
      if (!ignore) {
        const e = err as { response?: { data?: { message?: string } } }
        setError(e.response?.data?.message || 'Không tải được chi tiết vi phạm')
        setFetchState(null)
      }
    })
    return () => { ignore = true }
  }, [id])

  const reload = () => {
    violationApi.detail(id).then((data) => setFetchState({ id, result: { item: data } })).catch(() => {})
  }

  const canHandle = !!item?.alertId && (item.alertStatus === 'NEW' || item.alertStatus === 'ESCALATED')

  const doAck = async () => {
    if (!item?.alertId) return
    setBusy(true)
    try {
      await alertApi.ack(item.alertId, note || 'Xác nhận từ trang chi tiết')
      reload()
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      alert(er.response?.data?.message || 'Lỗi xác nhận')
    } finally { setBusy(false) }
  }

  const doConfiscate = async () => {
    if (!item?.alertId) return
    setBusy(true)
    try {
      await alertApi.confiscate(item.alertId, handlingForm, note)
      reload()
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      alert(er.response?.data?.message || 'Lỗi ghi nhận thu máy')
    } finally { setBusy(false) }
  }

  if (loading) {
    return <div className="p-20 flex justify-center"><Spinner size="lg" /></div>
  }
  if (error || !item) {
    return <div className="p-10 text-red-600 bg-red-50 rounded-lg border border-red-200">{error || 'Không tìm thấy dữ liệu'}</div>
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h1 className="text-xl font-semibold">Chi tiết vi phạm #{item.eventId}</h1>
            <p className="text-olive-100 text-sm mt-1">
              Toàn bộ thông tin sự kiện, cảnh báo và xử lý. Quyền xem theo vai trò {user?.role || 'không xác định'}.
            </p>
          </div>
          <Button variant="secondary" onClick={() => nav(-1)}>
            Quay lại
          </Button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <Card title="Thông tin sự kiện" className="bg-white border border-border-subtle">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Mã sự kiện</span><span className="font-mono text-xs">{textOr(item.eventCode, 'Không có')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Hành vi</span><span className="font-medium">{label(EVENT_TYPE_LABELS, item.eventType)}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Mức độ</span><Badge color={severityColor(item.severity)}>{label(SEVERITY_LABELS, item.severity)}</Badge></div>
            <div className="flex justify-between"><span className="text-text-secondary">Tên miền</span><span className="font-mono text-xs">{textOr(item.domain, 'Không có tên miền')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Danh mục</span><span>{textOr(item.category, 'Không phân loại')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Thời điểm xảy ra</span><span>{formatDateTime(item.occurredAt)}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Thời điểm server nhận</span><span>{formatDateTime(item.receivedAt)}</span></div>
          </div>
          <div className="mt-4 pt-3 border-t border-border-subtle">
            <div className="text-sm font-medium text-text-primary mb-2">Dữ liệu chi tiết (JSON)</div>
            <pre className="text-xs bg-slate-50 border border-slate-200 rounded-lg p-3 overflow-auto max-h-48">
              {tryFormatJson(item.detailJson)}
            </pre>
          </div>
        </Card>

        <Card title="Quân nhân" className="bg-white border border-border-subtle">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Họ tên</span><span className="font-medium">{textOr(item.soldierName, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Số hiệu</span><span>{textOr(item.serviceNumber, 'Không có số hiệu')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Cấp bậc</span><span>{textOr(item.soldierRank, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Chức vụ</span><span>{textOr(item.soldierPosition, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Số điện thoại</span><span>{textOr(item.soldierPhone, 'Không có SĐT')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Đơn vị</span><span>{textOr(item.unitName, 'Chưa gán đơn vị')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Mã đơn vị</span><span>{textOr(item.unitCode, 'Không có')}</span></div>
          </div>
          {item.soldierId && (
            <div className="mt-4 pt-3 border-t border-border-subtle">
              <Button size="sm" variant="secondary" onClick={() => nav(`/soldiers/${item.soldierId}`)}>
                Mở hồ sơ quân nhân
              </Button>
            </div>
          )}
        </Card>

        <Card title="Thiết bị" className="bg-white border border-border-subtle">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Hãng</span><span>{textOr(item.deviceBrand, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Dòng máy</span><span>{textOr(item.deviceModel, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">IMEI</span><span className="font-mono text-xs">{textOr(item.imei, 'Không có')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Mã máy</span><span className="font-mono text-xs text-olive-700">{textOr(item.machineCode, 'Không có')}</span></div>
          </div>
        </Card>
      </div>

      <Card title="Cảnh báo và xử lý" className="bg-white border border-border-subtle">
        {!item.alertId ? (
          <div className="text-sm text-text-secondary py-6 text-center">Sự kiện này chưa tạo cảnh báo.</div>
        ) : (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="space-y-2 text-sm">
              <div className="flex justify-between"><span className="text-text-secondary">Mã cảnh báo</span><span>#{item.alertId}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Trạng thái</span><Badge color={alertStatusColor(item.alertStatus)}>{label(ALERT_STATUS_LABELS, item.alertStatus)}</Badge></div>
              <div className="flex justify-between"><span className="text-text-secondary">Tạo lúc</span><span>{formatDateTime(item.alertCreatedAt)}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Gán cho</span><span>{textOr(item.alertAssignedToName, 'Chưa gán')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Đã nhận lúc</span><span>{formatDateTime(item.alertAckedAt)}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Chuyển cấp cho</span><span>{textOr(item.alertEscalatedToName, 'Chưa chuyển cấp')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Thời điểm chuyển cấp</span><span>{formatDateTime(item.alertEscalatedAt)}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Xử lý xong lúc</span><span>{formatDateTime(item.alertResolvedAt)}</span></div>
            </div>
            <div className="space-y-2 text-sm">
              <div className="flex justify-between"><span className="text-text-secondary">Người ghi nhận</span><span>{textOr(item.ackOfficerName, 'Chưa có')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Thời điểm ghi nhận</span><span>{formatDateTime(item.ackedAt)}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Thời điểm thu máy</span><span>{formatDateTime(item.confiscatedAt)}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Hình thức xử lý</span><span>{textOr(item.handlingForm, 'Chưa xử lý')}</span></div>
              <div className="flex justify-between"><span className="text-text-secondary">Chặn nhầm</span><span>{item.falsePositive ? 'Có' : 'Không'}</span></div>
              <div className="pt-2">
                <div className="text-text-secondary mb-1">Ghi chú xử lý</div>
                <div className="bg-slate-50 border border-slate-200 rounded-lg p-3 text-sm whitespace-pre-wrap">
                  {textOr(item.handlingNote, 'Không có ghi chú')}
                </div>
              </div>
            </div>
          </div>
        )}

        {canHandle && (
          <div className="mt-6 pt-4 border-t border-border-subtle space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1.5">Hình thức xử lý</label>
                <input className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg focus:ring-2 focus:ring-olive-500 outline-none" value={handlingForm} onChange={(e) => setHandlingForm(e.target.value)} />
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700 mb-1.5">Ghi chú</label>
                <input className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg focus:ring-2 focus:ring-olive-500 outline-none" value={note} onChange={(e) => setNote(e.target.value)} placeholder="Nhập ghi chú xử lý" />
              </div>
            </div>
            <div className="flex flex-wrap gap-2">
              <Button loading={busy} onClick={doAck}>Xác nhận đã nhận</Button>
              <Button variant="danger" loading={busy} onClick={doConfiscate}>Ghi nhận đã thu máy</Button>
            </div>
          </div>
        )}
      </Card>
    </div>
  )
}