import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { removalApi, type RemovalItem } from '../api/removal'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { REMOVAL_STATUS_LABELS, REMOVAL_REASON_LABELS, label, formatDateTime, textOr } from '../lib/labels'

function statusColor(s: string) {
  if (s === 'APPROVED') return 'olive' as const
  if (s === 'COMPLETED') return 'blue' as const
  if (s === 'REJECTED') return 'red' as const
  return 'amber' as const
}

export default function RemovalDetailPage() {
  const { id } = useParams()
  const nav = useNavigate()
  const removalId = Number(id)

  const [fetchState, setFetchState] = useState<{ id: number; item: RemovalItem } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState || fetchState.id !== removalId
  const item = fetchState?.item ?? null

  useEffect(() => {
    if (!removalId) return
    let ignore = false
    removalApi.detail(removalId)
      .then((data) => { if (!ignore) { setFetchState({ id: removalId, item: data }); setError(null) } })
      .catch((err) => { if (!ignore) { const e = err as { response?: { data?: { message?: string } } }; setError(e.response?.data?.message || 'Không tải được chi tiết') } })
    return () => { ignore = true }
  }, [removalId])

  if (loading) return <div className="p-20 flex justify-center"><Spinner size="lg" /></div>
  if (error || !item) return <div className="p-10 text-red-600 bg-red-50 rounded-lg border border-red-200">{error || 'Không tìm thấy dữ liệu'}</div>

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h1 className="text-xl font-semibold">Chi tiết đề nghị gỡ app #{item.id}</h1>
            <p className="text-olive-100 text-sm mt-1">Toàn bộ thông tin đề nghị, phê duyệt và trạng thái thực hiện.</p>
          </div>
          <Button variant="secondary" onClick={() => nav(-1)}>Quay lại</Button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card title="Quân nhân và thiết bị" className="bg-white border border-border-subtle">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Họ tên</span><span className="font-medium">{textOr(item.soldierName, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Số hiệu</span><span>{textOr(item.serviceNumber, 'Không có số hiệu')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Đơn vị</span><span>{textOr(item.unitName, 'Chưa gán đơn vị')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Thiết bị</span><span>{textOr(item.deviceModel, 'Không rõ thiết bị')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Mã máy</span><span className="font-mono text-xs">{textOr(item.machineCode, 'Không có mã máy')}</span></div>
          </div>
        </Card>

        <Card title="Đề nghị" className="bg-white border border-border-subtle">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Lý do</span><span>{label(REMOVAL_REASON_LABELS, item.reason)}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Trạng thái</span><Badge color={statusColor(item.status)}>{label(REMOVAL_STATUS_LABELS, item.status)}</Badge></div>
            <div className="flex justify-between"><span className="text-text-secondary">Người đề nghị</span><span>{textOr(item.requestedByName, 'Không rõ')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Ngày tạo</span><span>{formatDateTime(item.createdAt)}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Ghi chú</span><span>{textOr(item.note, 'Không có ghi chú')}</span></div>
          </div>
        </Card>
      </div>

      <Card title="Phê duyệt và thực hiện" className="bg-white border border-border-subtle">
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="space-y-2 text-sm">
            <div className="flex justify-between"><span className="text-text-secondary">Người phê duyệt</span><span>{textOr(item.approvedByName, 'Chưa phê duyệt')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Thời điểm quyết định</span><span>{formatDateTime(item.decidedAt)}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Lý do từ chối</span><span>{textOr(item.rejectedReason, 'Không có')}</span></div>
          </div>
          <div className="space-y-2 text-sm">
            <div className="flex justify-between"><span className="text-text-secondary">Máy nhận lệnh lúc</span><span>{formatDateTime(item.appliedAt)}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Hoàn thành lúc</span><span>{formatDateTime(item.completedAt)}</span></div>
          </div>
        </div>
      </Card>
    </div>
  )
}