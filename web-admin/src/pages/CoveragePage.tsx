import { useEffect, useState } from 'react'
import { coverageApi, type CoverageResponse } from '../api/coverage'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import Badge from '../components/ui/Badge'

export default function CoveragePage() {
  const [data, setData] = useState<CoverageResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [activeTab, setActiveTab] = useState<'notInstalled' | 'pendingApproval' | 'inactiveLastFrame'>('notInstalled')

  useEffect(() => {
    coverageApi.get()
      .then(setData)
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <div className="p-10 flex justify-center"><Spinner size="lg" /></div>
  if (!data) return <div className="p-10">Không tải được dữ liệu</div>

  const tabs = [
    { key: 'notInstalled' as const, label: 'Chưa cài', count: data.notInstalled.length, color: 'red' as const },
    { key: 'pendingApproval' as const, label: 'Chờ duyệt', count: data.pendingApproval.length, color: 'amber' as const },
    { key: 'inactiveLastFrame' as const, label: 'Không hoạt động', count: data.inactiveLastFrame.length, color: 'gray' as const },
  ]

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Rà soát cài đặt</h1>
        <p className="text-olive-100 text-sm mt-1">
          Kiểm tra tình trạng cài đặt app của quân nhân trong đơn vị
        </p>
      </div>

      {/* Tabs */}
      <div className="flex flex-wrap gap-2">
        {tabs.map((tab) => (
          <button
            key={tab.key}
            onClick={() => setActiveTab(tab.key)}
            className={`px-4 py-2 text-sm rounded-lg border transition-colors ${
              activeTab === tab.key
                ? 'bg-olive-700 text-white border-olive-700'
                : 'bg-white text-text-primary border-border-subtle hover:bg-olive-50'
            }`}
          >
            {tab.label}
            <span className="ml-2">
              <Badge color={tab.color}>{tab.count}</Badge>
            </span>
          </button>
        ))}
      </div>

      {/* List */}
      <Card className="overflow-hidden">
        {data[activeTab].length === 0 ? (
          <div className="p-10 text-center text-text-secondary">Không có mục nào</div>
        ) : (
          <div className="divide-y divide-border-subtle">
            {data[activeTab].map((item, idx) => (
              <div key={idx} className="p-4 flex items-center justify-between hover:bg-olive-50">
                <div>
                  <div className="font-medium text-text-primary">{item.full_name}</div>
                  <div className="text-sm text-text-secondary">
                    {item.service_number} · {item.unit_name || '—'}
                  </div>
                </div>
                {item.last_seen_at && (
                  <div className="text-xs text-text-secondary">
                    {new Date(item.last_seen_at).toLocaleString('vi-VN')}
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </Card>
    </div>
  )
}