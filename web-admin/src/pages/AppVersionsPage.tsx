import { useEffect, useState, type FormEvent } from 'react'
import { appVersionApi, type AppVersionItem } from '../api/appversion'
import Badge from '../components/ui/Badge'
import Button from '../components/ui/Button'
import Card from '../components/ui/Card'
import Spinner from '../components/ui/Spinner'
import { formatDateTime } from '../lib/labels'

export default function AppVersionsPage() {
  // Derived Fetch State
  const [fetchState, setFetchState] = useState<{ items: AppVersionItem[] } | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [msg, setMsg] = useState<string | null>(null)
  
  const [form, setForm] = useState({
    versionCode: '',
    versionName: '',
    releaseNote: '',
    mandatory: false,
  })
  const [file, setFile] = useState<File | null>(null)

  // loading suy ra từ việc fetchState chưa được khởi tạo
  const loading = fetchState === null
  const items = fetchState?.items ?? []

  // Inline effect: không có setState đồng bộ trong body effect
  useEffect(() => {
    let ignore = false
    appVersionApi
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

  const onUpload = async (e: FormEvent) => {
    e.preventDefault()
    if (!file) {
      setError('Chưa chọn file APK')
      return
    }
    setBusy(true)
    setError(null)
    setMsg(null)
    try {
      const fd = new FormData()
      fd.append('versionCode', form.versionCode)
      fd.append('versionName', form.versionName)
      fd.append('releaseNote', form.releaseNote)
      fd.append('mandatory', String(form.mandatory))
      fd.append('file', file)
      
      await appVersionApi.upload(fd)
      setMsg('Đã phát hành phiên bản mới')
      setForm({ versionCode: '', versionName: '', releaseNote: '', mandatory: false })
      setFile(null)

      // Tải lại danh sách sau khi upload thành công
      const data = await appVersionApi.list()
      setFetchState({ items: data })
    } catch (er) {
      const e2 = er as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Upload thất bại')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="bg-olive-950 rounded-xl p-6 text-white">
        <h1 className="text-xl font-semibold">Phiên bản ứng dụng</h1>
        <p className="text-olive-100 text-sm mt-1">
          Phát hành APK để máy quân nhân cập nhật.
        </p>
      </div>

      <Card title="Phát hành phiên bản mới">
        <form
          onSubmit={onUpload}
          className="grid grid-cols-1 md:grid-cols-5 gap-3 items-end"
        >
          <input
            type="number"
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg"
            placeholder="versionCode (vd 101)"
            value={form.versionCode}
            onChange={(e) => setForm({ ...form, versionCode: e.target.value })}
            required
          />
          <input
            className="px-3 py-2 text-sm border border-border-subtle rounded-lg"
            placeholder="versionName (vd 1.1.0)"
            value={form.versionName}
            onChange={(e) => setForm({ ...form, versionName: e.target.value })}
            required
          />
          <input
            className="md:col-span-2 px-3 py-2 text-sm border border-border-subtle rounded-lg"
            placeholder="Ghi chú phát hành"
            value={form.releaseNote}
            onChange={(e) => setForm({ ...form, releaseNote: e.target.value })}
          />
          <label className="flex items-center gap-2 text-sm">
            <input
              type="checkbox"
              checked={form.mandatory}
              onChange={(e) => setForm({ ...form, mandatory: e.target.checked })}
            />
            Bắt buộc cập nhật
          </label>
          <input
            type="file"
            accept=".apk"
            className="md:col-span-4 text-sm"
            onChange={(e) => setFile(e.target.files?.[0] ?? null)}
            required
          />
          <Button type="submit" loading={busy}>
            Tải lên và phát hành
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

      <Card className="overflow-hidden">
        {loading ? (
          <div className="p-10 flex justify-center">
            <Spinner size="lg" />
          </div>
        ) : items.length === 0 ? (
          <div className="p-10 text-center text-text-secondary">
            Chưa có phiên bản nào
          </div>
        ) : (
          <table className="w-full text-sm">
            <thead className="bg-olive-50 text-olive-700">
              <tr>
                <th className="text-left px-4 py-3 font-medium">Code</th>
                <th className="text-left px-4 py-3 font-medium">Tên phiên bản</th>
                <th className="text-left px-4 py-3 font-medium">Bắt buộc</th>
                <th className="text-left px-4 py-3 font-medium">Ngày phát hành</th>
                <th className="text-left px-4 py-3 font-medium">Tải xuống</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border-subtle">
              {items.map((v) => (
                <tr key={v.id}>
                  <td className="px-4 py-3 font-mono">{v.versionCode}</td>
                  <td className="px-4 py-3 font-medium">{v.versionName}</td>
                  <td className="px-4 py-3">
                    {v.mandatory ? (
                      <Badge color="red">Bắt buộc</Badge>
                    ) : (
                      <Badge color="gray">Tùy chọn</Badge>
                    )}
                  </td>
                  <td className="px-4 py-3 text-xs text-text-secondary">
                    {formatDateTime(v.publishedAt)}
                  </td>
                  <td className="px-4 py-3">
                    <a
                      className="text-olive-700 underline text-xs"
                      href={v.fileUrl}
                      target="_blank"
                      rel="noreferrer"
                    >
                      Tải APK
                    </a>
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