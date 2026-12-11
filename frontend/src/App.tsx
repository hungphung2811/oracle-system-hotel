import { useEffect, useState } from 'react'
import { auth, setUnauthorizedHandler } from './api'
import { ROLE_LABEL } from './format'
import type { Me } from './types'
import { BookingsView } from './views/BookingsView'
import { CustomersView } from './views/CustomersView'
import { LoginView } from './views/LoginView'
import { PasswordDialog } from './views/PasswordDialog'
import { RoomsView } from './views/RoomsView'
import { CustomersAdmin, RoomTypesAdmin, RoomsAdmin, ServicesAdmin } from './views/admin/CatalogAdmin'
import { DashboardView } from './views/admin/DashboardView'
import { UsersAdmin } from './views/admin/UsersAdmin'

type Tab = 'rooms' | 'bookings' | 'customers' | 'dashboard' | 'room-types' | 'room-admin' | 'services' | 'users'

const DESK_TABS: { id: Tab; label: string }[] = [
  { id: 'rooms', label: 'Sơ đồ phòng' },
  { id: 'bookings', label: 'Đặt phòng' },
  { id: 'customers', label: 'Khách hàng' },
]

const ADMIN_TABS: { id: Tab; label: string }[] = [
  { id: 'dashboard', label: 'Tổng quan' },
  { id: 'room-types', label: 'Loại phòng' },
  { id: 'room-admin', label: 'Phòng' },
  { id: 'services', label: 'Dịch vụ' },
  { id: 'users', label: 'Tài khoản' },
]

export default function App() {
  // undefined: đang kiểm tra phiên; null: chưa đăng nhập.
  const [me, setMe] = useState<Me | null | undefined>(undefined)

  useEffect(() => {
    setUnauthorizedHandler(() => setMe(null))
    auth.me().then(setMe).catch(() => setMe(null))
  }, [])

  if (me === undefined) return null
  if (me === null) return <LoginView onLogin={setMe} />
  // key: đổi người dùng thì dựng lại toàn bộ, không giữ tab hay dữ liệu của phiên trước.
  return <Workspace key={me.id} me={me} onLogout={() => setMe(null)} />
}

function Workspace({ me, onLogout }: { me: Me; onLogout: () => void }) {
  const isAdmin = me.role === 'ADMIN'
  const [tab, setTab] = useState<Tab>(isAdmin ? 'dashboard' : 'rooms')
  // Sau khi đặt phòng xong thì mở ngay booking vừa tạo ở tab Đặt phòng.
  const [focusBooking, setFocusBooking] = useState<number | null>(null)
  const [changingPassword, setChangingPassword] = useState(false)

  async function logout() {
    await auth.logout().catch(() => {})
    onLogout()
  }

  const tabButton = (t: { id: Tab; label: string }) => (
    <button key={t.id} className={tab === t.id ? 'active' : ''} onClick={() => setTab(t.id)}>
      {t.label}
    </button>
  )

  return (
    <div className="shell">
      <header className="topbar">
        <div className="brand">
          <span className="brand-mark">H</span>
          <div>
            <strong>Lễ tân khách sạn</strong>
            <small>Minh hoạ Spring Boot + Oracle PL/SQL</small>
          </div>
        </div>
        <div className="account">
          <span>
            {me.fullName} <small className="muted">· {ROLE_LABEL[me.role]}</small>
          </span>
          <button onClick={() => setChangingPassword(true)}>Đổi mật khẩu</button>
          <button onClick={logout}>Đăng xuất</button>
        </div>
      </header>
      <nav className="navbar">
        <div className="tabs">{DESK_TABS.map(tabButton)}</div>
        {isAdmin && (
          <div className="tabs admin-tabs">
            <span className="tabs-label">Quản trị</span>
            {ADMIN_TABS.map(tabButton)}
          </div>
        )}
      </nav>
      <main>
        {tab === 'rooms' && (
          <RoomsView
            onBooked={(id) => {
              setFocusBooking(id)
              setTab('bookings')
            }}
          />
        )}
        {tab === 'bookings' && <BookingsView focusId={focusBooking} />}
        {tab === 'customers' && (isAdmin ? <CustomersAdmin /> : <CustomersView />)}
        {isAdmin && tab === 'dashboard' && <DashboardView />}
        {isAdmin && tab === 'room-types' && <RoomTypesAdmin />}
        {isAdmin && tab === 'room-admin' && <RoomsAdmin />}
        {isAdmin && tab === 'services' && <ServicesAdmin />}
        {isAdmin && tab === 'users' && <UsersAdmin me={me} />}
      </main>
      {changingPassword && <PasswordDialog onClose={() => setChangingPassword(false)} />}
    </div>
  )
}
