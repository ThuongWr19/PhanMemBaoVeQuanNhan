import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { registrationApi, type RegistrationItem } from '../api/registration'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { REGISTRATION_STATUS_LABELS, label, formatDateTime, textOr } from '../lib/labels'

function statusColor(s: string) {
  if (s === 'APPROVED') return 'green' as const
  if (s === 'REJECTED') return 'red' as const
  if (s === 'ROSTER_MISMATCH') return 'orange' as const
  return 'blue' as const
}

export default function RegistrationDetailPage() {
  const { id } = useParams()
  const nav = useNavigate()
  const regId = Number(id)

  // ===== Derived Fetch State =====
  const [fetchState, setFetchState] = useState<{ id: number; item: RegistrationItem } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState || fetchState.id !== regId
  const item = fetchState?.item ?? null

  useEffect(() => {
    if (!regId) return
    let ignore = false
    registrationApi.detail(regId)
      .then((data) => { if (!ignore) { setFetchState({ id: regId, item: data }); setError(null) } })
      .catch((err) => { if (!ignore) { const e = err as { response?: { data?: { message?: string } } }; setError(e.response?.data?.message || 'Không tải được chi tiết') } })
    return () => { ignore = true }
  }, [regId])

  if (loading) return <div className="p-20 flex justify-center"><Spinner size="lg" /></div>
  if (error || !item) return <div className="p-10 text-red-600 bg-red-50 rounded-lg border border-red-200">{error || 'Không tìm thấy dữ liệu'}</div>

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h1 className="text-xl font-semibold">Chi tiết đăng ký #{item.id}</h1>
            <p className="text-olive-100 text-sm mt-1">Thông tin hồ sơ đăng ký của quân nhân.</p>
          </div>
          <Button variant="secondary" onClick={() => nav(-1)}>Quay lại</Button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card title="Thông tin quân nhân" className="bg-white border border-border-subtle">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Họ tên</span><span className="font-medium">{item.soldierName}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Số hiệu</span><span>{item.serviceNumber}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Đơn vị</span><span>{textOr(item.unitName, 'Chưa gán đơn vị')}</span></div>
          </div>
        </Card>

        <Card title="Thông tin thiết bị" className="bg-white border border-border-subtle">
          <div className="space-y-2 text-sm mt-2">
            <div className="flex justify-between"><span className="text-text-secondary">Thiết bị</span><span>{textOr(item.deviceModel, 'Không rõ thiết bị')}</span></div>
            <div className="flex justify-between"><span className="text-text-secondary">Khớp quân số</span>
              <Badge color={item.rosterMatch ? 'green' : 'orange'}>{item.rosterMatch ? 'Khớp' : 'Không khớp'}</Badge>
            </div>
          </div>
        </Card>
      </div>

      <Card title="Trạng thái duyệt" className="bg-white border border-border-subtle">
        <div className="space-y-2 text-sm mt-2">
          <div className="flex justify-between"><span className="text-text-secondary">Trạng thái</span>
            <Badge color={statusColor(item.status)}>{label(REGISTRATION_STATUS_LABELS, item.status)}</Badge>
          </div>
          <div className="flex justify-between"><span className="text-text-secondary">Ngày đăng ký</span><span>{formatDateTime(item.createdAt)}</span></div>
        </div>
        {item.photoUrl && (
          <div className="mt-4 pt-3 border-t border-border-subtle">
            <div className="text-sm font-medium text-text-primary mb-2">Ảnh chân dung</div>
            <img src={item.photoUrl} alt="Ảnh chân dung" className="max-w-xs rounded-lg border border-border-subtle" />
          </div>
        )}
      </Card>
    </div>
  )
}