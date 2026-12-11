import type { Role } from './types'

const vnd = new Intl.NumberFormat('vi-VN')

export const money = (n: number) => `${vnd.format(n)} đ`

export const date = (iso: string) => {
  const [y, m, d] = iso.slice(0, 10).split('-')
  return `${d}/${m}/${y}`
}

/** Ngày theo giờ máy, dạng yyyy-mm-dd cho input type=date. */
export const isoDay = (offsetDays = 0) => {
  const d = new Date()
  d.setDate(d.getDate() + offsetDays)
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

export const STATUS_LABEL: Record<string, string> = {
  BOOKED: 'Đã đặt',
  CHECKED_IN: 'Đang ở',
  CHECKED_OUT: 'Đã trả phòng',
  CANCELLED: 'Đã huỷ',
}

export const ROLE_LABEL: Record<Role, string> = { ADMIN: 'Quản trị', RECEPTIONIST: 'Lễ tân' }
