import { useCallback, useEffect, useState } from 'react'
import { api } from '../api'
import { STATUS_LABEL, date, money } from '../format'
import type { Booking, HotelService } from '../types'
import { ErrorNote } from './ErrorNote'

export function BookingsView({ focusId }: { focusId: number | null }) {
  const [list, setList] = useState<Booking[]>([])
  const [detail, setDetail] = useState<Booking | null>(null)
  const [services, setServices] = useState<HotelService[]>([])
  const [serviceId, setServiceId] = useState<number | ''>('')
  const [quantity, setQuantity] = useState(1)
  const [error, setError] = useState<unknown>(null)

  const reload = useCallback(() => api.bookings().then(setList).catch(setError), [])

  const open = useCallback((id: number) => {
    api.booking(id).then(setDetail).catch(setError)
  }, [])

  useEffect(() => {
    reload()
    api.services().then(setServices).catch(setError)
    if (focusId) open(focusId)
  }, [reload, open, focusId])

  async function run(action: () => Promise<Booking>) {
    setError(null)
    try {
      setDetail(await action())
      reload()
    } catch (e) {
      setError(e)
    }
  }

  return (
    <section className="layout">
      <div className="panel">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Khách</th>
              <th>Phòng</th>
              <th>Lưu trú</th>
              <th>Trạng thái</th>
              <th className="num">Tổng tiền</th>
            </tr>
          </thead>
          <tbody>
            {list.map((b) => (
              <tr key={b.id} className={detail?.id === b.id ? 'selected' : ''} onClick={() => {
                  setError(null)
                  open(b.id)
                }}>
                <td>{b.id}</td>
                <td>{b.customer.fullName}</td>
                <td>
                  {b.room.roomNo} <span className="muted">{b.room.type.name}</span>
                </td>
                <td>
                  {date(b.checkIn)} → {date(b.checkOut)}
                </td>
                <td>
                  <span className={`badge ${b.status}`}>{STATUS_LABEL[b.status]}</span>
                </td>
                <td className="num">{money(b.totalAmount)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <aside className="panel side">
        {!detail ? (
          <p className="muted">Chọn một booking để xem chi tiết.</p>
        ) : (
          <>
            <h2>
              Booking #{detail.id} <span className={`badge ${detail.status}`}>{STATUS_LABEL[detail.status]}</span>
            </h2>
            <dl>
              <dt>Khách</dt>
              <dd>
                {detail.customer.fullName} · {detail.customer.phone}
              </dd>
              <dt>Phòng</dt>
              <dd>
                {detail.room.roomNo} · {detail.room.type.name}
              </dd>
              <dt>Lưu trú</dt>
              <dd>
                {date(detail.checkIn)} → {date(detail.checkOut)} ({detail.nights} đêm)
              </dd>
            </dl>

            <h3>Dịch vụ</h3>
            {detail.services?.length ? (
              <ul className="lines">
                {detail.services.map((s) => (
                  <li key={s.serviceId}>
                    <span>
                      {s.name} × {s.quantity}
                    </span>
                    <span>{money(s.price * s.quantity)}</span>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="muted">Chưa dùng dịch vụ nào.</p>
            )}
            <div className="inline">
              <select value={serviceId} onChange={(e) => setServiceId(e.target.value ? Number(e.target.value) : '')}>
                <option value="">Thêm dịch vụ…</option>
                {services.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name} · {money(s.price)}
                  </option>
                ))}
              </select>
              <input
                type="number"
                min={1}
                value={quantity}
                onChange={(e) => setQuantity(Math.max(1, Number(e.target.value)))}
              />
              <button
                disabled={serviceId === ''}
                onClick={() => serviceId !== '' && run(() => api.addService(detail.id, serviceId, quantity))}
              >
                Thêm
              </button>
            </div>

            <p className="total">
              <span>Tổng cộng</span>
              <strong>{money(detail.totalAmount)}</strong>
            </p>

            <div className="actions">
              <button
                className="primary"
                disabled={detail.status !== 'BOOKED'}
                onClick={() => run(() => api.action(detail.id, 'check-in'))}
              >
                Nhận phòng
              </button>
              <button
                className="primary"
                disabled={detail.status !== 'CHECKED_IN'}
                onClick={() => run(() => api.action(detail.id, 'check-out'))}
              >
                Trả phòng
              </button>
              <button
                className="danger"
                disabled={detail.status !== 'BOOKED'}
                onClick={() => run(() => api.action(detail.id, 'cancel'))}
              >
                Huỷ
              </button>
            </div>
          </>
        )}
        <ErrorNote error={error} />
      </aside>
    </section>
  )
}
