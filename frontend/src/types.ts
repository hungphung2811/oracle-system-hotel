export type RoomType = { id: number; name: string; pricePerNight: number; capacity: number }

export type Room = {
  id: number
  roomNo: string
  floorNo: number
  status: 'ACTIVE' | 'MAINTENANCE'
  type: RoomType
  available: boolean | null
}

export type Customer = { id: number; fullName: string; phone: string; idNumber: string; email: string | null }

export type HotelService = { id: number; name: string; price: number }

export type BookingStatus = 'BOOKED' | 'CHECKED_IN' | 'CHECKED_OUT' | 'CANCELLED'

export type Booking = {
  id: number
  customer: Customer
  room: Room
  checkIn: string
  checkOut: string
  nights: number
  status: BookingStatus
  totalAmount: number
  createdAt: string
  services: { serviceId: number; name: string; price: number; quantity: number }[] | null
}

export type Role = 'ADMIN' | 'RECEPTIONIST'

export type Me = { id: number; username: string; fullName: string; role: Role }

export type User = { id: number; username: string; fullName: string; role: Role; active: boolean; createdAt: string }

export type Dashboard = {
  summary: {
    roomsTotal: number
    roomsMaintenance: number
    roomsOccupiedToday: number
    arrivalsToday: number
    departuresToday: number
    bookingsBooked: number
    bookingsCheckedIn: number
    customersTotal: number
    revenueThisMonth: number
  }
  revenue: { month: string; revenue: number; bookings: number }[]
  roomTypes: { id: number; name: string; rooms: number; bookings: number; revenue: number }[]
}
