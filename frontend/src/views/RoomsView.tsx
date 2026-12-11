import { useEffect, useMemo, useState } from 'react'
import { api } from '../api'
import { isoDay, money } from '../format'
import type { Customer, Room } from '../types'
import { ErrorNote } from './ErrorNote'

export function RoomsView({ onBooked }: { onBooked: (bookingId: number) => void }) {
  const [checkIn, setCheckIn] = useState(isoDay(1))
  const [checkOut, setCheckOut] = useState(isoDay(3))
  const [rooms, setRooms] = useState<Room[]>([])
  const [customers, setCustomers] = useState<Customer[]>([])
  const [selected, setSelected] = useState<Room | null>(null)
  const [customerId, setCustomerId] = useState<number | ''>('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    api.customers().then(setCustomers).catch(setError)
  }, [])

  useEffect(() => {
    if (checkOut <= checkIn) return
    api.rooms(checkIn, checkOut).then(setRooms).catch(setError)
  }, [checkIn, checkOut])

  const floors = useMemo(() => {
    const byFloor = new Map<number, Room[]>()
    rooms.forEach((r) => byFloor.set(r.floorNo, [...(byFloor.get(r.floorNo) ?? []), r]))
    return [...byFloor.entries()].sort((a, b) => b[0] - a[0])
  }, [rooms])

  const nights = Math.max(0, (Date.parse(checkOut) - Date.parse(checkIn)) / 86400000)
  const freeCount = rooms.filter((r) => r.available).length

  async function book() {
    if (!selected || customerId === '') return
    setBusy(true)
    setError(null)
    try {
      const b = await api.book({ customerId, roomId: selected.id, checkIn, checkOut })
      onBooked(b.id)
    } catch (e) {
      setError(e)
      api.rooms(checkIn, checkOut).then(setRooms).catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="layout">
      <div className="panel">
        <div className="toolbar">
          <label>
            Nhận phòng
            <input type="date" value={checkIn} onChange={(e) => {
                setCheckIn(e.target.value)
                setSelected(null)
              }} />
          </label>
          <label>
            Trả phòng
            <input type="date" value={checkOut} onChange={(e) => {
                setCheckOut(e.target.value)
                setSelected(null)
              }} />
          </label>
          <p className="muted">
            {checkOut <= checkIn ? 'Ngày trả phải sau ngày nhận' : `${nights} đêm · ${freeCount}/${rooms.length} phòng trống`}
          </p>
        </div>
        <div className="legend">
          <span className="dot free" /> Trống <span className="dot taken" /> Đã có khách{' '}
          <span className="dot maint" /> Bảo trì
        </div>
        {floors.map(([floor, list]) => (
          <div key={floor} className="floor">
            <span className="floor-no">Tầng {floor}</span>
            <div className="rooms">
              {list.map((r) => {
                const state = r.status === 'MAINTENANCE' ? 'maint' : r.available ? 'free' : 'taken'
                return (
                  <button
                    key={r.id}
                    className={`room ${state} ${selected?.id === r.id ? 'selected' : ''}`}
                    onClick={() => setSelected(r)}
                    title={r.type.name}
                  >
                    <strong>{r.roomNo}</strong>
                    <span>{r.type.name}</span>
                  </button>
                )
              })}
            </div>
          </div>
        ))}
      </div>

      <aside className="panel side">
        {!selected ? (
          <p className="muted">Chọn một phòng trên sơ đồ để đặt.</p>
        ) : (
          <>
            <h2>Phòng {selected.roomNo}</h2>
            <dl>
              <dt>Loại</dt>
              <dd>
                {selected.type.name} · tối đa {selected.type.capacity} khách
              </dd>
              <dt>Giá</dt>
              <dd>{money(selected.type.pricePerNight)} / đêm</dd>
              <dt>Tạm tính</dt>
              <dd className="big">{money(selected.type.pricePerNight * nights)}</dd>
            </dl>
            <label>
              Khách hàng
              <select value={customerId} onChange={(e) => setCustomerId(e.target.value ? Number(e.target.value) : '')}>
                <option value="">Chọn khách…</option>
                {customers.map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.fullName} · {c.phone}
                  </option>
                ))}
              </select>
            </label>
            <button className="primary" disabled={busy || customerId === ''} onClick={book}>
              {busy ? 'Đang đặt…' : 'Đặt phòng'}
            </button>
            <p className="hint">
              Gọi procedure <code>BOOK_ROOM</code>. Phòng đã có khách hoặc đang bảo trì vẫn bấm được để xem Oracle từ
              chối.
            </p>
          </>
        )}
        <ErrorNote error={error} />
      </aside>
    </section>
  )
}
