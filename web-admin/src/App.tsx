import { type ReactElement, useEffect } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import Login from './pages/Login'
import AppLayout from './components/AppLayout'
import RegistrationList from './pages/RegistrationList'
import BlocklistPage from './pages/BlocklistPage'
import AlertDashboard from './pages/AlertDashboard'
import CoveragePage from './pages/CoveragePage'
import Dashboard from './pages/Dashboard'
import { useAuthStore } from './store/authStore'
import { authApi } from './api/auth'
import Spinner from './components/ui/Spinner'
import ViolationList from './pages/ViolationList'
import SoldierDetailPage from './pages/SoldierDetailPage'

function RequireAuth({ children }: { children: ReactElement }) {
  const jwt = useAuthStore((s) => s.jwt)
  const user = useAuthStore((s) => s.user)
  const setUser = useAuthStore((s) => s.setUser)
  const logout = useAuthStore((s) => s.logout)
  const needsHydration = !!jwt && !user

  useEffect(() => {
    if (!needsHydration) return
    let cancelled = false
    authApi.me()
      .then((u) => { if (!cancelled) setUser(u) })
      .catch(() => { if (!cancelled) logout() })
    return () => { cancelled = true }
  }, [needsHydration, setUser, logout])

  if (!jwt) return <Navigate to="/login" replace />
  if (needsHydration) {
    return (
      <div className="min-h-screen flex items-center justify-center">
        <Spinner size="lg" />
      </div>
    )
  }
  return children
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route
          element={
            <RequireAuth>
              <AppLayout />
            </RequireAuth>
          }
        >
          <Route path="/" element={<Dashboard />} />
          <Route path="/registrations" element={<RegistrationList />} />
          <Route path="/coverage" element={<CoveragePage />} />
          <Route path="/blocklist" element={<BlocklistPage />} />
          <Route path="/alerts" element={<AlertDashboard />} />
          <Route path="/violations" element={<ViolationList />} />
          <Route path="/soldiers/:id" element={<SoldierDetailPage />} />
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  )
}