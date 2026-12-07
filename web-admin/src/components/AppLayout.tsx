import { useState } from 'react'
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuthStore } from '../store/authStore'
import Button from './ui/Button'

const NAV_ITEMS = [
  { key: '/registrations', label: 'Duyệt đăng ký' },
  { key: '/blocklist', label: 'Duyệt blocklist' },
  { key: '/alerts', label: 'Cảnh báo vi phạm' },
  { key: '/', label: 'Tổng quan' },
]

interface NavListProps {
  pathname: string
  onClick?: () => void
}

function NavList({ pathname, onClick }: NavListProps) {
  return (
    <nav className="p-3 space-y-1">
      {NAV_ITEMS.map((it) => {
        const active = pathname === it.key
        return (
          <Link
            key={it.key}
            to={it.key}
            onClick={onClick}
            className={`block px-3 py-2 rounded-lg text-sm transition-colors ${
              active
                ? 'bg-emerald-50 text-emerald-700 font-medium'
                : 'text-slate-700 hover:bg-slate-50'
            }`}
          >
            {it.label}
          </Link>
        )
      })}
    </nav>
  )
}

export default function AppLayout() {
  const nav = useNavigate()
  const loc = useLocation()
  const { user, logout } = useAuthStore()
  const [drawerOpen, setDrawerOpen] = useState(false)

  const handleLogout = () => {
    logout()
    nav('/login', { replace: true })
  }

  const closeDrawer = () => setDrawerOpen(false)

  return (
    <div className="min-h-screen bg-slate-50">
      {/* Top header */}
      <header className="sticky top-0 z-30 bg-white border-b border-slate-200">
        <div className="flex items-center justify-between h-14 px-4">
          <div className="flex items-center gap-3">
            <button
              onClick={() => setDrawerOpen(true)}
              className="lg:hidden p-1.5 rounded-lg hover:bg-slate-100"
              aria-label="Mở menu"
            >
              <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 6h16M4 12h16M4 18h16" />
              </svg>
            </button>
            <span className="font-semibold text-emerald-700 tracking-tight">BẢO VỆ QUÂN NHÂN</span>
          </div>
          <div className="flex items-center gap-3">
            <span className="hidden sm:block text-sm text-slate-600">
              {user?.fullName} · <span className="text-slate-400">{user?.role}</span>
            </span>
            <Button variant="secondary" size="sm" onClick={handleLogout}>
              Đăng xuất
            </Button>
          </div>
        </div>
      </header>

      {/* Mobile drawer */}
      {drawerOpen && (
        <div className="fixed inset-0 z-40 lg:hidden">
          <div className="absolute inset-0 bg-slate-900/50" onClick={closeDrawer} />
          <aside className="relative w-64 h-full bg-white shadow-xl">
            <div className="flex items-center justify-between px-4 h-14 border-b border-slate-200">
              <span className="font-semibold text-emerald-700">MENU</span>
              <button onClick={closeDrawer} className="p-1.5 rounded-lg hover:bg-slate-100" aria-label="Đóng">
                <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
                </svg>
              </button>
            </div>
            <NavList pathname={loc.pathname} onClick={closeDrawer} />
          </aside>
        </div>
      )}

      {/* Content + Desktop sidebar */}
      <div className="flex">
        <aside className="hidden lg:block w-60 shrink-0 border-r border-slate-200 bg-white min-h-[calc(100vh-3.5rem)]">
          <NavList pathname={loc.pathname} />
        </aside>
        <main className="flex-1 p-4 sm:p-6 min-w-0">
          <Outlet />
        </main>
      </div>
    </div>
  )
}