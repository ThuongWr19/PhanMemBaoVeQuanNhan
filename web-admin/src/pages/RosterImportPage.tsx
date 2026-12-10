import { useState } from 'react'
import { rosterApi, type RosterPreview } from '../api/roster'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'

export default function RosterImportPage() {
  const [file, setFile] = useState<File | null>(null)
  const [preview, setPreview] = useState<RosterPreview | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [done, setDone] = useState(false)

  const onUpload = async () => {
    if (!file) return
    setBusy(true)
    setError(null)
    setDone(false)
    try {
      setPreview(await rosterApi.upload(file))
    } catch (e) {
      const err = e as { response?: { data?: { message?: string } } }
      setError(err.response?.data?.message || 'Không đọc được file Excel')
      setPreview(null)
    } finally {
      setBusy(false)
    }
  }

  const onConfirm = async () => {
    if (!preview) return
    setBusy(true)
    setError(null)
    try {
      setPreview(await rosterApi.confirm(preview.importId))
      setDone(true)
    } catch (e) {
      const err = e as { response?: { data?: { message?: string } } }
      setError(err.response?.data?.message || 'Không xác nhận được')
    } finally {
      setBusy(false)
    }
  }

  const canConfirm = !!preview && preview.status === 'PENDING' && preview.errorRows === 0

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Nhập quân số Excel</h1>
        <p className="text-olive-100 text-sm mt-1">
          Mẫu: STT · Số hiệu quân nhân · Họ và tên · Ngày sinh · Cấp bậc · Chức vụ · Mã đơn vị · Số điện thoại
        </p>
      </div>

      <Card title="1. Chọn file quân số">
        <div className="flex flex-wrap items-center gap-3">
          <input
            type="file"
            accept=".xlsx,.xls"
            onChange={(e) => {
              setFile(e.target.files?.[0] ?? null)
              setPreview(null)
              setDone(false)
              setError(null)
            }}
            className="text-sm"
          />
          <Button onClick={onUpload} loading={busy} disabled={!file}>
            Tải lên và xem trước
          </Button>
        </div>
        {error && (
          <div className="mt-3 p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
            {error}
          </div>
        )}
        {done && (
          <div className="mt-3 p-3 bg-olive-50 border border-olive-100 rounded-lg text-sm text-olive-700">
            Đã nhập quân số thành công. Vào mục <b>Rà soát cài đặt</b> để xem người chưa cài.
          </div>
        )}
      </Card>

      {preview && (
        <>
          <Card title="2. Kết quả kiểm tra">
            <div className="flex flex-wrap gap-2 mb-3">
              <Badge color="blue">Tổng: {preview.totalRows}</Badge>
              <Badge color={preview.errorRows > 0 ? 'red' : 'olive'}>Lỗi: {preview.errorRows}</Badge>
              <Badge color="olive">Mới: {preview.newCount}</Badge>
              <Badge color="amber">Đổi đơn vị: {preview.unitChangedCount}</Badge>
              <Badge color="gray">Ra khỏi quân số: {preview.removedCount}</Badge>
              <Badge color={preview.status === 'CONFIRMED' ? 'olive' : 'blue'}>{preview.status}</Badge>
            </div>

            <div className="overflow-x-auto max-h-[420px] overflow-y-auto border border-border-subtle rounded-lg">
              <table className="w-full text-sm">
                <thead className="bg-olive-50 text-olive-700 sticky top-0">
                  <tr>
                    <th className="text-left px-3 py-2">Dòng</th>
                    <th className="text-left px-3 py-2">Số hiệu</th>
                    <th className="text-left px-3 py-2">Họ tên</th>
                    <th className="text-left px-3 py-2">Ngày sinh</th>
                    <th className="text-left px-3 py-2">Đơn vị</th>
                    <th className="text-left px-3 py-2">Lỗi</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border-subtle">
                  {preview.rows.map((r) => (
                    <tr key={r.rowNo} className={r.error ? 'bg-red-50' : ''}>
                      <td className="px-3 py-2 text-text-secondary">{r.rowNo}</td>
                      <td className="px-3 py-2 font-mono text-xs">{r.serviceNumber || '—'}</td>
                      <td className="px-3 py-2">{r.fullName || '—'}</td>
                      <td className="px-3 py-2">{r.birthDate || '—'}</td>
                      <td className="px-3 py-2">{r.unitCode || '—'}</td>
                      <td className="px-3 py-2 text-red-700 text-xs">{r.error || ''}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mt-4 flex gap-2">
              <Button onClick={onConfirm} loading={busy} disabled={!canConfirm}>
                3. Xác nhận nhập quân số
              </Button>
              {preview.errorRows > 0 && (
                <span className="text-sm text-red-700 self-center">
                  Cần sửa hết dòng lỗi trong file trước khi xác nhận.
                </span>
              )}
            </div>
          </Card>
        </>
      )}
    </div>
  )
}