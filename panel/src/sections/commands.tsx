import { useMemo, useState } from 'react'
import { Search } from 'lucide-react'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { StatusBadge } from '@/components/status-badge'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { formatNumber } from '@/lib/format'
import { GM_LEVELS } from '@/lib/gm'
import { useCommands } from '@/lib/queries'
import type { CommandDoc } from '@/lib/types'

const LEVELS = GM_LEVELS.filter((g) => g.level > 0)
const HIGHEST = LEVELS[LEVELS.length - 1].level

function levelLabel(level: number): string {
  return GM_LEVELS.find((g) => g.level === level)?.label ?? `GM ${level}`
}

/** 每個以空白分開的詞都要出現在指令、參數、說明或分類裡 */
function matches(c: CommandDoc, words: string[]): boolean {
  const text = `${c.name} ${c.args} ${c.description} ${c.category}`.toLowerCase()
  return words.every((w) => text.includes(w))
}

export function CommandsSection() {
  const q = useCommands()
  const [filter, setFilter] = useState('')
  const [level, setLevel] = useState<number>(HIGHEST)

  const shown = useMemo(() => {
    const words = filter.toLowerCase().split(/\s+/).filter(Boolean)
    return (q.data ?? []).filter((c) => c.gmLevel <= level && matches(c, words))
  }, [q.data, filter, level])

  // 伺服器已經依分類排好，照出現的順序分組即可
  const groups = useMemo(() => {
    const map = new Map<string, CommandDoc[]>()
    for (const c of shown) {
      const list = map.get(c.category)
      if (list) list.push(c)
      else map.set(c.category, [c])
    }
    return [...map]
  }, [shown])

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="GM 指令"
        description="在遊戲的聊天欄輸入。<> 是必填的參數，[] 可以不填，輸入時不用加括號。指令沒打完整也會自動辨識，有特別標示的除外。"
      />
      <QueryError error={q.error} />
      <div className="flex flex-wrap items-center gap-3">
        <div className="relative w-full max-w-sm">
          <Search
            className="pointer-events-none absolute top-1/2 left-2.5 size-4 -translate-y-1/2 text-muted-foreground"
            aria-hidden
          />
          <Input
            type="search"
            placeholder="搜尋指令或用途…"
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
            className="pl-8"
            aria-label="搜尋指令"
          />
        </div>
        <Select value={String(level)} onValueChange={(v) => setLevel(Number(v))}>
          <SelectTrigger className="w-52" aria-label="GM 等級">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {LEVELS.map((g) => (
              <SelectItem key={g.level} value={String(g.level)}>
                {g.level} · {g.label}可以使用的
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        {q.data && (
          <span role="status" className="text-sm text-muted-foreground tabular-nums">
            {formatNumber(shown.length)} 個指令
          </span>
        )}
      </div>
      {q.isPending && <Skeleton className="h-96 w-full" />}
      {q.data && shown.length === 0 && <p className="py-8 text-center text-sm text-muted-foreground">沒有符合的指令</p>}
      {groups.map(([category, commands]) => (
        <section key={category} className="flex flex-col gap-2" aria-label={category}>
          <h2 className="flex items-center gap-2 text-sm font-semibold">
            {category}
            <span className="font-normal text-muted-foreground tabular-nums">{commands.length}</span>
          </h2>
          <div className="overflow-hidden rounded-lg border">
            <Table className="min-w-[44rem] table-fixed">
              <TableHeader>
                <TableRow>
                  <TableHead className="w-[36%] pl-3">指令</TableHead>
                  <TableHead>用途</TableHead>
                  <TableHead className="w-28">需要等級</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {commands.map((c) => (
                  <TableRow key={c.name}>
                    <TableCell className="pl-3 align-top font-mono text-xs leading-5 break-words whitespace-normal">
                      <span className="font-semibold">{c.name}</span>
                      {c.args && <span className="text-muted-foreground"> {c.args}</span>}
                    </TableCell>
                    <TableCell className="align-top leading-5 whitespace-normal">
                      {c.description}
                      {c.exactOnly && (
                        <StatusBadge tone="warning" className="ml-2">
                          必須輸入完整名稱
                        </StatusBadge>
                      )}
                    </TableCell>
                    <TableCell className="align-top">
                      <Badge variant="secondary">
                        {c.gmLevel} · {levelLabel(c.gmLevel)}
                      </Badge>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        </section>
      ))}
    </div>
  )
}
