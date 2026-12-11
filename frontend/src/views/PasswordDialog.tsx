import { useState, type FormEvent } from 'react'
import { auth } from '../api'
import { ErrorNote } from './ErrorNote'

export function PasswordDialog({ onClose }: { onClose: () => void }) {
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [done, setDone] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (next !== confirm) {
      setError(new Error('Hai lần nhập mật khẩu mới không khớp'))
      return
    }
    setError(null)
    try {
      await auth.changePassword(current, next)
      setDone(true)
    } catch (err) {
      setError(err)
    }
  }

  return (
    <div className="backdrop" onClick={onClose}>
      <form className="panel dialog" onSubmit={submit} onClick={(e) => e.stopPropagation()}>
        <h2>Đổi mật khẩu</h2>
        {done ? (
          <p>Đã đổi mật khẩu. Lần đăng nhập sau dùng mật khẩu mới.</p>
        ) : (
          <>
            <label>
              Mật khẩu hiện tại
              <input type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} required />
            </label>
            <label>
              Mật khẩu mới (8 ký tự trở lên)
              <input type="password" autoComplete="new-password" value={next} minLength={8} onChange={(e) => setNext(e.target.value)} required />
            </label>
            <label>
              Nhập lại mật khẩu mới
              <input type="password" autoComplete="new-password" value={confirm} onChange={(e) => setConfirm(e.target.value)} required />
            </label>
          </>
        )}
        <ErrorNote error={error} />
        <div className="actions">
          {!done && (
            <button className="primary" type="submit">
              Lưu
            </button>
          )}
          <button type="button" onClick={onClose}>
            Đóng
          </button>
        </div>
      </form>
    </div>
  )
}
