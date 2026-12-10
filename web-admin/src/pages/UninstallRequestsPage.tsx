import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { removalApi, REMOVAL_REASONS, type RemovalItem } from '../api/removal'
import { useAuthStore } from '../store/authStore'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Input from '../components/ui/Input'
import Modal from '../components/ui/Modal'
import Spinner from '../components/ui/Spinner'
import { REMOVAL_STATUS_LABELS, REMOVAL_REASON_LABELS, label, formatDateTime, textOr } from '../lib/labels'

function statusColor(s: string) {
  if (s === 'APPROVED') return 'olive' as const
  if (s === 'COMPLETED') return 'blue' as const
  if (s === 'REJECTED') return 'red' as const
  return 'amber' as const
}

const STATUS_TABS = [
  { value: '', label: 'Tất cả' },
  { value: 'PENDING', label: 'Chờ duyệt' },
  { value: 'APPROVED', label: 'Đã duyệt' },
  { value: 'COMPLETED', label: 'Hoàn thành' },
  { value: 'REJECTED', label: 'Từ chối' },
]

export default function UninstallRequestsPage() {
  const nav = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const user = useAuthStore((s) => s.user)
  const canApprove = user?.role === 'CB2' || user?.role === 'QT'

  const status = searchParams.get('status') || ''
  const [machineCode, setMachineCode] = useState('')
  const [reason, setReason] = useState(REMOVAL_REASONS[0].value)
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [msg, setMsg] = useState<string | null>(null)
  const [rejecting, setRejecting] = useState<RemovalItem | null>(null)
  const [rejectReason, setRejectReason] = useState('')
  const [reloadKey, setReloadKey] = useState(0)

  const params = useMemo(() => ({ status, reloadKey }), [status, reloadKey])
  const [fetchState, setFetchState] = useState<{ params: typeof params; items: RemovalItem[] } | null>(null)
  const loading = !fetchState || fetchState.params !== params
  const items = loading ? [] : fetchState.items

  const updateStatus = (v: string) => {
    const p = new URLSearchParams(searchParams)
    if (v) p.set('status', v)
    else p.delete('status')
    setSearchParams(p, { replace: true })
  }

  const load = useCallback(() => {
    let ignore = false
    removalApi.list(params.status || undefined).then((data) => {
      if (!ignore) { setFetchState({ params, items: data }); setError(null) }
    }).catch((e) => {
      if (!ignore) { const err = e as { response?: { data?: { message?: string } } }; setError(err.response?.data?.message || 'Không tải được danh sách') }
    })
    return () => { ignore = true }
  }, [params])

  useEffect(() => { load() }, [load])

  const onCreate = async () => {
    if (!machineCode.trim()) return
    setBusy(true); setError(null); setMsg(null)
    try {
      await removalApi.create(machineCode.trim(), reason, note.trim())
      setMachineCode(''); setNote('')
      setMsg('Đã gửi đề nghị gỡ app, chờ cấp trên phê duyệt.')
      setReloadKey((k) => k + 1)
    } catch (e) {
      const err = e as { response?: { data?: { message?: string } } }
      setError(err.response?.data?.message || 'Không tạo được đề nghị')
    } finally { setBusy(false) }
  }

  const act = async (fn: () => Promise<unknown>, ok: string) => {
    setBusy(true); setError(null); setMsg(null)
    try { await fn(); setMsg(ok); setReloadKey((k) => k + 1) }
    catch (e) { const err = e as { response?: { data?: { message?: string } } }; setError(err.response?.data?.message || 'Thao tác thất bại') }
    finally { setBusy(false) }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Đề nghị và phê duyệt gỡ app</h1>
        <p className="text-olive-100 text-sm mt-1">Nhấn vào một dòng để xem chi tiết đề nghị gỡ app.</p>
      </div>

      <Card title="Lập đề nghị gỡ app">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
          <Input label="Mã máy (QR trên máy quân nhân)" value={machineCode} onChange={(e) => setMachineCode(e.target.value)} />
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Lý do</label>
            <select value={reason} onChange={(e) => setReason(e.target.value)} className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white">
              {REMOVAL_REASONS.map((r) => <option key={r.value} value={r.value}>{r.label}</option>)}
            </select>
          </div>
          <Input label="Ghi chú" value={note} onChange={(e) => setNote(e.target.value)} />
          <Button onClick={onCreate} loading={busy} disabled={!machineCode.trim()}>Gửi đề nghị</Button>
        </div>
        {msg && <div className="mt-3 p-3 bg-olive-50 border border-olive-100 rounded-lg text-sm text-olive-700">{msg}</div>}
        {error && <div className="mt-3 p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">{error}</div>}
      </Card>

      <div className="flex flex-wrap gap-2">
        {STATUS_TABS.map((s) => (
          <button
            key={s.value}
            onClick={() => updateStatus(s.value)}
            className={`px-3 py-1.5 text-sm rounded-lg border ${
              status === s.value
                ? 'bg-olive-700 text-white border-olive-700'
                : 'bg-white text-text-primary border-border-subtle'
            }`}
          >
            {s.label}
          </button>
        ))}
      </div>

      <Card className="overflow-hidden">
        {loading ? (
          <div className="p-10 flex justify-center"><Spinner size="lg" /></div>
        ) : items.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">Chưa có đề nghị nào</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Quân nhân</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">Thiết bị</th>
                  <th className="text-left px-4 py-3 font-medium">Lý do</th>
                  <th className="text-left px-4 py-3 font-medium">Trạng thái</th>
                  <th className="text-left px-4 py-3 font-medium">Ngày tạo</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((it) => (
                  <tr
                    key={it.id}
                    className="hover:bg-olive-50/50 cursor-pointer transition-colors"
                    onClick={() => nav(`/uninstall/${it.id}`)}
                  >
                    <td className="px-4 py-3">
                      <div className="font-medium">{textOr(it.soldierName, 'Không rõ')}</div>
                      <div className="text-xs text-text-secondary">{textOr(it.serviceNumber, 'Không có số hiệu')}</div>
                    </td>
                    <td className="px-4 py-3">{textOr(it.unitName, 'Chưa gán đơn vị')}</td>
                    <td className="px-4 py-3">
                      <div>{textOr(it.deviceModel, 'Không rõ thiết bị')}</div>
                      <div className="font-mono text-xs text-text-secondary">{textOr(it.machineCode, 'Không có mã máy')}</div>
                    </td>
                    <td className="px-4 py-3">{label(REMOVAL_REASON_LABELS, it.reason)}</td>
                    <td className="px-4 py-3">
                      <Badge color={statusColor(it.status)}>{label(REMOVAL_STATUS_LABELS, it.status)}</Badge>
                      {it.appliedAt && <div className="text-xs text-olive-700 mt-1">Máy đã nhận lệnh</div>}
                    </td>
                    <td className="px-4 py-3 text-text-secondary text-xs">{formatDateTime(it.createdAt)}</td>
                    <td className="px-4 py-3 text-right" onClick={(e) => e.stopPropagation()}>
                      <div className="inline-flex gap-2">
                        {canApprove && it.status === 'PENDING' && (
                          <>
                            <Button size="sm" onClick={() => act(() => removalApi.approve(it.id), 'Đã phê duyệt gỡ app')}>Duyệt</Button>
                            <Button size="sm" variant="danger" onClick={() => setRejecting(it)}>Từ chối</Button>
                          </>
                        )}
                        {it.status === 'APPROVED' && (
                          <Button size="sm" variant="secondary" onClick={() => act(() => removalApi.complete(it.id), 'Đã ghi nhận gỡ hợp lệ')}>Ghi nhận đã gỡ</Button>
                        )}
                        {it.status !== 'PENDING' && it.status !== 'APPROVED' && (
                          <span className="text-text-secondary text-xs">Đã xử lý</span>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <Modal
        open={!!rejecting}
        title={`Từ chối đề nghị #${rejecting?.id ?? ''}`}
        onClose={() => { setRejecting(null); setRejectReason('') }}
        footer={
          <>
            <Button variant="secondary" onClick={() => { setRejecting(null); setRejectReason('') }}>Hủy</Button>
            <Button variant="danger" loading={busy} onClick={async () => {
              if (!rejecting) return
              await act(() => removalApi.reject(rejecting.id, rejectReason), 'Đã từ chối đề nghị')
              setRejecting(null); setRejectReason('')
            }}>Từ chối</Button>
          </>
        }
      >
        <Input label="Lý do từ chối" value={rejectReason} onChange={(e) => setRejectReason(e.target.value)} />
      </Modal>
    </div>
  )
}