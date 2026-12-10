import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { blocklistApi, type Proposal } from '../api/blocklist'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { BLOCK_STATUS_LABELS, BLOCK_CATEGORY_LABELS, label, formatDateTime, textOr } from '../lib/labels'

function statusColor(s: string) {
  if (s === 'ACTIVE') return 'green' as const
  if (s === 'REJECTED') return 'red' as const
  return 'blue' as const
}

export default function BlocklistDetailPage() {
  const { id } = useParams()
  const nav = useNavigate()
  const proposalId = Number(id)

  const [fetchState, setFetchState] = useState<{ id: number; item: Proposal } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState || fetchState.id !== proposalId
  const item = fetchState?.item ?? null

  useEffect(() => {
    if (!proposalId) return
    let ignore = false
    blocklistApi.proposalDetail(proposalId)
      .then((data) => { if (!ignore) { setFetchState({ id: proposalId, item: data }); setError(null) } })
      .catch((err) => { if (!ignore) { const e = err as { response?: { data?: { message?: string } } }; setError(e.response?.data?.message || 'Không tải được chi tiết') } })
    return () => { ignore = true }
  }, [proposalId])

  if (loading) return <div className="p-20 flex justify-center"><Spinner size="lg" /></div>
  if (error || !item) return <div className="p-10 text-red-600 bg-red-50 rounded-lg border border-red-200">{error || 'Không tìm thấy dữ liệu'}</div>

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h1 className="text-xl font-semibold">Chi tiết đề xuất #{item.id}</h1>
            <p className="text-olive-100 text-sm mt-1">Thông tin chi tiết đề xuất tên miền vào danh sách chặn.</p>
          </div>
          <Button variant="secondary" onClick={() => nav(-1)}>Quay lại</Button>
        </div>
      </div>

      <Card title="Thông tin tên miền" className="bg-white border border-border-subtle">
        <div className="space-y-2 text-sm mt-2">
          <div className="flex justify-between"><span className="text-text-secondary">Tên miền</span><span className="font-mono font-medium">{item.domain}</span></div>
          <div className="flex justify-between"><span className="text-text-secondary">Nhóm</span><Badge>{label(BLOCK_CATEGORY_LABELS, item.category)}</Badge></div>
          <div className="flex justify-between"><span className="text-text-secondary">Trạng thái</span><Badge color={statusColor(item.status)}>{label(BLOCK_STATUS_LABELS, item.status)}</Badge></div>
          <div className="flex justify-between"><span className="text-text-secondary">Phiên bản</span><span>{item.versionAdded ? `v${item.versionAdded}` : 'Chưa được duyệt'}</span></div>
          <div className="flex justify-between"><span className="text-text-secondary">Ngày đề xuất</span><span>{formatDateTime(item.createdAt)}</span></div>
          <div className="flex justify-between"><span className="text-text-secondary">Ghi chú</span><span>{textOr(item.proposedNote, 'Không có ghi chú')}</span></div>
        </div>
      </Card>
    </div>
  )
}