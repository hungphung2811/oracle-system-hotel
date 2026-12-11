import { useState, type FormEvent, type ReactNode } from 'react'
import { ErrorNote } from '../ErrorNote'

export type Column<T> = { label: string; render: (row: T) => ReactNode; num?: boolean }

export type Field<F> = {
  key: keyof F & string
  label: string
  type?: 'text' | 'number' | 'email' | 'password' | 'select' | 'checkbox'
  options?: { value: string; label: string }[]
  required?: boolean
  /** Chỉ hiện khi tạo mới (ví dụ mật khẩu, tên đăng nhập). */
  createOnly?: boolean
  /** Chỉ hiện khi sửa. */
  editOnly?: boolean
  min?: number
  max?: number
  maxLength?: number
  pattern?: string
  hint?: string
}

type Props<T extends { id: number }, F extends Record<string, string>> = {
  title: string
  rows: T[]
  columns: Column<T>[]
  fields: Field<F>[]
  empty: F
  toForm: (row: T) => F
  onCreate?: (form: F) => Promise<unknown>
  onUpdate: (id: number, form: F) => Promise<unknown>
  onDelete?: (row: T) => Promise<unknown>
  /** Gọi sau mỗi lần ghi thành công để tải lại danh sách. */
  reload: () => void
  /** Thêm nút riêng ở khung sửa (ví dụ đặt lại mật khẩu). */
  extra?: (row: T) => ReactNode
  loadError?: unknown
}

/**
 * Bảng danh sách bên trái, form tạo/sửa bên phải. Giá trị form giữ dạng chuỗi;
 * view cha đổi sang số khi gọi API. Lỗi ràng buộc từ Oracle hiện nguyên văn kèm mã ORA.
 */
export function CrudPanel<T extends { id: number }, F extends Record<string, string>>(props: Props<T, F>) {
  const { title, rows, columns, fields, empty, toForm, onCreate, onUpdate, onDelete, reload, extra } = props
  const [editing, setEditing] = useState<T | null>(null)
  const [form, setForm] = useState<F>(empty)
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)

  function startCreate() {
    setEditing(null)
    setForm(empty)
    setError(null)
    setNotice(null)
  }

  function startEdit(row: T) {
    setEditing(row)
    setForm(toForm(row))
    setError(null)
    setNotice(null)
  }

  async function run(action: () => Promise<unknown>, message: string, reset: boolean) {
    setBusy(true)
    setError(null)
    setNotice(null)
    try {
      await action()
      setNotice(message)
      if (reset) startCreateKeepNotice()
      reload()
    } catch (err) {
      setError(err)
    } finally {
      setBusy(false)
    }
  }

  function startCreateKeepNotice() {
    setEditing(null)
    setForm(empty)
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    if (editing) run(() => onUpdate(editing.id, form), 'Đã lưu thay đổi', false)
    else if (onCreate) run(() => onCreate(form), 'Đã thêm mới', true)
  }

  function remove() {
    if (!editing || !onDelete) return
    if (!window.confirm(`Xoá ${title.toLowerCase()} này? Không hoàn tác được.`)) return
    run(() => onDelete(editing), 'Đã xoá', true)
  }

  const visible = fields.filter((f) => (editing ? !f.createOnly : !f.editOnly))

  return (
    <section className="layout">
      <div className="panel">
        <div className="panel-head">
          <h2>{title}</h2>
          {onCreate && (
            <button className="primary" onClick={startCreate}>
              Thêm mới
            </button>
          )}
        </div>
        <ErrorNote error={props.loadError} />
        <table>
          <thead>
            <tr>
              {columns.map((c) => (
                <th key={c.label} className={c.num ? 'num' : undefined}>
                  {c.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={r.id} className={editing?.id === r.id ? 'selected' : ''} onClick={() => startEdit(r)}>
                {columns.map((c) => (
                  <td key={c.label} className={c.num ? 'num' : undefined}>
                    {c.render(r)}
                  </td>
                ))}
              </tr>
            ))}
            {rows.length === 0 && (
              <tr>
                <td colSpan={columns.length} className="muted">
                  Chưa có dữ liệu.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      <aside className="panel side">
        {!editing && !onCreate ? (
          <p className="muted">Chọn một dòng để sửa.</p>
        ) : (
          <form onSubmit={submit}>
            <h2>{editing ? `Sửa #${editing.id}` : 'Thêm mới'}</h2>
            {visible.map((f) => (
              <FieldInput key={f.key} field={f} value={form[f.key]} onChange={(v) => setForm({ ...form, [f.key]: v })} />
            ))}
            <div className="actions">
              <button className="primary" type="submit" disabled={busy}>
                {editing ? 'Lưu' : 'Thêm'}
              </button>
              {editing && onDelete && (
                <button type="button" className="danger" disabled={busy} onClick={remove}>
                  Xoá
                </button>
              )}
              {editing && onCreate && (
                <button type="button" onClick={startCreate}>
                  Huỷ
                </button>
              )}
            </div>
            {editing && extra?.(editing)}
          </form>
        )}
        {notice && <p className="ok">{notice}</p>}
        <ErrorNote error={error} />
      </aside>
    </section>
  )
}

function FieldInput<F>({ field, value, onChange }: { field: Field<F>; value: string; onChange: (v: string) => void }) {
  if (field.type === 'checkbox') {
    return (
      <label className="check">
        <input type="checkbox" checked={value === 'true'} onChange={(e) => onChange(String(e.target.checked))} />
        {field.label}
      </label>
    )
  }
  return (
    <label>
      {field.label}
      {field.type === 'select' ? (
        <select value={value} onChange={(e) => onChange(e.target.value)} required={field.required}>
          <option value="">Chọn…</option>
          {field.options?.map((o) => (
            <option key={o.value} value={o.value}>
              {o.label}
            </option>
          ))}
        </select>
      ) : (
        <input
          type={field.type ?? 'text'}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          required={field.required}
          min={field.min}
          max={field.max}
          maxLength={field.maxLength}
          pattern={field.pattern}
          // Không để trình duyệt điền tài khoản đang đăng nhập vào form tạo người dùng.
          autoComplete={field.type === 'password' ? 'new-password' : 'off'}
        />
      )}
      {field.hint && <small className="muted">{field.hint}</small>}
    </label>
  )
}
