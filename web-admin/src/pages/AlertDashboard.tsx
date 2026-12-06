import { useCallback, useEffect, useRef, useState } from 'react'
import { alertApi, type AlertItem } from '../api/alert'
import { useAuthStore } from '../store/authStore'
import { useAlertWebSocket, type WsPayload } from '../hooks/useAlertWebSocket'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Input from '../components/ui/Input'
import Modal from '../components/ui/Modal'
import Spinner from '../components/ui/Spinner'

export default function AlertDashboard() {
  const { jwt, user } = useAuthStore()
  const [items, setItems] = useState<AlertItem[]>([])
  const [status, setStatus] = useState('NEW')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [connected, setConnected] = useState(false)
  const [notifPerm, setNotifPerm] = useState<NotificationPermission>(
    typeof Notification !== 'undefined' ? Notification.permission : 'denied'
  )

  const [selected, setSelected] = useState<AlertItem | null>(null)
  const [actionType, setActionType] = useState<'ACK' | 'CONFISCATE' | null>(null)
  const [note, setNote] = useState('')
  const [handlingForm, setHandlingForm] = useState('')

  const audioRef = useRef<HTMLAudioElement | null>(null)
  const statusRef = useRef(status)
  useEffect(() => { statusRef.current = status }, [status])

  // ---- Data loading ----
  const loadData = useCallback(async (s: string) => {
    setLoading(true)
    setError(null)
    try {
      setItems(await alertApi.list(s))
    } catch (err: unknown) {
      const e = err as { response?: { data?: { message?: string } } }
      setError(e.response?.data?.message || 'Lỗi tải dữ liệu')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    const t = setTimeout(() => { loadData(status) }, 0)
    return () => clearTimeout(t)
  }, [status, loadData])

  // ---- Audio ----
  useEffect(() => { audioRef.current = new Audio('/beep.mp3') }, [])

  // ---- Notification permission (phải từ user gesture) ----
  const requestNotifications = async () => {
    if (typeof Notification === 'undefined') return
    const p = await Notification.requestPermission()
    setNotifPerm(p)
  }

  // ---- WS message handler ----
  const handleWsMessage = useCallback((payload: WsPayload) => {
    audioRef.current?.play().catch(() => {})
    if (typeof Notification !== 'undefined' && Notification.permission === 'granted') {
      new Notification(`CẢNH BÁO ${payload.severity ?? ''}`, {
        body: `${payload.soldierName ?? ''} - ${payload.eventType ?? ''}`,
      })
    }
    if (payload.type === 'NEW_ALERT') {
      if (statusRef.current === 'NEW') loadData('NEW')
    } else if (payload.type === 'ESCALATED_TO_CB2') {
      setStatus('ESCALATED')
      loadData('ESCALATED')
    } else if (payload.type === 'ACKED' || payload.type === 'CONFISCATED') {
      // đồng bộ khi CB khác xử lý
      loadData(statusRef.current)
    }
  }, [loadData])

  useAlertWebSocket({
    token: jwt,
    onMessage: handleWsMessage,
    onStatusChange: setConnected,
  })

  // ---- Action ----
  const handleAction = async () => {
    if (!selected || !actionType) return
    try {
      if (actionType === 'ACK') {
        await alertApi.ack(selected.id, note)
      } else {
        await alertApi.confiscate(selected.id, handlingForm, note)
      }
      setSelected(null); setNote(''); setHandlingForm(''); setActionType(null)
      loadData(statusRef.current)
    } catch (err: unknown) {
      const e = err as { response?: { data?: { message?: string } } }
      alert(e.response?.data?.message || 'Lỗi xử lý')
    }
  }

  const getSeverityColor = (s: string) => s === 'RED' ? 'red' : 'orange'
  const getEventName = (t: string) => {
    const map: Record<string, string> = {
      DELIBERATE_ACCESS: 'Cố tình truy cập',
      VPN_OFF: 'Tắt VPN',
      ADMIN_OFF: 'Tắt quyền quản trị',
      HEARTBEAT_LOST_15: 'Mất liên lạc > 15p',
    }
    return map[t] || t
  }

  return (
    <div className="space-y-4">
      <div className="flex justify-between items-center flex-wrap gap-2">
        <div>
          <h1 className="text-xl font-semibold text-slate-900">Cảnh báo vi phạm</h1>
          <p className="text-xs text-slate-500 flex items-center gap-2">
            <span>{user?.username} ({user?.role}) · ID {user?.id}</span>
            <span className={`inline-block w-2 h-2 rounded-full ${connected ? 'bg-emerald-500' : 'bg-red-500'}`} />
            <span>{connected ? 'Realtime' : 'Mất kết nối'}</span>
          </p>
        </div>

        <div className="flex gap-2 flex-wrap items-center">
          {notifPerm !== 'granted' && (
            <Button size="sm" variant="secondary" onClick={requestNotifications}>
              Bật thông báo
            </Button>
          )}
          {['NEW', 'ESCALATED', 'ACKED', 'CONFISCATED'].map((s) => (
            <button
              key={s}
              onClick={() => setStatus(s)}
              className={`px-3 py-1.5 text-sm rounded-lg border transition-colors ${
                status === s
                  ? 'bg-emerald-600 text-white border-emerald-600'
                  : 'bg-white text-slate-700 border-slate-300'
              }`}
            >
              {s === 'NEW' ? 'Mới'
                : s === 'ESCALATED' ? 'Chuyển cấp'
                : s === 'ACKED' ? 'Đã nhận'
                : 'Đã thu máy'}
            </button>
          ))}
        </div>
      </div>

      {error && <div className="p-3 bg-red-50 text-red-700 text-sm rounded-lg">{error}</div>}

      <Card className="overflow-hidden">
        {loading ? (
          <div className="p-10 flex justify-center"><Spinner size="lg" /></div>
        ) : items.length === 0 ? (
          <div className="p-10 text-center text-slate-500">Không có cảnh báo nào</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-slate-50 border-b border-slate-200 text-slate-600">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">ID</th>
                  <th className="text-left px-4 py-3 font-medium">Mức độ</th>
                  <th className="text-left px-4 py-3 font-medium">Hành vi</th>
                  <th className="text-left px-4 py-3 font-medium">Quân nhân</th>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-left px-4 py-3 font-medium">Thời gian</th>
                  <th className="text-right px-4 py-3 font-medium">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {items.map((a) => (
                  <tr key={a.id} className="border-b border-slate-100 hover:bg-slate-50">
                    <td className="px-4 py-3 text-slate-500">#{a.id}</td>
                    <td className="px-4 py-3">
                      <Badge color={getSeverityColor(a.severity)}>{a.severity}</Badge>
                    </td>
                    <td className="px-4 py-3 font-medium">{getEventName(a.eventType)}</td>
                    <td className="px-4 py-3">
                      <div className="font-medium">{a.soldierName}</div>
                      <div className="text-xs text-slate-500">{a.serviceNumber}</div>
                    </td>
                    <td className="px-4 py-3 text-slate-600">{a.unitName}</td>
                    <td className="px-4 py-3 text-slate-500">
                      {new Date(a.occurredAt).toLocaleString('vi-VN')}
                    </td>
                    <td className="px-4 py-3 text-right">
                      {(a.status === 'NEW' || a.status === 'ESCALATED') && (
                        <div className="inline-flex gap-2">
                          <Button size="sm" onClick={() => { setSelected(a); setActionType('ACK') }}>
                            Đã nhận
                          </Button>
                          <Button
                            size="sm"
                            variant="danger"
                            onClick={() => { setSelected(a); setActionType('CONFISCATE') }}
                          >
                            Thu máy
                          </Button>
                        </div>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <Modal
        open={!!selected && !!actionType}
        title={actionType === 'ACK' ? 'Xác nhận đã nhận cảnh báo' : 'Ghi nhận thu máy'}
        onClose={() => setSelected(null)}
        footer={
          <>
            <Button variant="secondary" onClick={() => setSelected(null)}>Hủy</Button>
            <Button variant={actionType === 'CONFISCATE' ? 'danger' : 'primary'} onClick={handleAction}>
              Xác nhận
            </Button>
          </>
        }
      >
        <div className="space-y-4">
          <p className="text-sm">
            Quân nhân: <b>{selected?.soldierName}</b> ({selected?.serviceNumber})
          </p>
          {actionType === 'CONFISCATE' && (
            <Input
              label="Hình thức xử lý (VD: Tịch thu thiết bị)"
              value={handlingForm}
              onChange={(e) => setHandlingForm(e.target.value)}
            />
          )}
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Ghi chú</label>
            <textarea
              className="w-full px-3 py-2 text-sm border rounded-lg focus:outline-none focus:ring-2 focus:ring-emerald-500"
              rows={3}
              value={note}
              onChange={(e) => setNote(e.target.value)}
            />
          </div>
        </div>
      </Modal>
    </div>
  )
}