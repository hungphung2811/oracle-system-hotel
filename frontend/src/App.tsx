import { useState } from 'react'
import { BookingsView } from './views/BookingsView'
import { CustomersView } from './views/CustomersView'
import { RoomsView } from './views/RoomsView'

type Tab = 'rooms' | 'bookings' | 'customers'

const TABS: { id: Tab; label: string }[] = [
  { id: 'rooms', label: 'Sơ đồ phòng' },
  { id: 'bookings', label: 'Đặt phòng' },
  { id: 'customers', label: 'Khách hàng' },
]

export default function App() {
  const [tab, setTab] = useState<Tab>('rooms')
  // Sau khi đặt phòng xong thì mở ngay booking vừa tạo ở tab Đặt phòng.
  const [focusBooking, setFocusBooking] = useState<number | null>(null)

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
        <nav className="tabs">
          {TABS.map((t) => (
            <button key={t.id} className={tab === t.id ? 'active' : ''} onClick={() => setTab(t.id)}>
              {t.label}
            </button>
          ))}
        </nav>
      </header>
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
        {tab === 'customers' && <CustomersView />}
      </main>
    </div>
  )
}
