// src/pages/Dashboard.tsx
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { dashboardApi, type DetailedDashboardStats } from '../api/dashboard'
import Card from '../components/ui/Card'
import Badge from '../components/ui/Badge'
import Spinner from '../components/ui/Spinner'

export default function Dashboard() {
  const navigate = useNavigate()
  
  // Derived Fetch State Pattern
  const [fetchState, setFetchState] = useState<{ data: DetailedDashboardStats } | null>(null)
  const [error, setError] = useState<string | null>(null)

  const loading = !fetchState && !error

  useEffect(() => {
    let ignore = false
    dashboardApi.getDetailedStats()
      .then(data => {
        if (!ignore) setFetchState({ data })
      })
      .catch(err => {
        if (!ignore) setError(err?.response?.data?.message || 'Không thể tải dữ liệu tổng quan')
      })
    return () => { ignore = true }
  }, [])

  if (loading) {
    return (
      <div className="p-20 flex justify-center">
        <Spinner size="lg" />
      </div>
    )
  }

  if (error || !fetchState) {
    return <div className="p-10 text-red-600 bg-red-50 rounded-lg border border-red-200">{error || 'Lỗi không xác định'}</div>
  }

  const stats = fetchState.data

  const statCards = [
    { title: 'Tổng Quân Nhân', value: stats.totalSoldiers, color: 'olive' as const, icon: '👥', path: '/coverage' },
    { title: 'Thiết bị Hoạt động', value: stats.activeDevices, color: 'olive' as const, icon: '📱', path: '/coverage' },
    { title: 'Đang bật bảo vệ', value: stats.protectedDevices, color: 'olive' as const, icon: '🛡️', path: '/coverage' },
    { title: 'Mất liên lạc', value: stats.lostContactDevices, color: 'amber' as const, icon: '📡', path: '/coverage' },
    { title: 'Cảnh báo Đỏ (Mới)', value: stats.newRedAlerts, color: 'red' as const, icon: '⚠️', path: '/alerts' },
    { title: 'Chờ duyệt đăng ký', value: stats.pendingRegistrations, color: 'amber' as const, icon: '📝', path: '/registrations' },
  ]

  return (
    <div className="space-y-6">
      {/* Hero Header */}
      <div className="bg-olive-950 rounded-xl p-6 text-white shadow-lg">
        <div className="flex items-center gap-3 mb-2">
          <div className="w-3 h-3 bg-olive-100 rounded-full animate-pulse" />
          <span className="text-olive-100 text-sm font-medium">● Hệ thống đang hoạt động</span>
        </div>
        <h1 className="text-2xl font-bold">Tổng quan hệ thống</h1>
        <p className="text-olive-100 text-sm mt-1">
          Cập nhật lúc: {new Date().toLocaleString('vi-VN')} · Tỷ lệ cài đặt toàn đơn vị: <span className="font-bold text-white">{stats.installRate}%</span>
        </p>
      </div>

      {/* Stats Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        {statCards.map((card, idx) => (
          <Card 
            key={idx} 
            className="p-5 cursor-pointer hover:shadow-md transition-all hover:-translate-y-0.5 border border-border-subtle"
            onClick={() => navigate(card.path)}
          >
            <div className="flex justify-between items-start">
              <div>
                <p className="text-sm font-medium text-text-secondary mb-1">{card.title}</p>
                <h3 className="text-3xl font-bold text-text-primary">{card.value.toLocaleString('vi-VN')}</h3>
              </div>
              <Badge color={card.color}>
                <span className="text-lg">{card.icon}</span>
              </Badge>
            </div>
            <div className="mt-4 flex items-center text-xs font-medium text-olive-700 hover:text-olive-600">
              Xem chi tiết →
            </div>
          </Card>
        ))}
      </div>

      {/* Charts & Lists Section */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Top Domains */}
        <Card title="Tên miền bị chặn nhiều nhất" className="h-full">
          {stats.topDomains.length === 0 ? (
            <div className="text-center text-text-secondary py-10">Chưa có dữ liệu</div>
          ) : (
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-2 font-medium rounded-tl-lg">Domain</th>
                  <th className="text-right px-4 py-2 font-medium rounded-tr-lg">Số lần chặn</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {stats.topDomains.map((d) => (
                  <tr key={d.domain} className="hover:bg-olive-50/50 transition-colors">
                    <td className="px-4 py-3 font-mono text-text-primary">{d.domain}</td>
                    <td className="px-4 py-3 text-right font-bold text-olive-700">{d.count.toLocaleString('vi-VN')}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Card>

        {/* Recent Violations */}
        <Card 
          title="Vi phạm gần đây" 
          className="h-full"
          extra={
            <button onClick={() => navigate('/violations')} className="text-xs text-olive-700 hover:underline font-medium">
              Xem tất cả →
            </button>
          }
        >
          {stats.recentViolations.length === 0 ? (
            <div className="text-center text-text-secondary py-10">Không có vi phạm</div>
          ) : (
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-2 font-medium">Thời gian</th>
                  <th className="text-left px-4 py-2 font-medium">Mức</th>
                  <th className="text-left px-4 py-2 font-medium">Quân nhân</th>
                  <th className="text-left px-4 py-2 font-medium">Hành vi</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {stats.recentViolations.map((v) => (
                  <tr
                    key={v.eventId}
                    className="hover:bg-olive-50/50 cursor-pointer transition-colors"
                    onClick={() => v.soldierId && navigate(`/soldiers/${v.soldierId}`)}
                  >
                    <td className="px-4 py-3 text-text-secondary whitespace-nowrap text-xs">
                      {new Date(v.occurredAt).toLocaleString('vi-VN')}
                    </td>
                    <td className="px-4 py-3">
                      <Badge color={v.severity === 'RED' ? 'red' : v.severity === 'YELLOW' ? 'amber' : 'gray'}>
                        {v.severity}
                      </Badge>
                    </td>
                    <td className="px-4 py-3 font-medium text-text-primary">{v.soldierName}</td>
                    <td className="px-4 py-3 text-text-secondary text-xs">{v.eventType}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Card>
      </div>

      {/* Unit Stats Table */}
      <Card title="Thống kê theo đơn vị">
        {stats.unitStats.length === 0 ? (
          <div className="text-center text-text-secondary py-10">Chưa có dữ liệu đơn vị</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="bg-olive-50 text-olive-700">
                <tr>
                  <th className="text-left px-4 py-3 font-medium">Đơn vị</th>
                  <th className="text-right px-4 py-3 font-medium">Quân nhân</th>
                  <th className="text-right px-4 py-3 font-medium">Thiết bị</th>
                  <th className="text-right px-4 py-3 font-medium">Tỷ lệ cài</th>
                  <th className="text-right px-4 py-3 font-medium">Cảnh báo Đỏ</th>
                  <th className="text-right px-4 py-3 font-medium">Cảnh báo Vàng</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border-subtle">
                {stats.unitStats.map((u) => {
                  const rate = u.soldiers > 0 ? Math.round((u.devices / u.soldiers) * 100) : 0
                  return (
                    <tr key={u.unitId} className="hover:bg-olive-50/50 transition-colors">
                      <td className="px-4 py-3 font-medium text-text-primary">{u.unitName}</td>
                      <td className="px-4 py-3 text-right text-text-secondary">{u.soldiers}</td>
                      <td className="px-4 py-3 text-right text-text-secondary">{u.devices}</td>
                      <td className="px-4 py-3 text-right">
                        <span className={`font-bold ${rate === 100 ? 'text-olive-700' : 'text-amber-700'}`}>
                          {rate}%
                        </span>
                      </td>
                      <td className="px-4 py-3 text-right text-red-600 font-medium">{u.redAlerts > 0 ? u.redAlerts : '-'}</td>
                      <td className="px-4 py-3 text-right text-amber-600 font-medium">{u.yellowAlerts > 0 ? u.yellowAlerts : '-'}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}
      </Card>
    </div>
  )
}