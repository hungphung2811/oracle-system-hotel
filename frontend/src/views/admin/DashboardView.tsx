import { useEffect, useState } from 'react'
import { admin } from '../../api'
import { money } from '../../format'
import type { Dashboard } from '../../types'
import { ErrorNote } from '../ErrorNote'

/** "2026-07" -> "T7/2026" */
const monthLabel = (m: string) => `T${Number(m.slice(5))}/${m.slice(0, 4)}`

/** Số gọn cho trục: 0, 500 N, 2 Tr, 1,5 Tỷ. */
function compact(n: number) {
  if (n >= 1e9) return `${+(n / 1e9).toFixed(1)} tỷ`.replace('.', ',')
  if (n >= 1e6) return `${+(n / 1e6).toFixed(1)} tr`.replace('.', ',')
  if (n >= 1e3) return `${+(n / 1e3).toFixed(0)} N`
  return String(n)
}

/** Mốc trục y tròn: 1, 2, 2.5 hoặc 5 nhân luỹ thừa 10, đủ phủ giá trị lớn nhất. */
function ticks(max: number, count = 4) {
  if (max <= 0) return [0, 1]
  const raw = max / count
  const pow = 10 ** Math.floor(Math.log10(raw))
  const step = [1, 2, 2.5, 5, 10].map((m) => m * pow).find((s) => s >= raw) ?? raw
  const top = Math.ceil(max / step) * step
  return Array.from({ length: Math.round(top / step) + 1 }, (_, i) => i * step)
}

export function DashboardView() {
  const [data, setData] = useState<Dashboard | null>(null)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    admin.dashboard().then(setData).catch(setError)
  }, [])

  if (!data) return <ErrorNote error={error} />
  const s = data.summary
  const sellable = s.roomsTotal - s.roomsMaintenance
  const occupancy = sellable > 0 ? Math.round((s.roomsOccupiedToday / sellable) * 100) : 0

  return (
    <div className="dashboard">
      <section className="tiles">
        <Tile label="Công suất phòng hôm nay" value={`${occupancy}%`} note={`${s.roomsOccupiedToday}/${sellable} phòng có khách`} />
        <Tile label="Doanh thu tháng này" value={money(s.revenueThisMonth)} note="Booking đã trả phòng trong tháng" />
        <Tile label="Khách đến hôm nay" value={s.arrivalsToday} note={`${s.departuresToday} khách trả phòng hôm nay`} />
        <Tile label="Booking đang chờ" value={s.bookingsBooked} note={`${s.bookingsCheckedIn} booking đang ở`} />
        <Tile label="Khách hàng" value={s.customersTotal} note="Tổng số hồ sơ" />
        <Tile label="Phòng bảo trì" value={s.roomsMaintenance} note={`Trên tổng ${s.roomsTotal} phòng`} />
      </section>
      <section className="layout even">
        <RevenueChart data={data.revenue} />
        <RoomTypeTable data={data.roomTypes} />
      </section>
    </div>
  )
}

function Tile({ label, value, note }: { label: string; value: string | number; note: string }) {
  return (
    <div className="panel tile">
      <span className="muted">{label}</span>
      <strong>{value}</strong>
      <small className="muted">{note}</small>
    </div>
  )
}

const W = 520
const H = 240
const PAD = { top: 24, right: 12, bottom: 28, left: 52 }
const BAR = 24

/** Đường viền cột: bo 4px ở đầu dữ liệu, vuông ở đáy. */
function columnPath(x: number, y: number, w: number, h: number) {
  const r = Math.min(4, h, w / 2)
  return `M${x},${y + h}V${y + r}Q${x},${y} ${x + r},${y}H${x + w - r}Q${x + w},${y} ${x + w},${y + r}V${y + h}Z`
}

