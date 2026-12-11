import { useCallback, useEffect, useState } from 'react'

/** Tải một danh sách, trả kèm hàm reload để gọi sau khi ghi. */
export function useList<T>(load: () => Promise<T[]>) {
  const [rows, setRows] = useState<T[]>([])
  const [error, setError] = useState<unknown>(null)
  const reload = useCallback(() => {
    load()
      .then((r) => {
        setRows(r)
        setError(null)
      })
      .catch(setError)
  }, [load])
  useEffect(reload, [reload])
  return { rows, error, reload }
}
