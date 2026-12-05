import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { authApi } from '../api/auth'
import { useAuthStore } from '../store/authStore'
import Button from '../components/ui/Button'
import Input from '../components/ui/Input'

export default function Login() {
  const nav = useNavigate()
  const setLogin = useAuthStore((s) => s.setLogin)

  const [step, setStep] = useState<1 | 2>(1)
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [sessionToken, setSessionToken] = useState('')
  const [devOtp, setDevOtp] = useState<string | null>(null)
  const [otp, setOtp] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const onLogin = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    setLoading(true)
    try {
      const res = await authApi.login({ username, password })
      setSessionToken(res.sessionToken)
      setDevOtp(res.devOtpCode)
      setStep(2)
    } catch (err) {
      const e2 = err as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'Đăng nhập thất bại')
    } finally {
      setLoading(false)
    }
  }

  const onOtp = async (e: FormEvent) => {
    e.preventDefault()
    setError(null)
    setLoading(true)
    try {
      const res = await authApi.verifyOtp(sessionToken, otp)
      localStorage.setItem('jwt', res.accessToken)
      const user = await authApi.me()
      setLogin(res.accessToken, user)
      nav('/registrations', { replace: true })
    } catch (err) {
      localStorage.removeItem('jwt')
      const e2 = err as { response?: { data?: { message?: string } } }
      setError(e2.response?.data?.message || 'OTP sai hoặc đã hết hạn')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-slate-100 to-slate-200 p-4">
      <div className="w-full max-w-sm bg-white rounded-2xl shadow-lg p-6 sm:p-8">
        <div className="text-center mb-6">
          <div className="text-2xl font-bold text-emerald-700 mb-1">BẢO VỆ QUÂN NHÂN</div>
          <div className="text-sm text-slate-500">Hệ thống quản trị cán bộ</div>
        </div>

        {error && (
          <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded-lg text-sm text-red-700">
            {error}
          </div>
        )}

        {step === 1 && (
          <form onSubmit={onLogin} className="space-y-4">
            <Input
              label="Tài khoản"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              autoComplete="username"
              autoFocus
              required
            />
            <Input
              label="Mật khẩu"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              required
            />
            <Button type="submit" loading={loading} className="w-full">
              Đăng nhập
            </Button>
          </form>
        )}

        {step === 2 && (
          <form onSubmit={onOtp} className="space-y-4">
            <div className="text-sm text-slate-600">
              Tài khoản: <span className="font-medium text-slate-900">{username}</span>
            </div>
            {devOtp && (
              <div className="p-3 bg-amber-50 border border-amber-200 rounded-lg text-sm text-amber-800">
                Mã OTP (dev): <span className="font-mono font-bold">{devOtp}</span>
              </div>
            )}
            <Input
              label="Mã OTP (6 số)"
              inputMode="numeric"
              maxLength={6}
              value={otp}
              onChange={(e) => setOtp(e.target.value.replace(/\D/g, ''))}
              autoFocus
              required
            />
            <Button type="submit" loading={loading} disabled={otp.length !== 6} className="w-full">
              Xác nhận
            </Button>
            <Button
              type="button"
              variant="secondary"
              onClick={() => {
                setStep(1)
                setOtp('')
                setError(null)
              }}
              className="w-full"
            >
              Quay lại
            </Button>
          </form>
        )}
      </div>
    </div>
  )
}