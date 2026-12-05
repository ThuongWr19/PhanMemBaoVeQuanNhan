import { useEffect, useState } from 'react'
import { registrationApi, type RegistrationItem } from '../api/registration'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Modal from '../components/ui/Modal'
import Spinner from '../components/ui/Spinner'

const FILTERS = [
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'ROSTER_MISMATCH', label: 'Không khớp QS' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'REJECTED', label: 'Từ chối' },
]

function statusColor(s: string) {
  if (s === 'APPROVED') return 'green' as const
  if (s === 'REJECTED') return 'red' as const
  if (s === 'ROSTER_MISMATCH') return 'orange' as const
  return 'blue' as const
}

export default function RegistrationList() {
  const [items, setItems] = useState<RegistrationItem[]>([])
  const [status, setStatus] = useState('PENDING')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [rejecting, setRejecting] = useState<RegistrationItem | null>(null)
  const [reason, setReason] = useState('')
  const [actingId, setActingId] = useState<number | null>(null)

  const load = async (s: string) => {
    setLoading(true)
    setError(null)
    try {
      setItems(await registrationApi.list(s))
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Không tải được dữ liệu')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load(status)
  }, [status])

  const onApprove = async (id: number) => {
    setActingId(id)
    setError(null)
    try {
      await registrationApi.approve(id)
      await load(status)
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Lỗi duyệt')
    } finally {
      setActingId(null)
    }
  }

  const onReject = async () => {
    if (!rejecting) return
    setActingId(rejecting.id)
    setError(null)
    try {
      await registrationApi.reject(rejecting.id, reason)
      setRejecting(null)
      setReason('')
      await load(status)
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Lỗi từ chối')
    } finally {
      setActingId(null)
    }
  }

  const ActionButtons = ({ r }: { r: RegistrationItem }) =>
    r.status === 'APPROVED' || r.status === 'REJECTED' ? (
      <span className="text-slate-400 text-xs">—</span>
    ) : (
      <div className="inline-flex gap-1.5">
        <Button size="sm" onClick={() => onApprove(r.id)} loading={actingId === r.id}>
          Duyệt
        </Button>
        <Button size="sm" variant="danger" onClick={() => setRejecting(r)}>
          Từ chối
        </Button>
      </div>
    )

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold text-slate-900 mb-3">Duyệt đăng ký</h1>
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
      </div>

      {error && (
        <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
          {error}
        </div>
      )}

      <Card className="overflow-hidden">
        {loading ? (
          <div className="py-16 flex justify-center">
            <Spinner size="lg" />
          </div>
        ) : items.length === 0 ? (
          <div className="py-16 text-center text-slate-500">Không có đơn nào</div>
        ) : (
          <>
            {/* Desktop table */}
            <div className="hidden md:block overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="bg-slate-50 border-b border-slate-200 text-slate-600">
                  <tr>
                    <th className="text-left px-4 py-2 font-medium">ID</th>
                    <th className="text-left px-4 py-2 font-medium">Họ tên</th>
                    <th className="text-left px-4 py-2 font-medium">Số hiệu</th>
                    <th className="text-left px-4 py-2 font-medium">Đơn vị</th>
                    <th className="text-left px-4 py-2 font-medium">Máy</th>
                    <th className="text-left px-4 py-2 font-medium">Trạng thái</th>
                    <th className="text-right px-4 py-2 font-medium">Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {items.map((r) => (
                    <tr key={r.id} className="border-b border-slate-100 last:border-0 hover:bg-slate-50/50">
                      <td className="px-4 py-2.5 text-slate-500">#{r.id}</td>
                      <td className="px-4 py-2.5 font-medium text-slate-900">{r.soldierName}</td>
                      <td className="px-4 py-2.5 text-slate-600">{r.serviceNumber}</td>
                      <td className="px-4 py-2.5 text-slate-600">{r.unitName}</td>
                      <td className="px-4 py-2.5 text-slate-600">{r.deviceModel}</td>
                      <td className="px-4 py-2.5">
                        <div className="flex gap-1 flex-wrap">
                          <Badge color={statusColor(r.status)}>{r.status}</Badge>
                          {!r.rosterMatch && <Badge color="orange">Không khớp</Badge>}
                        </div>
                      </td>
                      <td className="px-4 py-2.5 text-right">
                        <ActionButtons r={r} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Mobile cards */}
            <div className="md:hidden divide-y divide-slate-100">
              {items.map((r) => (
                <div key={r.id} className="p-4 space-y-2">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="font-medium text-slate-900">{r.soldierName}</div>
                      <div className="text-xs text-slate-500">
                        #{r.id} · {r.serviceNumber}
                      </div>
                    </div>
                    <Badge color={statusColor(r.status)}>{r.status}</Badge>
                  </div>
                  <div className="text-sm text-slate-600">
                    {r.unitName} · {r.deviceModel}
                  </div>
                  {!r.rosterMatch && <Badge color="orange">Không khớp quân số</Badge>}
                  {r.status !== 'APPROVED' && r.status !== 'REJECTED' && (
                    <div className="pt-2">
                      <ActionButtons r={r} />
                    </div>
                  )}
                </div>
              ))}
            </div>
          </>
        )}
      </Card>

      <Modal
        open={!!rejecting}
        title={`Từ chối: ${rejecting?.soldierName ?? ''}`}
        onClose={() => {
          setRejecting(null)
          setReason('')
        }}
        footer={
          <>
            <Button
              variant="secondary"
              onClick={() => {
                setRejecting(null)
                setReason('')
              }}
            >
              Hủy
            </Button>
            <Button variant="danger" onClick={onReject} loading={actingId === rejecting?.id}>
              Từ chối
            </Button>
          </>
        }
      >
        <label className="block text-sm font-medium text-slate-700 mb-1.5">Lý do</label>
        <textarea
          rows={3}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-emerald-500 focus:border-emerald-500"
          placeholder="Nhập lý do từ chối"
        />
      </Modal>
    </div>
  )
}