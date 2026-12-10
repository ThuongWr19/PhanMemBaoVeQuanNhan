import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { unitAssignmentApi, type UnitAssignment } from '../api/UnitAsignment'
import { unitsApi, type UnitItem } from '../api/unit'
import { officerApi, type OfficerItem } from '../api/officer'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { formatDateTime } from '../lib/labels'

export default function UnitAssignmentsPage() {
  const [units, setUnits] = useState<UnitItem[]>([])
  const [officers, setOfficers] = useState<OfficerItem[]>([])
  
  // Derived Fetch State
  const [fetchState, setFetchState] = useState<{ items: UnitAssignment[] } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = fetchState === null
  const items = loading ? [] : fetchState.items

  const [busy, setBusy] = useState(false)
  const [msg, setMsg] = useState<string | null>(null)
  const [form, setForm] = useState({ unitId: '', officerId: '', note: '' })

  const load = useCallback(() => {
    let ignore = false
    unitAssignmentApi
      .list()
      .then((data) => {
        if (!ignore) {
          setFetchState({ items: data })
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
  }, [])

  useEffect(() => {
    const ignoreLoad = load()
    unitsApi.list().then(setUnits).catch(() => {})
    officerApi.list()
      .then((data) => setOfficers(data.filter((o: OfficerItem) => o.role === 'CB1')))
      .catch(() => {})
    return ignoreLoad
  }, [load])

  const onAssign = async (e: FormEvent) => {
    e.preventDefault()
    if (!form.unitId || !form.officerId) {
      setError('Vui lòng chọn đơn vị và CB1')
      return
    }
    setBusy(true)
    setError(null)
    setMsg(null)
    try {
      await unitAssignmentApi.assign(
        Number(form.unitId),
        Number(form.officerId),
        form.note || undefined
      )
      setMsg('Đã gán CB1 thành công')
      setForm({ unitId: '', officerId: '', note: '' })
      load()
    } catch (er) {
      const e2 = er as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Gán thất bại')
    } finally {
      setBusy(false)
    }
  }

  const onDelete = async (id: number) => {
    if (!confirm('Xác nhận xóa assignment này?')) return
    setBusy(true)
    try {
      await unitAssignmentApi.delete(id)
      load()
    } catch (er) {
      const e2 = er as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Xóa thất bại')
    } finally {
      setBusy(false)
    }
  }

  const unitName = (id: number) => units.find((u) => u.id === id)?.name ?? `#${id}`
  const officerName = (id: number) => {
    const o = officers.find((oItem) => oItem.id === id)
    return o ? `${o.fullName} (${o.username})` : `#${id}`
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Phân công CB1 theo đơn vị</h1>
        <p className="text-olive-100 text-sm mt-1">
          Chỉ định CB1 cố định phụ trách từng đơn vị. Alert sẽ được gán cho CB1 được chỉ định.
        </p>
      </div>

      <Card title="Gán CB1 mới">
        <form onSubmit={onAssign} className="grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Đơn vị</label>
            <select
              value={form.unitId}
              onChange={(e) => setForm({ ...form, unitId: e.target.value })}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
              required
            >
              <option value="">-- Chọn đơn vị --</option>
              {units.map((u) => (
                <option key={u.id} value={u.id}>
                  {u.name}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">CB1 phụ trách</label>
            <select
              value={form.officerId}
              onChange={(e) => setForm({ ...form, officerId: e.target.value })}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
              required
            >
              <option value="">-- Chọn CB1 --</option>
              {officers.map((o) => (
                <option key={o.id} value={o.id}>
                  {o.fullName} ({o.username})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Ghi chú</label>
            <input
              type="text"
              value={form.note}
              onChange={(e) => setForm({ ...form, note: e.target.value })}
              placeholder="VD: Gán từ ngày 10/12/2026"
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg"
            />
          </div>
          <Button type="submit" loading={busy}>
            Gán CB1
          </Button>
        </form>
        {msg && (
          <div className="mt-3 p-3 bg-olive-50 border border-olive-100 rounded-lg text-sm text-olive-700">
            {msg}
          </div>
        )}
        {error && (
          <div className="mt-3 p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
            {error}
          </div>
        )}
      </Card>

      <Card title="Danh sách phân công hiện tại" className="overflow-hidden">
        {loading ? (
          <div className="p-10 flex justify-center">
            <Spinner size="lg" />
          </div>
        ) : items.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">Chưa có phân công nào</div>
        ) : (
          <table className="w-full text-sm">
            <thead className="bg-olive-50 text-olive-700">
              <tr>
                <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                <th className="text-left px-4 py-3 font-medium">CB1 phụ trách</th>
                <th className="text-left px-4 py-3 font-medium">Ghi chú</th>
                <th className="text-left px-4 py-3 font-medium">Ngày gán</th>
                <th className="text-right px-4 py-3 font-medium">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-subtle">
              {items.map((a) => (
                <tr key={a.id}>
                  <td className="px-4 py-3 font-medium">{unitName(a.unitId)}</td>
                  <td className="px-4 py-3">{officerName(a.officerId)}</td>
                  <td className="px-4 py-3 text-text-secondary">{a.note || '—'}</td>
                  <td className="px-4 py-3 text-xs text-text-secondary">
                    {a.assignedAt ? formatDateTime(a.assignedAt) : '—'}
                  </td>
                  <td className="px-4 py-3 text-right">
                    <Button
                      size="sm"
                      variant="danger"
                      loading={busy}
                      onClick={() => onDelete(a.id)}
                    >
                      Xóa
                    </Button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Card>
    </div>
  )
}