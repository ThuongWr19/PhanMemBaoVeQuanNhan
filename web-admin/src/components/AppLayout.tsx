import { useState } from 'react'
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuthStore } from '../store/authStore'
import Button from './ui/Button'

const NAV_ITEMS = [
  { key: '/', label: 'Tổng quan', icon: '📊' },
  { key: '/registrations', label: 'Duyệt đăng ký', icon: '✓' },
  { key: '/coverage', label: 'Rà soát cài đặt', icon: '🔍' },
  { key: '/blocklist', label: 'Danh sách chặn', icon: '🚫' },
  { key: '/alerts', label: 'Cảnh báo vi phạm', icon: '⚠' },
  { key: '/roster', label: 'Quân số Excel', icon: '📋' },
  { key: '/violations', label: 'Danh sách vi phạm' },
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
            className={`flex items-center gap-2 px-3 py-2 rounded-lg text-sm transition-colors ${
              active
                ? 'bg-olive-700 text-white font-medium'
                : 'text-text-primary hover:bg-olive-50'
            }`}
          >
            <span>{it.icon}</span>
            <span>{it.label}</span>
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
    <div className="min-h-screen bg-bg-warm">
      {/* Top header - Olive theme */}
      <header className="sticky top-0 z-30 bg-olive-950 border-b border-olive-700">
        <div className="flex items-center justify-between h-14 px-4">
          <div className="flex items-center gap-3">
            <button
              onClick={() => setDrawerOpen(true)}
              className="lg:hidden p-1.5 rounded-lg hover:bg-olive-700 text-white"
              aria-label="Mở menu"
            >
              <svg className="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M4 6h16M4 12h16M4 18h16" />
              </svg>
            </button>
            <span className="font-bold text-white tracking-tight text-lg">
              BẢO VỆ QUÂN NHÂN
            </span>
          </div>

          <div className="flex items-center gap-3">
            <span className="hidden sm:block text-sm text-olive-100">
              {user?.fullName} · <span className="text-olive-100/70">{user?.role}</span>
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
          <div className="absolute inset-0 bg-olive-950/50" onClick={closeDrawer} />
          <aside className="relative w-64 h-full bg-white shadow-xl">
            <div className="flex items-center justify-between px-4 h-14 border-b border-border-subtle">
              <span className="font-semibold text-olive-700">MENU</span>
              <button onClick={closeDrawer} className="p-1.5 rounded-lg hover:bg-olive-50" aria-label="Đóng">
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
        <aside className="hidden lg:block w-60 shrink-0 border-r border-border-subtle bg-white min-h-[calc(100vh-3.5rem)]">
          <NavList pathname={loc.pathname} />
        </aside>
        <main className="flex-1 p-4 sm:p-6 min-w-0">
          <Outlet />
        </main>
      </div>
    </div>
  )
}