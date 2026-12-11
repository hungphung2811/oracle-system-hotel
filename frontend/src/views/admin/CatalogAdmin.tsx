import { useMemo } from 'react'
import { admin, api } from '../../api'
import { money } from '../../format'
import type { Customer, HotelService, Room, RoomType } from '../../types'
import { CrudPanel } from './CrudPanel'
import { useList } from './useList'

const loadRoomTypes = () => api.roomTypes()
const loadRooms = () => api.rooms()
const loadServices = () => api.services()

export function RoomTypesAdmin() {
  const { rows, error, reload } = useList<RoomType>(loadRoomTypes)
  const body = (f: { name: string; price: string; capacity: string }) => ({
    name: f.name,
    pricePerNight: Number(f.price),
    capacity: Number(f.capacity),
  })
  return (
    <CrudPanel
      title="Loại phòng"
      rows={rows}
      loadError={error}
      reload={reload}
      columns={[
        { label: '#', render: (t) => t.id },
        { label: 'Tên', render: (t) => t.name },
        { label: 'Sức chứa', render: (t) => `${t.capacity} khách`, num: true },
        { label: 'Giá / đêm', render: (t) => money(t.pricePerNight), num: true },
      ]}
      fields={[
        { key: 'name', label: 'Tên loại phòng', required: true, maxLength: 50 },
        { key: 'price', label: 'Giá mỗi đêm (đồng)', type: 'number', required: true, min: 1 },
        { key: 'capacity', label: 'Sức chứa (khách)', type: 'number', required: true, min: 1, max: 99 },
      ]}
      empty={{ name: '', price: '', capacity: '2' }}
      toForm={(t) => ({ name: t.name, price: String(t.pricePerNight), capacity: String(t.capacity) })}
      onCreate={(f) => admin.createRoomType(body(f))}
      onUpdate={(id, f) => admin.updateRoomType(id, body(f))}
      onDelete={(t) => admin.deleteRoomType(t.id)}
    />
  )
}

export function RoomsAdmin() {
  const { rows, error, reload } = useList<Room>(loadRooms)
  const types = useList<RoomType>(loadRoomTypes)
  const typeOptions = useMemo(
    () => types.rows.map((t) => ({ value: String(t.id), label: `${t.name} · ${money(t.pricePerNight)}` })),
    [types.rows],
  )
  const body = (f: { roomNo: string; typeId: string; floorNo: string; status: string }) => ({
    roomNo: f.roomNo,
    typeId: Number(f.typeId),
    floorNo: Number(f.floorNo),
    status: f.status,
  })
  return (
    <CrudPanel
      title="Phòng"
      rows={rows}
      loadError={error ?? types.error}
      reload={reload}
      columns={[
        { label: 'Số phòng', render: (r) => <strong>{r.roomNo}</strong> },
        { label: 'Tầng', render: (r) => r.floorNo, num: true },
        { label: 'Loại', render: (r) => r.type.name },
        {
          label: 'Trạng thái',
          render: (r) => (
            <span className={`badge ${r.status === 'ACTIVE' ? 'CHECKED_IN' : 'CHECKED_OUT'}`}>
              {r.status === 'ACTIVE' ? 'Hoạt động' : 'Bảo trì'}
            </span>
          ),
        },
      ]}
      fields={[
        { key: 'roomNo', label: 'Số phòng', required: true, maxLength: 10 },
        { key: 'floorNo', label: 'Tầng', type: 'number', required: true, min: 0, max: 99 },
        { key: 'typeId', label: 'Loại phòng', type: 'select', required: true, options: typeOptions },
        {
          key: 'status',
          label: 'Trạng thái',
          type: 'select',
          required: true,
          options: [
            { value: 'ACTIVE', label: 'Hoạt động' },
            { value: 'MAINTENANCE', label: 'Bảo trì (không nhận đặt)' },
          ],
        },
      ]}
      empty={{ roomNo: '', floorNo: '1', typeId: '', status: 'ACTIVE' }}
      toForm={(r) => ({ roomNo: r.roomNo, floorNo: String(r.floorNo), typeId: String(r.type.id), status: r.status })}
      onCreate={(f) => admin.createRoom(body(f))}
      onUpdate={(id, f) => admin.updateRoom(id, body(f))}
      onDelete={(r) => admin.deleteRoom(r.id)}
    />
  )
}

export function ServicesAdmin() {
  const { rows, error, reload } = useList<HotelService>(loadServices)
  const body = (f: { name: string; price: string }) => ({ name: f.name, price: Number(f.price) })
  return (
    <CrudPanel
      title="Dịch vụ"
      rows={rows}
      loadError={error}
      reload={reload}
      columns={[
        { label: '#', render: (s) => s.id },
        { label: 'Tên dịch vụ', render: (s) => s.name },
        { label: 'Đơn giá', render: (s) => money(s.price), num: true },
      ]}
      fields={[
        { key: 'name', label: 'Tên dịch vụ', required: true, maxLength: 100 },
        { key: 'price', label: 'Đơn giá (đồng)', type: 'number', required: true, min: 0 },
      ]}
      empty={{ name: '', price: '' }}
      toForm={(s) => ({ name: s.name, price: String(s.price) })}
      onCreate={(f) => admin.createService(body(f))}
      onUpdate={(id, f) => admin.updateService(id, body(f))}
      onDelete={(s) => admin.deleteService(s.id)}
    />
  )
}

const loadCustomers = () => api.customers()

/** Admin: thêm, sửa, xoá khách. Lễ tân dùng CustomersView (chỉ thêm). */
export function CustomersAdmin() {
  const { rows, error, reload } = useList<Customer>(loadCustomers)
  const body = (f: { fullName: string; phone: string; idNumber: string; email: string }) => ({
    ...f,
    email: f.email || null,
  })
  return (
    <CrudPanel
      title="Khách hàng"
      rows={rows}
      loadError={error}
      reload={reload}
      columns={[
        { label: '#', render: (c) => c.id },
        { label: 'Họ tên', render: (c) => c.fullName },
        { label: 'Điện thoại', render: (c) => c.phone },
        { label: 'CCCD', render: (c) => c.idNumber },
        { label: 'Email', render: (c) => <span className="muted">{c.email}</span> },
      ]}
      fields={[
        { key: 'fullName', label: 'Họ tên', required: true, maxLength: 100 },
        { key: 'phone', label: 'Điện thoại', required: true, pattern: '\\d{9,15}', hint: '9 đến 15 chữ số' },
        { key: 'idNumber', label: 'CCCD', required: true, maxLength: 20 },
        { key: 'email', label: 'Email', type: 'email', maxLength: 100 },
      ]}
      empty={{ fullName: '', phone: '', idNumber: '', email: '' }}
      toForm={(c) => ({ fullName: c.fullName, phone: c.phone, idNumber: c.idNumber, email: c.email ?? '' })}
      onCreate={(f) => api.createCustomer(body(f))}
      onUpdate={(id, f) => admin.updateCustomer(id, body(f))}
      onDelete={(c) => admin.deleteCustomer(c.id)}
    />
  )
}
