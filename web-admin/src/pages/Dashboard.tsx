import { useEffect, useState } from 'react'
import { Users, Smartphone, AlertTriangle, UserPlus, ChevronRight } from 'lucide-react'
import { dashboardApi, type DashboardStats } from '../api/dashboard'
import { useNavigate } from 'react-router-dom'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'

export default function Dashboard() {
  const [stats, setStats] = useState<DashboardStats | null>(null)
  const [loading, setLoading] = useState(true)
  const navigate = useNavigate()

  useEffect(() => {
    dashboardApi.getStats()
      .then(data => setStats(data))
      .catch(err => console.error("Lỗi tải thống kê", err))
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <div className="p-20 flex justify-center"><Spinner size="lg" /></div>
  if (!stats) return <div className="p-10 text-red-500">Không thể tải dữ liệu tổng quan.</div>

  const statCards = [
    {
      title: 'Tổng Quân Nhân',
      value: stats.totalSoldiers,
      icon: <Users className="w-8 h-8 text-blue-600" />,
      bg: 'bg-blue-50',
      border: 'border-blue-100',
      path: '/registrations' // Có thể trỏ đến trang quản lý quân số nếu có
    },
    {
      title: 'Thiết bị Hoạt động',
      value: stats.activeDevices,
      icon: <Smartphone className="w-8 h-8 text-emerald-600" />,
      bg: 'bg-emerald-50',
      border: 'border-emerald-100',
      path: '/registrations'
    },
    {
      title: 'Cảnh báo chờ xử lý',
      value: stats.pendingAlerts,
      icon: <AlertTriangle className="w-8 h-8 text-red-600" />,
      bg: 'bg-red-50',
      border: 'border-red-100',
      path: '/alerts'
    },
    {
      title: 'Đăng ký chờ duyệt',
      value: stats.pendingRegistrations,
      icon: <UserPlus className="w-8 h-8 text-amber-600" />,
      bg: 'bg-amber-50',
      border: 'border-amber-100',
      path: '/registrations'
    }
  ]

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Tổng quan hệ thống</h1>
        <p className="text-sm text-slate-500 mt-1">Cập nhật lúc: {new Date().toLocaleString('vi-VN')}</p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
        {statCards.map((card, idx) => (
          <Card 
            key={idx} 
            className={`p-5 cursor-pointer hover:shadow-md transition-shadow border ${card.border}`}
            onClick={() => navigate(card.path)}
          >
            <div className="flex justify-between items-start">
              <div>
                <p className="text-sm font-medium text-slate-600 mb-1">{card.title}</p>
                <h3 className="text-3xl font-bold text-slate-900">{card.value}</h3>
              </div>
              <div className={`p-3 rounded-xl ${card.bg}`}>
                {card.icon}
              </div>
            </div>
            <div className="mt-4 flex items-center text-xs font-medium text-slate-500 hover:text-slate-800">
              Xem chi tiết <ChevronRight className="w-4 h-4 ml-1" />
            </div>
          </Card>
        ))}
      </div>

      {/* Vùng hiển thị biểu đồ hoặc danh sách vi phạm gần đây (nếu muốn nâng cấp) */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 mt-6">
        <Card className="p-6">
          <h2 className="text-lg font-semibold text-slate-900 mb-4">Quy định an toàn</h2>
          <ul className="space-y-3 text-sm text-slate-600">
            <li className="flex items-start">
              <span className="text-emerald-500 mr-2">✓</span>
              Chỉ bật bảo vệ vào 2 ngày cuối tuần (Thứ 7, Chủ Nhật).
            </li>
            <li className="flex items-start">
              <span className="text-emerald-500 mr-2">✓</span>
              Cảnh báo đỏ phải được xử lý trong vòng 30 phút để tránh chuyển cấp lên CB2.
            </li>
            <li className="flex items-start">
              <span className="text-emerald-500 mr-2">✓</span>
              Nếu quân nhân báo "Chặn nhằm", hãy kiểm tra lại danh sách tên miền.
            </li>
          </ul>
        </Card>

        <Card className="p-6 bg-emerald-600 text-black">
          <h2 className="text-lg font-semibold mb-2">Trạng thái máy chủ</h2>
          <div className="flex items-center space-x-2 mt-4">
            <span className="w-3 h-3 bg-green-300 rounded-full animate-pulse"></span>
            <span className="font-medium">Hệ thống đang hoạt động ổn định</span>
          </div>
          <p className="text-green-900 text-sm mt-2">
            Tất cả các kết nối WebSocket từ máy Cán bộ đều đang được duy trì.
          </p>
        </Card>
      </div>
    </div>
  )
}