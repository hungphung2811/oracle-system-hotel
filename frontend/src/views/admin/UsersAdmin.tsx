import { useState } from 'react'
import { admin } from '../../api'
import { ROLE_LABEL, date } from '../../format'
import type { Me, Role, User } from '../../types'
import { ErrorNote } from '../ErrorNote'
import { CrudPanel } from './CrudPanel'
import { useList } from './useList'

const loadUsers = () => admin.users()

const ROLE_OPTIONS = [
  { value: 'RECEPTIONIST', label: ROLE_LABEL.RECEPTIONIST },
  { value: 'ADMIN', label: ROLE_LABEL.ADMIN },
]

export function UsersAdmin({ me }: { me: Me }) {
  const { rows, error, reload } = useList<User>(loadUsers)
  return (
    <CrudPanel
      title="Tài khoản"
      rows={rows}
      loadError={error}
      reload={reload}
      columns={[
        { label: 'Tên đăng nhập', render: (u) => <strong>{u.username}</strong> },
        { label: 'Họ tên', render: (u) => (u.id === me.id ? `${u.fullName} (bạn)` : u.fullName) },
        { label: 'Vai trò', render: (u) => ROLE_LABEL[u.role] },
        {
          label: 'Trạng thái',
          render: (u) => (
            <span className={`badge ${u.active ? 'CHECKED_IN' : 'CANCELLED'}`}>{u.active ? 'Hoạt động' : 'Đã khoá'}</span>
          ),
        },
        { label: 'Ngày tạo', render: (u) => date(u.createdAt) },
      ]}
      fields={[
        {
          key: 'username',
          label: 'Tên đăng nhập',
          required: true,
          createOnly: true,
          pattern: '[a-zA-Z0-9._\\-]{3,50}',
          hint: '3 đến 50 ký tự: chữ, số, dấu chấm, gạch dưới, gạch ngang',
        },
        { key: 'fullName', label: 'Họ tên', required: true, maxLength: 100 },
        { key: 'role', label: 'Vai trò', type: 'select', required: true, options: ROLE_OPTIONS },
        { key: 'password', label: 'Mật khẩu', type: 'password', required: true, createOnly: true, hint: 'Ít nhất 8 ký tự' },
        { key: 'active', label: 'Cho phép đăng nhập', type: 'checkbox', editOnly: true },
      ]}
      empty={{ username: '', fullName: '', role: 'RECEPTIONIST', password: '', active: 'true' }}
      toForm={(u) => ({ username: u.username, fullName: u.fullName, role: u.role, password: '', active: String(u.active) })}
      onCreate={(f) =>
        admin.createUser({ username: f.username, fullName: f.fullName, password: f.password, role: f.role as Role })
      }
      onUpdate={(id, f) => admin.updateUser(id, { fullName: f.fullName, role: f.role as Role, active: f.active === 'true' })}
      extra={(u) => <ResetPassword key={u.id} user={u} />}
    />
  )
}

function ResetPassword({ user }: { user: User }) {
  const [password, setPassword] = useState('')
  const [error, setError] = useState<unknown>(null)
  const [done, setDone] = useState(false)

  async function reset() {
    setError(null)
    setDone(false)
    try {
      await admin.resetPassword(user.id, password)
      setPassword('')
      setDone(true)
    } catch (err) {
      setError(err)
    }
  }

  return (
    <div className="subsection">
      <h3>Đặt lại mật khẩu</h3>
      <div className="inline two">
        <input
          type="password"
          autoComplete="new-password"
          placeholder="Mật khẩu mới, 8 ký tự trở lên"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <button type="button" disabled={password.length < 8} onClick={reset}>
          Đặt lại
        </button>
      </div>
      {done && <p className="ok">Đã đặt mật khẩu mới cho {user.username}.</p>}
      <ErrorNote error={error} />
    </div>
  )
}
