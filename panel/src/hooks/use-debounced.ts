import { useEffect, useState } from 'react'

/** 停止變動 `ms` 毫秒後才更新的值，打字時不會每個字都查一次。 */
export function useDebounced(value: string, ms: number) {
  const [v, setV] = useState(value)
  useEffect(() => {
    const t = setTimeout(() => setV(value), ms)
    return () => clearTimeout(t)
  }, [value, ms])
  return v
}
