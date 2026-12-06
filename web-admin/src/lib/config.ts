const FALLBACK_API = 'http://localhost:8080'

export const API_BASE =
  (import.meta.env.VITE_API_URL as string | undefined) || FALLBACK_API

/** Trả về URL WebSocket đầy đủ có token. Hỗ trợ wss:// khi HTTPS. */
export function buildWsUrl(path: string, token: string): string {
  const override = import.meta.env.VITE_WS_URL as string | undefined
  const base = override
    ? override.replace(/\/+$/, '')
    : (() => {
        const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
        const host = window.location.host || 'localhost:8080'
        return `${proto}//${host}`
      })()
  return `${base}${path}?token=${encodeURIComponent(token)}`
}