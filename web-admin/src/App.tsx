import { useEffect, useState } from 'react'

const API = import.meta.env.VITE_API_BASE || 'http://localhost:8080'

interface Health {
  status: string
  service: string
}

export default function App() {
  const [health, setHealth] = useState<Health | null>(null)
  const [error, setError] = useState<string>('')

  useEffect(() => {
    fetch(`${API}/api/health`)
      .then((r) => r.json())
      .then(setHealth)
      .catch((e) => setError(e.message))
  }, [])

  return (
    <div style={{ padding: 40, fontFamily: 'sans-serif' }}>
      <h1>Quan ly dien thoai quan nhan</h1>
      {error && <p style={{ color: 'red' }}>Loi: {error}</p>}
      {!health && !error && <p>Dang ket noi backend...</p>}
      {health && (
        <div style={{ padding: 16, background: '#e8f5e9', borderRadius: 8 }}>
          <p>✅ Backend: <b>{health.service}</b></p>
          <p>Trang thai: <b>{health.status}</b></p>
        </div>
      )}
    </div>
  )
}