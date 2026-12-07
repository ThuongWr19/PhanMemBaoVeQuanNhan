import { useEffect, useState, type FormEvent } from 'react'
import { blocklistApi, type Proposal } from '../api/blocklist'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Input from '../components/ui/Input'
import Spinner from '../components/ui/Spinner'

const CATEGORIES = ['GAMBLING', 'BETTING', 'SCAM', 'DRUG']
const FILTERS = [
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'ACTIVE', label: 'Đã duyệt' },
  { value: 'REJECTED', label: 'Từ chối' },
]

function statusColor(s: string) {
  if (s === 'ACTIVE') return 'green' as const
  if (s === 'REJECTED') return 'red' as const
  return 'blue' as const
}

export default function BlocklistPage() {
  const [items, setItems] = useState<Proposal[]>([])
  const [status, setStatus] = useState('PENDING')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [actingId, setActingId] = useState<number | null>(null)

  const [domain, setDomain] = useState('')
  const [category, setCategory] = useState(CATEGORIES[0])
  const [note, setNote] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [successMsg, setSuccessMsg] = useState<string | null>(null)

  const load = async (s: string) => {
    setLoading(true)
    setError(null)
    try {
      setItems(await blocklistApi.proposals(s))
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Không tải được dữ liệu')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    load(status)
  }, [status])

  const onPropose = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    setSuccessMsg(null)
    setSubmitting(true)
    try {
      const created = await blocklistApi.propose(domain.trim(), category, note.trim())
      setSuccessMsg(`Đã đề xuất: ${created.domain}`)
      setDomain('')
      setNote('')
      if (status === 'PENDING') await load('PENDING')
    } catch (e2) {
      const er = e2 as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Lỗi đề xuất')
    } finally {
      setSubmitting(false)
    }
  }

  const onApprove = async (id: number) => {
    setActingId(id)
    setError(null)
    try {
      await blocklistApi.approve(id)
      await load(status)
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Lỗi duyệt')
    } finally {
      setActingId(null)
    }
  }

  const onReject = async (id: number) => {
    setActingId(id)
    setError(null)
    try {
      await blocklistApi.reject(id)
      await load(status)
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Lỗi từ chối')
    } finally {
      setActingId(null)
    }
  }

  const ActionButtons = ({ p }: { p: Proposal }) =>
    p.status !== 'PENDING' ? (
      <span className="text-slate-400 text-xs">—</span>
    ) : (
      <div className="inline-flex gap-1.5">
        <Button size="sm" onClick={() => onApprove(p.id)} loading={actingId === p.id}>
          Duyệt
        </Button>
        <Button size="sm" variant="danger" onClick={() => onReject(p.id)}>
          Từ chối
        </Button>
      </div>
    )

  return (
    <div className="space-y-4">
      <h1 className="text-xl font-semibold text-slate-900">Duyệt blocklist</h1>

      <Card title="Đề xuất domain mới">
        <form onSubmit={onPropose} className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 items-end">
          <Input
            label="Domain"
            value={domain}
            onChange={(e) => setDomain(e.target.value)}
            placeholder="vidu.com"
            required
          />
          <div className="w-full">
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Nhóm</label>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-emerald-500 focus:border-emerald-500"
            >
              {CATEGORIES.map((c) => (
                <option key={c} value={c}>
                  {c}
                </option>
              ))}
            </select>
          </div>
          <Input
            label="Ghi chú"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Không bắt buộc"
          />
          <Button type="submit" loading={submitting} className="w-full sm:w-auto">
            Đề xuất
          </Button>
        </form>
        {successMsg && (
          <div className="mt-3 p-3 bg-emerald-50 border border-emerald-200 rounded-lg text-sm text-emerald-700">
            {successMsg}
          </div>
        )}
      </Card>

      {error && (
        <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button
            key={f.value}
            onClick={() => setStatus(f.value)}
            className={`px-3 py-1.5 text-sm rounded-lg border transition-colors ${
              status === f.value
                ? 'bg-emerald-600 text-white border-emerald-600'
                : 'bg-white text-slate-700 border-slate-300 hover:bg-slate-50'
            }`}
          >
            {f.label}
          </button>
        ))}
      </div>

      <Card className="overflow-hidden">
        {loading ? (
          <div className="py-16 flex justify-center">
            <Spinner size="lg" />
          </div>
        ) : items.length === 0 ? (
          <div className="py-16 text-center text-slate-500">Không có mục nào</div>
        ) : (
          <>
            <div className="hidden md:block overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="bg-slate-50 border-b border-slate-200 text-slate-600">
                  <tr>
                    <th className="text-left px-4 py-2 font-medium">ID</th>
                    <th className="text-left px-4 py-2 font-medium">Domain</th>
                    <th className="text-left px-4 py-2 font-medium">Nhóm</th>
                    <th className="text-left px-4 py-2 font-medium">Trạng thái</th>
                    <th className="text-left px-4 py-2 font-medium">Version</th>
                    <th className="text-right px-4 py-2 font-medium">Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {items.map((p) => (
                    <tr key={p.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50/50">
                      <td className="px-4 py-2.5 text-slate-500">#{p.id}</td>
                      <td className="px-4 py-2.5 font-mono font-medium text-slate-900">{p.domain}</td>
                      <td className="px-4 py-2.5">
                        <Badge>{p.category}</Badge>
                      </td>
                      <td className="px-4 py-2.5">
                        <Badge color={statusColor(p.status)}>{p.status}</Badge>
                      </td>
                      <td className="px-4 py-2.5 text-slate-600">{p.versionAdded ?? '—'}</td>
                      <td className="px-4 py-2.5 text-right">
                        <ActionButtons p={p} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="md:hidden divide-y divide-slate-100">
              {items.map((p) => (
                <div key={p.id} className="p-4 space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="font-mono font-medium text-slate-900 break-all">{p.domain}</div>
                      <div className="text-xs text-slate-500">
                        #{p.id} · {p.category}
                      </div>
                    </div>
                    <Badge color={statusColor(p.status)}>{p.status}</Badge>
                  </div>
                  <div className="text-xs text-slate-500">Version: {p.versionAdded ?? '—'}</div>
                  {p.status === 'PENDING' && (
                    <div className="pt-1">
                      <ActionButtons p={p} />
                    </div>
                  )}
                </div>
              ))}
            </div>
          </>
        )}
      </Card>
    </div>
  )
}