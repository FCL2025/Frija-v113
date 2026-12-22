import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { formatNumber } from '@/lib/format'

/* 掉寶、商店與商城三頁共用的欄位 */

export function NumField({ id, label, value, onChange, hint }: { id: string; label: string; value: string; onChange: (v: string) => void; hint?: string }) {
  return (
    <div className="flex flex-col gap-1">
      <Label htmlFor={id} className="text-xs">
        {label}
      </Label>
      <Input id={id} type="number" inputMode="numeric" value={value} onChange={(e) => onChange(e.target.value)} className="h-8 font-mono text-xs" />
      {hint && <span className="text-[11px] text-muted-foreground">{hint}</span>}
    </div>
  )
}

export function Pager({ page, size, total, onPage }: { page: number; size: number; total: number; onPage: (p: number) => void }) {
  const pages = Math.max(1, Math.ceil(total / size))
  return (
    <div className="flex items-center justify-between gap-2 text-xs text-muted-foreground">
      <span className="tabular-nums">
        共 {formatNumber(total)} 筆 · 第 {page} / {pages} 頁
      </span>
      <div className="flex items-center gap-1">
        <Button size="icon-xs" variant="outline" disabled={page <= 1} onClick={() => onPage(page - 1)} aria-label="上一頁">
          <ChevronLeft />
        </Button>
        <Button size="icon-xs" variant="outline" disabled={page >= pages} onClick={() => onPage(page + 1)} aria-label="下一頁">
          <ChevronRight />
        </Button>
      </div>
    </div>
  )
}

export function ItemLabel({ id, name }: { id: number; name: string | null }) {
  if (id === 0) return <span>楓幣</span>
  return (
    <span>
      {name ?? <span className="text-muted-foreground">（未知道具）</span>}
      <span className="ml-1 font-mono text-xs text-muted-foreground">{id}</span>
    </span>
  )
}
