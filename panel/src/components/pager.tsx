import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { formatNumber } from '@/lib/format'

/** 頁碼從 1 開始 */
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
