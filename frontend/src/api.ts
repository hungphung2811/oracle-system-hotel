import type { Booking, Customer, Dashboard, HotelService, Me, Role, Room, RoomType, User } from './types'

/** Lỗi từ backend, mang theo mã ORA khi lỗi đến từ Oracle. */
export class ApiError extends Error {
  status: number
  oraCode?: string
  constructor(status: number, message: string, oraCode?: string) {
    super(message)
    this.status = status
    this.oraCode = oraCode
  }
}

let onUnauthorized: () => void = () => {}

/** App đăng ký hàm này để quay về màn đăng nhập khi phiên hết hạn. */
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn
}

function csrfToken() {
  return document.cookie
    .split('; ')
    .find((c) => c.startsWith('XSRF-TOKEN='))
    ?.slice('XSRF-TOKEN='.length)
}

async function request<T>(path: string, init: RequestInit = {}, handle401 = true): Promise<T> {
  const headers: Record<string, string> = {}
  if (init.body) headers['Content-Type'] = 'application/json'
  const method = init.method ?? 'GET'
  if (method !== 'GET') {
    const token = csrfToken()
    if (token) headers['X-XSRF-TOKEN'] = decodeURIComponent(token)
  }
  const res = await fetch(`/api${path}`, { ...init, headers, credentials: 'same-origin' })
  if (!res.ok) {
    const body = await res.json().catch(() => null)
    if (res.status === 401 && handle401) onUnauthorized()
    const fallback = res.status === 403 ? 'Bạn không có quyền thực hiện thao tác này' : `Lỗi ${res.status}`
    throw new ApiError(res.status, body?.detail ?? fallback, body?.oraCode)
  }
  if (res.status === 204) return undefined as T
  return res.json() as Promise<T>
}

const send = <T = void>(method: string, path: string, body?: unknown) =>
  request<T>(path, { method, body: body === undefined ? undefined : JSON.stringify(body) })

export const auth = {
  /** Lấy cookie XSRF-TOKEN trước khi gửi form đăng nhập. */
  csrf: () => request<void>('/auth/csrf'),
  me: () => request<Me>('/auth/me', {}, false),
  login: (username: string, password: string) =>
    request<Me>('/auth/login', { method: 'POST', body: JSON.stringify({ username, password }) }, false),
  logout: () => send('POST', '/auth/logout'),
  changePassword: (currentPassword: string, newPassword: string) =>
    send('POST', '/auth/password', { currentPassword, newPassword }),
}

export const api = {
  rooms: (checkIn?: string, checkOut?: string) =>
    request<Room[]>(checkIn && checkOut ? `/rooms?checkIn=${checkIn}&checkOut=${checkOut}` : '/rooms'),
  roomTypes: () => request<RoomType[]>('/room-types'),
  customers: () => request<Customer[]>('/customers'),
  createCustomer: (c: Omit<Customer, 'id'>) => send<Customer>('POST', '/customers', c),
  services: () => request<HotelService[]>('/services'),
  bookings: () => request<Booking[]>('/bookings'),
  booking: (id: number) => request<Booking>(`/bookings/${id}`),
  book: (b: { customerId: number; roomId: number; checkIn: string; checkOut: string }) =>
    send<Booking>('POST', '/bookings', b),
  action: (id: number, action: 'check-in' | 'check-out' | 'cancel') => send<Booking>('POST', `/bookings/${id}/${action}`),
  addService: (id: number, serviceId: number, quantity: number) =>
    send<Booking>('POST', `/bookings/${id}/services`, { serviceId, quantity }),
}

type Created = { id: number }

export const admin = {
  dashboard: () => request<Dashboard>('/admin/dashboard'),

  createRoomType: (b: { name: string; pricePerNight: number; capacity: number }) =>
    send<Created>('POST', '/admin/room-types', b),
  updateRoomType: (id: number, b: { name: string; pricePerNight: number; capacity: number }) =>
    send('PUT', `/admin/room-types/${id}`, b),
  deleteRoomType: (id: number) => send('DELETE', `/admin/room-types/${id}`),

  createRoom: (b: { roomNo: string; typeId: number; floorNo: number; status: string }) =>
    send<Created>('POST', '/admin/rooms', b),
  updateRoom: (id: number, b: { roomNo: string; typeId: number; floorNo: number; status: string }) =>
    send('PUT', `/admin/rooms/${id}`, b),
  deleteRoom: (id: number) => send('DELETE', `/admin/rooms/${id}`),

  createService: (b: { name: string; price: number }) => send<Created>('POST', '/admin/services', b),
  updateService: (id: number, b: { name: string; price: number }) => send('PUT', `/admin/services/${id}`, b),
  deleteService: (id: number) => send('DELETE', `/admin/services/${id}`),

  updateCustomer: (id: number, c: Omit<Customer, 'id'>) => send('PUT', `/admin/customers/${id}`, c),
  deleteCustomer: (id: number) => send('DELETE', `/admin/customers/${id}`),

  users: () => request<User[]>('/admin/users'),
  createUser: (b: { username: string; fullName: string; password: string; role: Role }) =>
    send<Created>('POST', '/admin/users', b),
  updateUser: (id: number, b: { fullName: string; role: Role; active: boolean }) =>
    send('PUT', `/admin/users/${id}`, b),
  resetPassword: (id: number, password: string) => send('PUT', `/admin/users/${id}/password`, { password }),
}
