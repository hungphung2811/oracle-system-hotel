import { ApiError } from '../api'

export function ErrorNote({ error }: { error: unknown }) {
  if (!error) return null
  const message = error instanceof Error ? error.message : String(error)
  const code = error instanceof ApiError ? error.oraCode : undefined
  return (
    <p className="error" role="alert">
      {code && <code>{code}</code>} {message}
    </p>
  )
}
