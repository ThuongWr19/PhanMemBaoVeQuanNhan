import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { scheduleApi, type ScheduleWindow } from '../api/shedule'
import { unitsApi, type UnitItem } from '../api/unit'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { formatDateTime, textOr } from '../lib/labels'

const KIND_LABELS: Record<string, string> = {
  REGULAR: 'Khung mặc định',
  EXTRA: 'Mở thêm',
  SUSPENSION: 'Hủy khung',
}

function kindColor(kind: string) {
  if (kind === 'SUSPENSION') return 'red' as const
  if (kind === 'EXTRA') return 'amber' as const
  return 'olive' as const
}

// function toLocalInput(iso: string | null): string {
//   if (!iso) return ''
//   const d = new Date(iso)
//   const pad = (n: number) => String(n).padStart(2, '0')
//   return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
// }

export default function SchedulePage() {
  const [units, setUnits] = useState<UnitItem[]>([])
  const [unitFilter, setUnitFilter] = useState('')

  const [formUnit, setFormUnit] = useState('')
  const [kind, setKind] = useState<'EXTRA' | 'SUSPENSION'>('EXTRA')
  const [startAt, setStartAt] = useState('')
  const [endAt, setEndAt] = useState('')
  const [reason, setReason] = useState('')

  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [msg, setMsg] = useState<string | null>(null)
  const [reloadKey, setReloadKey] = useState(0)

  const params = useMemo(() => ({ unitFilter, reloadKey }), [unitFilter, reloadKey])
  const [fetchState, setFetchState] = useState<{ params: typeof params; items: ScheduleWindow[] } | null>(null)
  const loading = !fetchState || fetchState.params !== params
  const items = loading ? [] : fetchState.items

  useEffect(() => {
    unitsApi.list().then(setUnits).catch(() => setUnits([]))
  }, [])

  const load = useCallback(() => {
    let ignore = false
    scheduleApi
      .list(params.unitFilter ? Number(params.unitFilter) : undefined)
      .then((data) => {
        if (!ignore) {
          setFetchState({ params, items: data })
          setError(null)
        }
      })
      .catch((e) => {
        if (!ignore) {
          const er = e as { response?: { data?: { message?: string } } }
          setError(er.response?.data?.message || 'Không tải được lịch khung')
        }
      })
    return () => {
      ignore = true
    }
  }, [params])

  useEffect(() => {
    return load()
  }, [load])

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!startAt || !endAt) {
      setError('Chưa chọn đủ thời gian bắt đầu và kết thúc')
      return
    }
    setBusy(true)
    setError(null)
    setMsg(null)
    try {
      await scheduleApi.createException({
        unitId: formUnit ? Number(formUnit) : null,
        kind,
        startAt: new Date(startAt).toISOString(),
        endAt: new Date(endAt).toISOString(),
        reason: reason.trim(),
      })
      setMsg('Đã tạo ngoại lệ. Máy trong đơn vị sẽ đồng bộ ở lần kết nối kế tiếp.')
      setStartAt('')
      setEndAt('')
      setReason('')
      setReloadKey((k) => k + 1)
    } catch (er) {
      const e2 = er as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Không tạo được ngoại lệ')
    } finally {
      setBusy(false)
    }
  }

  const onDeactivate = async (id: number) => {
    setBusy(true)
    setError(null)
    setMsg(null)
    try {
      await scheduleApi.deactivate(id)
      setMsg('Đã vô hiệu hóa khung.')
      setReloadKey((k) => k + 1)
    } catch (er) {
      const e2 = er as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Không vô hiệu hóa được')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Lịch khung cuối tuần</h1>
        <p className="text-olive-100 text-sm mt-1">
          Khung mặc định do hệ thống tự sinh. CB2/QT mở thêm hoặc hủy khung theo nhiệm vụ đơn vị.
        </p>
      </div>

      <Card title="Tạo ngoại lệ">
        <form onSubmit={onSubmit} className="grid grid-cols-1 md:grid-cols-5 gap-3 items-end">
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Đơn vị</label>
            <select
              value={formUnit}
              onChange={(e) => setFormUnit(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            >
              <option value="">Toàn hệ thống (chỉ QT)</option>
              {units.map((u) => (
                <option key={u.id} value={u.id}>
                  {u.name} ({u.code})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Loại</label>
            <select
              value={kind}
              onChange={(e) => setKind(e.target.value as 'EXTRA' | 'SUSPENSION')}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            >
              <option value="EXTRA">Mở thêm khung</option>
              <option value="SUSPENSION">Hủy khung</option>
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Bắt đầu</label>
            <input
              type="datetime-local"
              value={startAt}
              onChange={(e) => setStartAt(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Kết thúc</label>
            <input
              type="datetime-local"
              value={endAt}
              onChange={(e) => setEndAt(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            />
          </div>
          <Button type="submit" loading={busy}>
            Tạo ngoại lệ
          </Button>
          <div className="md:col-span-5">
            <input
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Lý do (vd: trực lễ 30/4, hành quân cuối tuần...)"
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            />
          </div>
        </form>
        {msg && (
          <div className="mt-3 p-3 bg-olive-50 border border-olive-100 rounded-lg text-sm text-olive-700">{msg}</div>
        )}
        {error && (
          <div className="mt-3 p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">{error}</div>
        )}
      </Card>

      <Card className="p-3 bg-white border border-border-subtle">
        <div className="flex items-center gap-3">
          <span className="text-sm text-text-secondary">Lọc theo đơn vị</span>
          <select
            value={unitFilter}
            onChange={(e) => setUnitFilter(e.target.value)}
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
          >
            <option value="">Toàn hệ thống</option>
            {units.map((u) => (
              <option key={u.id} value={u.id}>
                {u.name} ({u.code})
              </option>
            ))}
          </select>
        </div>
      </Card>

      <Card className="overflow-hidden bg-white border border-border-subtle">
        {loading ? (
          <div className="p-10 flex justify-center">
            <Spinner size="lg" />
          </div>
        ) : items.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">Chưa có khung nào</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700 border-b border-olive-100">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Loại</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">Bắt đầu</th>
                  <th className="text-left px-4 py-3 font-medium">Kết thúc</th>
                  <th className="text-left px-4 py-3 font-medium">Lý do</th>
                  <th className="text-left px-4 py-3 font-medium">Người tạo</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((w) => (
                  <tr key={w.id} className="hover:bg-olive-50/50">
                    <td className="px-4 py-3">
                      <Badge color={kindColor(w.kind)}>{KIND_LABELS[w.kind] ?? w.kind}</Badge>
                    </td>
                    <td className="px-4 py-3">{textOr(w.unitName, 'Toàn hệ thống')}</td>
                    <td className="px-4 py-3 text-text-secondary text-xs">{formatDateTime(w.startAt)}</td>
                    <td className="px-4 py-3 text-text-secondary text-xs">{formatDateTime(w.endAt)}</td>
                    <td className="px-4 py-3">{textOr(w.reason, 'Không có')}</td>
                    <td className="px-4 py-3">{textOr(w.createdByName, 'Hệ thống')}</td>
                    <td className="px-4 py-3 text-right">
                      {w.active ? (
                        <Button size="sm" variant="danger" loading={busy} onClick={() => onDeactivate(w.id)}>
                          Vô hiệu hóa
                        </Button>
                      ) : (
                        <span className="text-text-secondary text-xs">Đã tắt</span>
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