import { create } from 'zustand'
import { type MeResponse } from '../api/auth'

function base64UrlDecode(str: string): string {
  let b64 = str.replace(/-/g, '+').replace(/_/g, '/')
  while (b64.length % 4) b64 += '='
  return atob(b64)
}

function isJwtExpired(jwt: string): boolean {
  try {
    const payload = JSON.parse(base64UrlDecode(jwt.split('.')[1])) as { exp?: number }
    if (!payload.exp) return false
    return payload.exp * 1000 < Date.now() + 30_000
  } catch {
    return true
  }
}

function readInitialJwt(): string | null {
  const jwt = localStorage.getItem('jwt')
  if (!jwt) return null
  if (isJwtExpired(jwt)) {
    localStorage.removeItem('jwt')
    localStorage.removeItem('user')
    return null
  }
  return jwt
}

function readInitialUser(): MeResponse | null {
  try {
    const raw = localStorage.getItem('user')
    return raw ? (JSON.parse(raw) as MeResponse) : null
  } catch {
    return null
  }
}

interface AuthState {
  jwt: string | null
  user: MeResponse | null
  setLogin: (jwt: string, user: MeResponse) => void
  setUser: (user: MeResponse) => void
  logout: () => void
}

export const useAuthStore = create<AuthState>((set) => {
  const initialJwt = readInitialJwt()
  const initialUser = initialJwt ? readInitialUser() : null

  return {
    jwt: initialJwt,
    user: initialUser,
    setLogin: (jwt, user) => {
      localStorage.setItem('jwt', jwt)
      localStorage.setItem('user', JSON.stringify(user))
      set({ jwt, user })
    },
    setUser: (user) => {
      localStorage.setItem('user', JSON.stringify(user))
      set({ user })
    },
    logout: () => {
      localStorage.removeItem('jwt')
      localStorage.removeItem('user')
      set({ jwt: null, user: null })
    },
  }
})