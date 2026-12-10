import { useCallback, useEffect, useState } from 'react'
import { officerApi, type OfficerItem } from '../api/officer'
import { unitsApi } from '../api/unit'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Modal from '../components/ui/Modal'
import Spinner from '../components/ui/Spinner'
import { textOr } from '../lib/labels'

interface UnitItem { id: number; name: string }

export default function OfficersPage() {
  const [units, setUnits] = useState<UnitItem[]>([])

  // ===== Derived Fetch State =====
//   const params = { _: 'list' } as const
  const [fetchState, setFetchState] = useState<{
    items: OfficerItem[]
  } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const loading = fetchState === null
  const items = loading ? [] : fetchState.items

  const [open, setOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [form, setForm] = useState({
    username: '',
    fullName: '',
    role: 'CB1',
    unitId: '',
    tempPassword: '',
  })

  const load = useCallback(() => {
    let ignore = false
    officerApi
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
          setError(er.response?.data?.message || 'Lỗi tải danh sách')
        }
      })
    return () => {
      ignore = true
    }
  }, [])

  useEffect(() => {
    const ignoreLoad = load()
    unitsApi.list().then(setUnits).catch(() => {})
    return ignoreLoad
  }, [load])

  const handleCreate = async () => {
    setBusy(true)
    setError(null)
    try {
      await officerApi.create({
        username: form.username.trim(),
        fullName: form.fullName.trim(),
        role: form.role,
        unitId: form.unitId ? Number(form.unitId) : null,
        tempPassword: form.tempPassword,
      })
      setOpen(false)
      setForm({ username: '', fullName: '', role: 'CB1', unitId: '', tempPassword: '' })
      load()
    } catch (er) {
      const e2 = er as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Không tạo được tài khoản')
    } finally {
      setBusy(false)
    }
  }

  const act = async (fn: () => Promise<unknown>) => {
    setBusy(true)
    setError(null)
    try {
      await fn()
      load()
    } catch (er) {
      const e2 = er as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Thao tác thất bại')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white flex items-center justify-between">
        <div>
          <h1 className="text-xl font-semibold">Tài khoản cán bộ</h1>
          <p className="text-olive-100 text-sm mt-1">Tạo, khóa/mở và cấp lại OTP cho tài khoản.</p>
        </div>
        <Button variant="secondary" onClick={() => setOpen(true)}>
          Tạo tài khoản
        </Button>
      </div>

      {error && (
        <div className="p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
          {error}
        </div>
      )}

      <Card className="overflow-hidden">
        {loading ? (
          <div className="p-10 flex justify-center">
            <Spinner size="lg" />
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Username</th>
                  <th className="text-left px-4 py-3 font-medium">Họ tên</th>
                  <th className="text-left px-4 py-3 font-medium">Vai trò</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">Trạng thái</th>
                  <th className="text-left px-4 py-3 font-medium">OTP</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {items.map((o) => (
                  <tr key={o.id}>
                    <td className="px-4 py-3 font-mono text-xs">{o.username}</td>
                    <td className="px-4 py-3 font-medium">{o.fullName}</td>
                    <td className="px-4 py-3">
                      <Badge
                        color={o.role === 'QT' ? 'olive' : o.role === 'CB2' ? 'blue' : 'gray'}
                      >
                        {o.role}
                      </Badge>
                    </td>
                    <td className="px-4 py-3">{textOr(o.unitName, 'Toàn hệ thống')}</td>
                    <td className="px-4 py-3">
                      <Badge color={o.status === 'ACTIVE' ? 'green' : 'red'}>
                        {o.status === 'ACTIVE' ? 'Đang hoạt động' : 'Đã khóa'}
                      </Badge>
                    </td>
                    <td className="px-4 py-3 text-xs">{o.otpEnabled ? 'Đã bật' : 'Chưa bật'}</td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-2">
                        {o.status === 'ACTIVE' ? (
                          <Button
                            size="sm"
                            variant="danger"
                            loading={busy}
                            onClick={() => act(() => officerApi.lock(o.id))}
                          >
                            Khóa
                          </Button>
                        ) : (
                          <Button
                            size="sm"
                            loading={busy}
                            onClick={() => act(() => officerApi.unlock(o.id))}
                          >
                            Mở khóa
                          </Button>
                        )}
                        <Button
                          size="sm"
                          variant="secondary"
                          loading={busy}
                          onClick={() => act(() => officerApi.resetOtp(o.id))}
                        >
                          Cấp lại OTP
                        </Button>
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
        open={open}
        title="Tạo tài khoản cán bộ"
        onClose={() => setOpen(false)}
        footer={
          <>
            <Button variant="secondary" onClick={() => setOpen(false)}>
              Hủy
            </Button>
            <Button loading={busy} onClick={handleCreate}>
              Tạo
            </Button>
          </>
        }
      >
        <div className="space-y-3">
          <input
            className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg"
            placeholder="Username"
            value={form.username}
            onChange={(e) => setForm({ ...form, username: e.target.value })}
          />
          <input
            className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg"
            placeholder="Họ và tên"
            value={form.fullName}
            onChange={(e) => setForm({ ...form, fullName: e.target.value })}
          />
          <select
            className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            value={form.role}
            onChange={(e) => setForm({ ...form, role: e.target.value })}
          >
            <option value="CB1">CB1</option>
            <option value="CB2">CB2</option>
            <option value="QT">QT</option>
          </select>
          <select
            className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            value={form.unitId}
            onChange={(e) => setForm({ ...form, unitId: e.target.value })}
          >
            <option value="">Toàn hệ thống</option>
            {units.map((u) => (
              <option key={u.id} value={u.id}>
                {u.name}
              </option>
            ))}
          </select>
          <input
            type="password"
            className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg"
            placeholder="Mật khẩu tạm (≥ 8 ký tự)"
            value={form.tempPassword}
            onChange={(e) => setForm({ ...form, tempPassword: e.target.value })}
          />
        </div>
      </Modal>
    </div>
  )
}