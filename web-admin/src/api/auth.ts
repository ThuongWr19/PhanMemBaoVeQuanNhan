import { api } from './client'

export interface LoginRequest { username: string; password: string }
export interface LoginResponse {
  sessionToken: string
  otpRequired: boolean
  otpExpiresInSeconds: number
  devOtpCode: string | null
}
export interface OtpVerifyResponse {
  accessToken: string
  tokenType: string
  expiresInSeconds: number
  role: string
  fullName: string
  mustChangePassword: boolean
}
export interface MeResponse {
  id: number
  username: string
  fullName: string
  rank: string | null
  position: string | null
  role: string
  unitId: number | null
}

export const authApi = {
  login: (body: LoginRequest) => api.post<LoginResponse>('/api/auth/login', body).then(r => r.data),
  verifyOtp: (sessionToken: string, otp: string) =>
    api.post<OtpVerifyResponse>('/api/auth/otp', { sessionToken, otp }).then(r => r.data),
  me: () => api.get<MeResponse>('/api/auth/me').then(r => r.data),
}