function RevenueChart({ data }: { data: Dashboard['revenue'] }) {
  const [hover, setHover] = useState<number | null>(null)
  const [asTable, setAsTable] = useState(false)
  const yTicks = ticks(Math.max(...data.map((d) => d.revenue), 0))
  const top = yTicks[yTicks.length - 1]
  const plotW = W - PAD.left - PAD.right
  const plotH = H - PAD.top - PAD.bottom
  const band = plotW / Math.max(data.length, 1)
  const y = (v: number) => PAD.top + plotH - (v / top) * plotH
  const last = data.length - 1

  return (
    <div className="panel">
      <div className="panel-head">
        <div>
          <h2>Doanh thu 6 tháng</h2>
          <p className="muted small">Tổng tiền booking đã trả phòng, tính theo tháng trả phòng</p>
        </div>
        <button onClick={() => setAsTable(!asTable)}>{asTable ? 'Xem biểu đồ' : 'Xem bảng'}</button>
      </div>
      {asTable ? (
        <table>
          <thead>
            <tr>
              <th>Tháng</th>
              <th className="num">Booking</th>
              <th className="num">Doanh thu</th>
            </tr>
          </thead>
          <tbody>
            {data.map((d) => (
              <tr key={d.month}>
                <td>{monthLabel(d.month)}</td>
                <td className="num">{d.bookings}</td>
                <td className="num">{money(d.revenue)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <div className="chart">
          <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label="Biểu đồ cột doanh thu theo tháng">
            {yTicks.map((t) => (
              <g key={t}>
                <line x1={PAD.left} x2={W - PAD.right} y1={y(t)} y2={y(t)} className="grid" />
                <text x={PAD.left - 8} y={y(t)} className="tick" textAnchor="end" dominantBaseline="middle">
                  {compact(t)}
                </text>
              </g>
            ))}
            {data.map((d, i) => {
              const cx = PAD.left + band * i + band / 2
              const h = y(0) - y(d.revenue)
              return (
                <g key={d.month} onMouseEnter={() => setHover(i)} onMouseLeave={() => setHover(null)}>
                  {/* Vùng bắt chuột phủ cả dải, lớn hơn cột */}
                  <rect x={cx - band / 2} y={PAD.top} width={band} height={plotH} fill="transparent" />
                  {h > 0 && (
                    <path
                      d={columnPath(cx - BAR / 2, y(d.revenue), BAR, h)}
                      className={`bar ${hover !== null && hover !== i ? 'dim' : ''}`}
                    />
                  )}
                  <text x={cx} y={H - 8} className="tick" textAnchor="middle">
                    {monthLabel(d.month)}
                  </text>
                  {i === last && d.revenue > 0 && (
                    <text x={cx} y={y(d.revenue) - 6} className="value" textAnchor="middle">
                      {compact(d.revenue)}
                    </text>
                  )}
                </g>
              )
            })}
          </svg>
          {hover !== null && (
            <div
              className="tooltip"
              style={{ left: `${((PAD.left + band * hover + band / 2) / W) * 100}%`, top: `${(y(data[hover].revenue) / H) * 100}%` }}
            >
              <strong>{monthLabel(data[hover].month)}</strong>
              <span>{money(data[hover].revenue)}</span>
              <span className="muted">{data[hover].bookings} booking trả phòng</span>
            </div>
          )}
        </div>
      )}
    </div>
  )
}

function RoomTypeTable({ data }: { data: Dashboard['roomTypes'] }) {
  const max = Math.max(...data.map((d) => d.revenue), 1)
  return (
    <div className="panel">
      <h2>Theo loại phòng</h2>
      <p className="muted small">Booking không tính đã huỷ; doanh thu chỉ tính booking đã trả phòng</p>
      <table>
        <thead>
          <tr>
            <th>Loại</th>
            <th className="num">Phòng</th>
            <th className="num">Booking</th>
            <th>Doanh thu</th>
          </tr>
        </thead>
        <tbody className="static">
          {data.map((d) => (
            <tr key={d.id}>
              <td>{d.name}</td>
              <td className="num">{d.rooms}</td>
              <td className="num">{d.bookings}</td>
              <td>
                <div className="hbar" title={money(d.revenue)}>
                  <span style={{ width: `${(d.revenue / max) * 100}%` }} />
                  <em>{compact(d.revenue)}</em>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
