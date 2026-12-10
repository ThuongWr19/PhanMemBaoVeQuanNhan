import { useEffect, useState } from 'react'
import { reportApi } from '../api/report'
import { unitsApi } from '../api/unit'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { formatDateTime, textOr } from '../lib/labels'

interface UnitItem { id: number; name: string }

interface UnitStat {
  unitId: number
  unitName: string
  soldierCount: number
  deviceCount: number
  installRate: number
  eventCount: number
  redAlertCount: number
  yellowAlertCount: number
  resolvedCount: number
}

interface QuarterData {
  year: number
  quarter: number
  periodStart: string
  periodEnd: string
  units: UnitStat[]
}

interface WeekendSummary {
  id: number
  unitId: number | null
  unitName: string | null
  periodStart: string
  periodEnd: string
  eventCount: number
  redAlertCount: number
  yellowAlertCount: number
  resolvedCount: number
}

type FetchResult = {
  unitId: string
  year: number
  quarter: number
  weekends: WeekendSummary[]
  quarterData: QuarterData | null
}

export default function ReportsPage() {
  const [units, setUnits] = useState<UnitItem[]>([])
  const [unitId, setUnitId] = useState('')
  const [year, setYear] = useState(new Date().getFullYear())
  const [quarter, setQuarter] = useState(Math.floor(new Date().getMonth() / 3) + 1)

  // Derived Fetch State
  const [fetchState, setFetchState] = useState<FetchResult | null>(null)
  const [error, setError] = useState<string | null>(null)

  const loading =
    fetchState === null ||
    fetchState.unitId !== unitId ||
    fetchState.year !== year ||
    fetchState.quarter !== quarter

  const weekends = !loading && fetchState ? fetchState.weekends : []
  const quarterData = !loading && fetchState ? fetchState.quarterData : null

  // Load units (chỉ 1 lần khi mount)
  useEffect(() => {
    let ignore = false
    unitsApi
      .list()
      .then((data) => {
        if (!ignore) setUnits(data)
      })
      .catch(() => {
        /* bỏ qua lỗi load units */
      })
    return () => {
      ignore = true
    }
  }, [])

  // Load report data - KHÔNG có setState đồng bộ trong body effect
  useEffect(() => {
    let ignore = false
    const uid = unitId ? Number(unitId) : undefined

    Promise.all([
      reportApi.weekend(uid),
      reportApi.quarter(year, quarter, uid),
    ])
      .then(([w, q]) => {
        if (!ignore) {
          setFetchState({
            unitId,
            year,
            quarter,
            weekends: w as WeekendSummary[],
            quarterData: q as QuarterData,
          })
          setError(null) // setState bất đồng bộ → OK
        }
      })
      .catch((e) => {
        if (!ignore) {
          const er = e as { response?: { data?: { message?: string } } }
          setError(er.response?.data?.message || 'Không tải được báo cáo')
        }
      })

    return () => {
      ignore = true
    }
  }, [unitId, year, quarter])

  const handleExport = (format: 'xlsx' | 'pdf') => {
    reportApi
      .exportQuarter(year, quarter, format, unitId ? Number(unitId) : undefined)
      .catch((e) => {
        const er = e as { response?: { data?: { message?: string } } }
        setError(er.response?.data?.message || `Không xuất được ${format}`)
      })
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Báo cáo</h1>
        <p className="text-olive-100 text-sm mt-1">
          Tóm tắt cuối tuần và báo cáo quý, xuất Excel/PDF.
        </p>
      </div>

      <Card className="p-4 bg-white border border-border-subtle">
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3 items-end">
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Đơn vị</label>
            <select
              value={unitId}
              onChange={(e) => setUnitId(e.target.value)}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            >
              <option value="">Tất cả đơn vị được phép</option>
              {units.map((u) => (
                <option key={u.id} value={u.id}>
                  {u.name}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Năm</label>
            <input
              type="number"
              value={year}
              onChange={(e) => setYear(Number(e.target.value))}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1.5">Quý</label>
            <select
              value={quarter}
              onChange={(e) => setQuarter(Number(e.target.value))}
              className="w-full px-3 py-2 text-sm border border-border-subtle rounded-lg bg-white"
            >
              {[1, 2, 3, 4].map((q) => (
                <option key={q} value={q}>
                  Quý {q}
                </option>
              ))}
            </select>
          </div>
          <div className="flex gap-2">
            <Button variant="secondary" onClick={() => handleExport('xlsx')}>
              Xuất Excel
            </Button>
            <Button variant="secondary" onClick={() => handleExport('pdf')}>
              Xuất PDF
            </Button>
          </div>
        </div>
        {error && (
          <div className="mt-3 p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
            {error}
          </div>
        )}
      </Card>

      {loading ? (
        <div className="p-10 flex justify-center">
          <Spinner size="lg" />
        </div>
      ) : (
        <>
          <Card title={`Báo cáo quý ${quarter}/${year}`} className="overflow-hidden">
            {quarterData?.units?.length ? (
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead className="bg-olive-50 text-olive-700">
                    <tr>
                      <th className="text-left px-4 py-2 font-medium">Đơn vị</th>
                      <th className="text-right px-4 py-2 font-medium">Quân nhân</th>
                      <th className="text-right px-4 py-2 font-medium">Thiết bị</th>
                      <th className="text-right px-4 py-2 font-medium">Tỷ lệ cài</th>
                      <th className="text-right px-4 py-2 font-medium">Sự kiện</th>
                      <th className="text-right px-4 py-2 font-medium">Đỏ</th>
                      <th className="text-right px-4 py-2 font-medium">Vàng</th>
                      <th className="text-right px-4 py-2 font-medium">Đã xử lý</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border-subtle">
                    {quarterData.units.map((u) => (
                      <tr key={u.unitId}>
                        <td className="px-4 py-2 font-medium">{u.unitName}</td>
                        <td className="px-4 py-2 text-right">{u.soldierCount}</td>
                        <td className="px-4 py-2 text-right">{u.deviceCount}</td>
                        <td className="px-4 py-2 text-right">{u.installRate}%</td>
                        <td className="px-4 py-2 text-right">{u.eventCount}</td>
                        <td className="px-4 py-2 text-right text-red-600">{u.redAlertCount}</td>
                        <td className="px-4 py-2 text-right text-amber-600">{u.yellowAlertCount}</td>
                        <td className="px-4 py-2 text-right">{u.resolvedCount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="p-8 text-center text-text-secondary">Chưa có dữ liệu quý này</div>
            )}
          </Card>

          <Card title="Tóm tắt cuối tuần gần đây" className="overflow-hidden">
            {weekends.length ? (
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead className="bg-olive-50 text-olive-700">
                    <tr>
                      <th className="text-left px-4 py-2 font-medium">Đơn vị</th>
                      <th className="text-left px-4 py-2 font-medium">Khung</th>
                      <th className="text-right px-4 py-2 font-medium">Sự kiện</th>
                      <th className="text-right px-4 py-2 font-medium">Đỏ</th>
                      <th className="text-right px-4 py-2 font-medium">Vàng</th>
                      <th className="text-right px-4 py-2 font-medium">Đã xử lý</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border-subtle">
                    {weekends.map((w) => (
                      <tr key={w.id}>
                        <td className="px-4 py-2">{textOr(w.unitName, 'Toàn hệ thống')}</td>
                        <td className="px-4 py-2 text-xs text-text-secondary">
                          {formatDateTime(w.periodStart)}
                        </td>
                        <td className="px-4 py-2 text-right">{w.eventCount}</td>
                        <td className="px-4 py-2 text-right text-red-600">{w.redAlertCount}</td>
                        <td className="px-4 py-2 text-right text-amber-600">
                          {w.yellowAlertCount}
                        </td>
                        <td className="px-4 py-2 text-right">{w.resolvedCount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <div className="p-8 text-center text-text-secondary">
                Chưa có tóm tắt cuối tuần nào
              </div>
            )}
          </Card>
        </>
      )}
    </div>
  )
}