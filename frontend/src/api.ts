import type { Booking, Customer, HotelService, Room } from './types'

/** Lỗi từ backend, mang theo mã ORA-200xx nếu do procedure trả về. */
export class ApiError extends Error {
  oraCode?: string
  constructor(message: string, oraCode?: string) {
    super(message)
    this.oraCode = oraCode
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`/api${path}`, {
    ...init,
    headers: init?.body ? { 'Content-Type': 'application/json' } : undefined,
  })
  if (!res.ok) {
    const body = await res.json().catch(() => null)
    throw new ApiError(body?.detail ?? `Lỗi ${res.status}`, body?.oraCode)
  }
  return res.json() as Promise<T>
}

const post = <T>(path: string, body?: unknown) =>
  request<T>(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) })

export const api = {
  rooms: (checkIn?: string, checkOut?: string) =>
    request<Room[]>(checkIn && checkOut ? `/rooms?checkIn=${checkIn}&checkOut=${checkOut}` : '/rooms'),
  customers: () => request<Customer[]>('/customers'),
  createCustomer: (c: Omit<Customer, 'id'>) => post<Customer>('/customers', c),
  services: () => request<HotelService[]>('/services'),
  bookings: () => request<Booking[]>('/bookings'),
  booking: (id: number) => request<Booking>(`/bookings/${id}`),
  book: (b: { customerId: number; roomId: number; checkIn: string; checkOut: string }) =>
    post<Booking>('/bookings', b),
  action: (id: number, action: 'check-in' | 'check-out' | 'cancel') => post<Booking>(`/bookings/${id}/${action}`),
  addService: (id: number, serviceId: number, quantity: number) =>
    post<Booking>(`/bookings/${id}/services`, { serviceId, quantity }),
}
