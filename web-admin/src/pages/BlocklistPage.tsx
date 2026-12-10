import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { blocklistApi, type Proposal } from '../api/blocklist'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Input from '../components/ui/Input'
import Spinner from '../components/ui/Spinner'
import { BLOCK_STATUS_LABELS, BLOCK_CATEGORY_LABELS, label, formatDateTime } from '../lib/labels'

const CATEGORIES = [
  { value: 'GAMBLING', label: 'Cờ bạc' },
  { value: 'BETTING', label: 'Cá độ' },
  { value: 'SCAM', label: 'Lừa đảo' },
  { value: 'DRUG', label: 'Ma túy' },
]

const FILTERS = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'ACTIVE', label: 'Đang chặn' },
  { value: 'REJECTED', label: 'Từ chối' },
]

function statusColor(s: string) {
  if (s === 'ACTIVE') return 'green' as const
  if (s === 'REJECTED') return 'red' as const
  return 'blue' as const
}

export default function BlocklistPage() {
  const nav = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const status = searchParams.get('status') || ''

  // ===== Derived Fetch State =====
  const params = useMemo(() => ({ status }), [status])
  const [fetchState, setFetchState] = useState<{ params: typeof params; items: Proposal[] } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = !fetchState || fetchState.params !== params
  const items = loading ? [] : fetchState.items

  const [actingId, setActingId] = useState<number | null>(null)
  const [domain, setDomain] = useState('')
  const [category, setCategory] = useState(CATEGORIES[0].value)
  const [note, setNote] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [successMsg, setSuccessMsg] = useState<string | null>(null)

  const load = useCallback(() => {
    let ignore = false
    blocklistApi.proposals(params.status || undefined)
      .then((data) => { if (!ignore) { setFetchState({ params, items: data }); setError(null) } })
      .catch((e) => { if (!ignore) { const er = e as { response?: { data?: { message?: string } } }; setError(er.response?.data?.message || 'Không tải được dữ liệu') } })
    return () => { ignore = true }
  }, [params])

  useEffect(() => { return load() }, [load])

  const updateStatus = (v: string) => {
    const p = new URLSearchParams(searchParams)
    if (v) p.set('status', v); else p.delete('status')
    setSearchParams(p, { replace: true })
  }

  const onPropose = async (e: FormEvent) => {
    e.preventDefault()
    setError(null); setSuccessMsg(null); setSubmitting(true)
    try {
      const created = await blocklistApi.propose(domain.trim(), category, note.trim())
      setSuccessMsg(`Đã đề xuất: ${created.domain}`); setDomain(''); setNote('')
      load()
    } catch (e2) {
      const er = e2 as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Lỗi đề xuất')
    } finally { setSubmitting(false) }
  }

  const onApprove = async (id: number) => {
    setActingId(id); setError(null)
    try { await blocklistApi.approve(id); load() }
    catch (e) { const er = e as { response?: { data?: { message?: string } } }; setError(er.response?.data?.message || 'Lỗi duyệt') }
    finally { setActingId(null) }
  }

  const onReject = async (id: number) => {
    setActingId(id); setError(null)
    try { await blocklistApi.reject(id); load() }
    catch (e) { const er = e as { response?: { data?: { message?: string } } }; setError(er.response?.data?.message || 'Lỗi từ chối') }
    finally { setActingId(null) }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Danh sách chặn</h1>
        <p className="text-olive-100 text-sm mt-1">Nhấn vào một dòng để xem chi tiết đề xuất tên miền.</p>
      </div>

      <Card title="Đề xuất tên miền mới">
        <form onSubmit={onPropose} className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 items-end">
          <Input label="Tên miền" value={domain} onChange={(e) => setDomain(e.target.value)} placeholder="vidu.com" required />
          <div className="w-full">
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Nhóm</label>
            <select value={category} onChange={(e) => setCategory(e.target.value)} className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white">
              {CATEGORIES.map((c) => <option key={c.value} value={c.value}>{c.label}</option>)}
            </select>
          </div>
          <Input label="Ghi chú" value={note} onChange={(e) => setNote(e.target.value)} placeholder="Không bắt buộc" />
          <Button type="submit" loading={submitting} className="w-full sm:w-auto">Đề xuất</Button>
        </form>
        {successMsg && <div className="mt-3 p-3 bg-olive-50 border border-olive-200 rounded-lg text-sm text-olive-700">{successMsg}</div>}
      </Card>

      {error && <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">{error}</div>}

      <div className="flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button key={f.value} onClick={() => updateStatus(f.value)}
            className={`px-3 py-1.5 text-sm rounded-lg border transition-colors ${status === f.value ? 'bg-olive-700 text-white border-olive-700' : 'bg-white text-text-primary border-border-subtle hover:bg-olive-50'}`}>
            {f.label}
          </button>
        ))}
      </div>

      <Card className="overflow-hidden">
        {loading ? (
          <div className="py-16 flex justify-center"><Spinner size="lg" /></div>
        ) : items.length === 0 ? (
          <div className="py-16 text-center text-text-secondary">Không có mục nào</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700 border-b border-olive-100">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Tên miền</th>
                  <th className="text-left px-4 py-3 font-medium">Nhóm</th>
                  <th className="text-left px-4 py-3 font-medium">Trạng thái</th>
                  <th className="text-left px-4 py-3 font-medium">Phiên bản</th>
                  <th className="text-left px-4 py-3 font-medium">Ngày đề xuất</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((p) => (
                  <tr key={p.id} className="hover:bg-olive-50/50 cursor-pointer transition-colors" onClick={() => nav(`/blocklist/${p.id}`)}>
                    <td className="px-4 py-3 font-mono font-medium text-text-primary">{p.domain}</td>
                    <td className="px-4 py-3"><Badge>{label(BLOCK_CATEGORY_LABELS, p.category)}</Badge></td>
                    <td className="px-4 py-3"><Badge color={statusColor(p.status)}>{label(BLOCK_STATUS_LABELS, p.status)}</Badge></td>
                    <td className="px-4 py-3 text-text-secondary">{p.versionAdded ? `v${p.versionAdded}` : 'Chưa duyệt'}</td>
                    <td className="px-4 py-3 text-text-secondary text-xs">{formatDateTime(p.createdAt)}</td>
                    <td className="px-4 py-3 text-right" onClick={(e) => e.stopPropagation()}>
                      {p.status === 'PENDING' ? (
                        <div className="inline-flex gap-1.5">
                          <Button size="sm" onClick={() => onApprove(p.id)} loading={actingId === p.id}>Duyệt</Button>
                          <Button size="sm" variant="danger" onClick={() => onReject(p.id)}>Từ chối</Button>
                        </div>
                      ) : (
                        <span className="text-text-secondary text-xs">Đã xử lý</span>
                      )}
                    </td>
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