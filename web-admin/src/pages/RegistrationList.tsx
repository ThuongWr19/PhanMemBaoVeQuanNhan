import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { registrationApi, type RegistrationItem } from '../api/registration'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import {
  REGISTRATION_STATUS_LABELS,
  label,
  formatDateTime,
  textOr,
} from '../lib/labels'

const FILTERS = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'ROSTER_MISMATCH', label: 'Không khớp quân số' },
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
  const nav = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const status = searchParams.get('status') || ''

  // ===== Derived Fetch State =====
  const params = useMemo(() => ({ status }), [status])
  const [fetchState, setFetchState] = useState<{
    params: typeof params
    items: RegistrationItem[]
  } | null>(null)
  const [error, setError] = useState<string | null>(null)

  const loading = !fetchState || fetchState.params !== params
  const items = loading ? [] : fetchState.items

  // Modal state
  const [rejecting, setRejecting] = useState<RegistrationItem | null>(null)
  const [reason, setReason] = useState('')
  const [actingId, setActingId] = useState<number | null>(null)

  // Load data — không gọi setState đồng bộ ở đây
  const load = useCallback(() => {
    let ignore = false
    registrationApi
      .list(params.status || undefined)
      .then((data) => {
        if (!ignore) {
          setFetchState({ params, items: data })
          setError(null)
        }
      })
      .catch((e) => {
        if (!ignore) {
          const er = e as { response?: { data?: { message?: string } } }
          setError(er.response?.data?.message || 'Không tải được dữ liệu')
        }
      })
    return () => {
      ignore = true
    }
  }, [params])

  useEffect(() => {
    return load()
  }, [load])

  const updateStatus = (v: string) => {
    const p = new URLSearchParams(searchParams)
    if (v) p.set('status', v)
    else p.delete('status')
    setSearchParams(p, { replace: true })
  }

  const onApprove = async (id: number) => {
    setActingId(id)
    setError(null)
    try {
      await registrationApi.approve(id)
      load()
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
      load()
    } catch (e) {
      const er = e as { response?: { data?: { message?: string } } }
      setError(er.response?.data?.message || 'Lỗi từ chối')
    } finally {
      setActingId(null)
    }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Duyệt đăng ký</h1>
        <p className="text-olive-100 text-sm mt-1">
          Nhấn vào một dòng để xem chi tiết hồ sơ đăng ký.
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button
            key={f.value}
            onClick={() => updateStatus(f.value)}
            className={`px-3 py-1.5 text-sm rounded-lg border transition-colors ${
              status === f.value
                ? 'bg-olive-700 text-white border-olive-700'
                : 'bg-white text-text-primary border-border-subtle hover:bg-olive-50'
            }`}
          >
            {f.label}
          </button>
        ))}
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
          <div className="py-16 text-center text-text-secondary">Không có đơn nào</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700 border-b border-olive-100">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Họ tên</th>
                  <th className="text-left px-4 py-3 font-medium">Số hiệu</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">Thiết bị</th>
                  <th className="text-left px-4 py-3 font-medium">Khớp quân số</th>
                  <th className="text-left px-4 py-3 font-medium">Trạng thái</th>
                  <th className="text-left px-4 py-3 font-medium">Ngày đăng ký</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((r) => (
                  <tr
                    key={r.id}
                    className="hover:bg-olive-50/50 cursor-pointer transition-colors"
                    onClick={() => nav(`/registrations/${r.id}`)}
                  >
                    <td className="px-4 py-3 font-medium text-text-primary">{r.soldierName}</td>
                    <td className="px-4 py-3 text-text-secondary">{r.serviceNumber}</td>
                    <td className="px-4 py-3 text-text-secondary">
                      {textOr(r.unitName, 'Chưa gán đơn vị')}
                    </td>
                    <td className="px-4 py-3 text-text-secondary">
                      {textOr(r.deviceModel, 'Không rõ thiết bị')}
                    </td>
                    <td className="px-4 py-3">
                      <Badge color={r.rosterMatch ? 'green' : 'orange'}>
                        {r.rosterMatch ? 'Khớp' : 'Không khớp'}
                      </Badge>
                    </td>
                    <td className="px-4 py-3">
                      <Badge color={statusColor(r.status)}>
                        {label(REGISTRATION_STATUS_LABELS, r.status)}
                      </Badge>
                    </td>
                    <td className="px-4 py-3 text-text-secondary text-xs">
                      {formatDateTime(r.createdAt)}
                    </td>
                    <td className="px-4 py-3 text-right" onClick={(e) => e.stopPropagation()}>
                      {r.status === 'PENDING' || r.status === 'ROSTER_MISMATCH' ? (
                        <div className="inline-flex gap-1.5">
                          <Button
                            size="sm"
                            onClick={() => onApprove(r.id)}
                            loading={actingId === r.id}
                          >
                            Duyệt
                          </Button>
                          <Button
                            size="sm"
                            variant="danger"
                            onClick={() => setRejecting(r)}
                          >
                            Từ chối
                          </Button>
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

      {/* Reject Modal */}
      {rejecting && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
          <div
            className="absolute inset-0 bg-slate-900/50"
            onClick={() => {
              setRejecting(null)
              setReason('')
            }}
          />
          <div className="relative bg-white rounded-xl shadow-xl w-full max-w-md p-5">
            <h3 className="text-base font-semibold text-slate-900 mb-4">
              Từ chối: {rejecting.soldierName}
            </h3>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Lý do</label>
            <textarea
              rows={3}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-olive-500"
              placeholder="Nhập lý do từ chối"
            />
            <div className="flex justify-end gap-2 mt-4">
              <Button
                variant="secondary"
                onClick={() => {
                  setRejecting(null)
                  setReason('')
                }}
              >
                Hủy
              </Button>
              <Button
                variant="danger"
                onClick={onReject}
                loading={actingId === rejecting.id}
              >
                Từ chối
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}