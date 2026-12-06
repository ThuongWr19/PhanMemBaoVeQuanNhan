import { useEffect, useRef } from 'react'
import { buildWsUrl } from '../lib/config'

export interface WsPayload {
  type: string
  alertId: number
  severity?: string
  eventType?: string
  domain?: string | null
  soldierName?: string
  serviceNumber?: string
  unitName?: string
  deviceModel?: string
  occurredAt?: string
  originalCb1?: string
  reason?: string
}

interface Options {
  token: string | null
  onMessage: (payload: WsPayload) => void
  onStatusChange?: (connected: boolean) => void
}

/**
 * WebSocket tới /ws/alerts với reconnect exponential backoff
 * (1s, 2s, 4s, 8s, 16s, 30s max).
 */
export function useAlertWebSocket({ token, onMessage, onStatusChange }: Options) {
  const onMessageRef = useRef(onMessage)
  const onStatusRef = useRef(onStatusChange)
  useEffect(() => { onMessageRef.current = onMessage }, [onMessage])
  useEffect(() => { onStatusRef.current = onStatusChange }, [onStatusChange])

  useEffect(() => {
    if (!token) return

    let ws: WebSocket | null = null
    let closed = false
    let attempts = 0
    let timer: ReturnType<typeof setTimeout> | null = null

    const connect = () => {
      if (closed) return
      ws = new WebSocket(buildWsUrl('/ws/alerts', token))

      ws.onopen = () => {
        attempts = 0
        onStatusRef.current?.(true)
      }

      ws.onmessage = (ev) => {
        try {
          onMessageRef.current(JSON.parse(ev.data) as WsPayload)
        } catch {
          /* bỏ qua message không phải JSON */
        }
      }

      ws.onclose = () => {
        onStatusRef.current?.(false)
        if (closed) return
        const delay = Math.min(30_000, 1_000 * 2 ** attempts)
        attempts += 1
        timer = setTimeout(connect, delay)
      }

      ws.onerror = () => { ws?.close() }
    }

    connect()

    return () => {
      closed = true
      if (timer) clearTimeout(timer)
      ws?.close()
    }
  }, [token])
}