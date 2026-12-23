/** 機率在伺服器以百萬分之一計，畫面上用百分比，所以最多四位小數。 */
export const PERCENT_TOTAL = 1_000_000

/** 「1.25」→ 12500；不是 0.0001–100 時是 null */
export function toMillionths(percent: string): number | null {
  if (!/^\d+(\.\d{1,4})?$/.test(percent.trim())) return null
  const n = Math.round(Number(percent) * 10_000)
  return n >= 1 && n <= PERCENT_TOTAL ? n : null
}

export function percentText(millionths: number): string {
  const p = millionths / 10_000
  return `${Number(p.toFixed(p !== 0 && p < 0.1 ? 4 : 2))}%`
}
