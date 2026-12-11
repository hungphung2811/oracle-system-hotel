import { useEffect, useState, type FormEvent } from 'react'
import { api } from '../api'
import type { Customer } from '../types'
import { ErrorNote } from './ErrorNote'

const EMPTY = { fullName: '', phone: '', idNumber: '', email: '' }

export function CustomersView() {
  const [list, setList] = useState<Customer[]>([])
  const [form, setForm] = useState(EMPTY)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.customers().then(setList).catch(setError)
  }, [])

  async function submit(e: FormEvent) {
    e.preventDefault()
    setError(null)
    try {
      const c = await api.createCustomer({ ...form, email: form.email || null })
      setList((l) => [...l, c])
      setForm(EMPTY)
    } catch (err) {
      setError(err)
    }
  }

  const field = (key: keyof typeof EMPTY, label: string, props: Record<string, unknown> = {}) => (
    <label>
      {label}
      <input value={form[key]} onChange={(e) => setForm({ ...form, [key]: e.target.value })} {...props} />
    </label>
  )

  return (
    <section className="layout">
      <div className="panel">
        <table>
          <thead>
            <tr>
              <th>#</th>
              <th>Họ tên</th>
              <th>Điện thoại</th>
              <th>CCCD</th>
              <th>Email</th>
            </tr>
          </thead>
          <tbody>
            {list.map((c) => (
              <tr key={c.id}>
                <td>{c.id}</td>
                <td>{c.fullName}</td>
                <td>{c.phone}</td>
                <td>{c.idNumber}</td>
                <td className="muted">{c.email}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <aside className="panel side">
        <h2>Thêm khách</h2>
        <form onSubmit={submit}>
          {field('fullName', 'Họ tên', { required: true, maxLength: 100 })}
          {field('phone', 'Điện thoại', { required: true, pattern: '\\d{9,15}', inputMode: 'numeric' })}
          {field('idNumber', 'CCCD', { required: true, maxLength: 20 })}
          {field('email', 'Email', { type: 'email' })}
          <button className="primary" type="submit">
            Lưu khách hàng
          </button>
        </form>
        <ErrorNote error={error} />
      </aside>
    </section>
  )
}
