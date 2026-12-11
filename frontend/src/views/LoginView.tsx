import { useEffect, useState, type FormEvent } from 'react'
import { auth } from '../api'
import type { Me } from '../types'
import { ErrorNote } from './ErrorNote'

export function LoginView({ onLogin }: { onLogin: (me: Me) => void }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    auth.csrf().catch(setError)
  }, [])

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      onLogin(await auth.login(username, password))
    } catch (err) {
      setError(err)
      // Sau lỗi CSRF hoặc phiên đổi, lấy lại token cho lần thử sau.
      auth.csrf().catch(() => {})
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="login">
      <form className="panel login-card" onSubmit={submit}>
        <span className="brand-mark">H</span>
        <h2>Đăng nhập</h2>
        <p className="muted">Lễ tân khách sạn · Spring Boot + Oracle</p>
        <label>
          Tên đăng nhập
          <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" required autoFocus />
        </label>
        <label>
          Mật khẩu
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            required
          />
        </label>
        <button className="primary" type="submit" disabled={busy}>
          {busy ? 'Đang kiểm tra…' : 'Đăng nhập'}
        </button>
        <ErrorNote error={error} />
      </form>
    </div>
  )
}
