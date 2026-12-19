import { useMemo, useState } from 'react'
import { createColumnHelper, type FilterFn } from '@tanstack/react-table'
import { EyeOff, Pencil, Search, ShieldCheck, UserX } from 'lucide-react'
import { CharacterDialog } from '@/components/character-dialog'
import { DataTable } from '@/components/data-table'
import { PageHeader } from '@/components/page-header'
import { PollStatus } from '@/components/poll-status'
import { QueryError } from '@/components/query-error'
import { FlagBadge, StatusBadge } from '@/components/status-badge'
import {
  ContextMenuContent,
  ContextMenuItem,
  ContextMenuLabel,
  ContextMenuRadioGroup,
  ContextMenuRadioItem,
  ContextMenuSeparator,
  ContextMenuSub,
  ContextMenuSubContent,
  ContextMenuSubTrigger,
} from '@/components/ui/context-menu'
import { Input } from '@/components/ui/input'
import { errorMessage } from '@/lib/api'
import { formatNumber } from '@/lib/format'
import { GM_LEVELS } from '@/lib/gm'
import { useKickCharacter, usePlayers, useUpdateCharacter } from '@/lib/queries'
import type { PlayerInfo } from '@/lib/types'

const col = createColumnHelper<PlayerInfo>()

const numeric = { className: 'text-right tabular-nums' }

const columns = [
  col.accessor('name', {
    header: '名稱',
    cell: (c) => <span className="font-medium">{c.getValue()}</span>,
  }),
  col.accessor((p) => (p.online ? 1 : 0), {
    id: 'online',
    header: '狀態',
    cell: (c) => {
      const p = c.row.original
      if (!p.online) return <span className="text-xs text-muted-foreground">離線</span>
      return <StatusBadge tone="good">線上 · {p.channel === null ? '商城' : `頻道 ${p.channel}`}</StatusBadge>
    },
  }),
  col.accessor('level', {
    header: '等級',
    cell: (c) => formatNumber(c.getValue()),
    meta: numeric,
  }),
  col.accessor('jobName', {
    header: '職業',
    cell: (c) => (
      <span title={`職業代碼 ${c.row.original.job}`}>{c.getValue()}</span>
    ),
  }),
  col.accessor('mapName', {
    header: '地圖',
    cell: (c) => (
      <span className="inline-flex flex-col leading-tight">
        <span>{c.getValue() || <span className="text-muted-foreground">（未知）</span>}</span>
        <span className="font-mono text-[11px] text-muted-foreground">{c.row.original.mapId}</span>
      </span>
    ),
  }),
  col.accessor('accountName', {
    header: '帳號',
    cell: (c) => (
      <span>
        {c.getValue()}
        <span className="ml-1 font-mono text-[11px] text-muted-foreground">#{c.row.original.accountId}</span>
      </span>
    ),
  }),
  col.accessor('gmLevel', {
    header: 'GM 等級',
    cell: (c) => {
      const v = c.getValue()
      return v > 0 ? <StatusBadge tone="good">GM {v}</StatusBadge> : <span className="text-muted-foreground">0</span>
    },
    meta: numeric,
  }),
  col.accessor('ip', {
    header: 'IP',
    cell: (c) => <span className="font-mono text-xs">{c.getValue() || '—'}</span>,
  }),
  col.accessor('hidden', {
    header: '隱身',
    cell: (c) =>
      c.row.original.online && <FlagBadge value={c.getValue()} onLabel="隱身" offLabel="否" onTone="warning" onIcon={EyeOff} />,
  }),
]

/** 只比對名稱 / 帳號 / 地圖（含 id），不比對 IP 之類的其他欄位 */
const playerFilter: FilterFn<PlayerInfo> = (row, _columnId, filterValue: string) => {
  const q = filterValue.trim().toLowerCase()
  if (!q) return true
  const p = row.original
  return (
    p.name.toLowerCase().includes(q) ||
    p.accountName.toLowerCase().includes(q) ||
    p.mapName.toLowerCase().includes(q) ||
    String(p.mapId).includes(q)
  )
}

/** 右鍵選單動作的結果，顯示在表格上方 */
interface Notice {
  ok: boolean
  text: string
}

export function PlayersSection() {
  const q = usePlayers()
  const [filter, setFilter] = useState('')
  const data = useMemo(() => q.data ?? [], [q.data])
  const online = useMemo(() => data.filter((p) => p.online).length, [data])
  const [editing, setEditing] = useState<number | null>(null)
  const [notice, setNotice] = useState<Notice | null>(null)
  const update = useUpdateCharacter()
  const kick = useKickCharacter()

  function setGm(p: PlayerInfo, level: number) {
    if (level === p.gmLevel) return
    setNotice(null)
    update.mutate(
      { id: p.id, patch: { gm: level } },
      {
        onSuccess: (r) =>
          setNotice(
            r.applied.ok
              ? {
                  ok: true,
                  text: `${p.name} 的 GM 等級已改為 ${level}${r.applied.online ? '，立即生效' : '；角色不在線上，下次登入生效'}`,
                }
              : { ok: false, text: `${p.name}：${r.applied.error ?? '未套用'}` },
          ),
        onError: (e) => setNotice({ ok: false, text: `${p.name} 的 GM 等級修改失敗：${errorMessage(e)}` }),
      },
    )
  }

  function kickPlayer(p: PlayerInfo) {
    setNotice(null)
    kick.mutate(p.id, {
      onSuccess: () => setNotice({ ok: true, text: `已將 ${p.name} 踢下線` }),
      onError: (e) => setNotice({ ok: false, text: `踢 ${p.name} 下線失敗：${errorMessage(e)}` }),
    })
  }

  const rowMenu = (p: PlayerInfo) => (
    <ContextMenuContent>
      <ContextMenuLabel>{p.name}</ContextMenuLabel>
      <ContextMenuItem onSelect={() => setEditing(p.id)}>
        <Pencil />
        編輯角色…
      </ContextMenuItem>
      <ContextMenuSub>
        <ContextMenuSubTrigger disabled={update.isPending}>
          <ShieldCheck />
          GM 等級
        </ContextMenuSubTrigger>
        <ContextMenuSubContent>
          <ContextMenuRadioGroup value={String(p.gmLevel)} onValueChange={(v) => setGm(p, Number(v))}>
            {GM_LEVELS.map((g) => (
              <ContextMenuRadioItem key={g.level} value={String(g.level)}>
                {g.level} · {g.label}
              </ContextMenuRadioItem>
            ))}
          </ContextMenuRadioGroup>
        </ContextMenuSubContent>
      </ContextMenuSub>
      <ContextMenuSeparator />
      <ContextMenuItem variant="destructive" disabled={kick.isPending || p.channel === null} onSelect={() => kickPlayer(p)}>
        <UserX />
        踢下線
      </ContextMenuItem>
    </ContextMenuContent>
  )

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="玩家"
        description={q.data ? `共 ${formatNumber(data.length)} 個角色，${formatNumber(online)} 個在線上；按右鍵可以編輯` : '所有角色，線上的排在前面'}
        actions={
          <PollStatus
            updatedAt={q.dataUpdatedAt}
            fetching={q.isFetching}
            onRefresh={() => void q.refetch()}
          />
        }
      />
      <QueryError error={q.error} />
      <div className="relative max-w-sm">
        <Search
          className="pointer-events-none absolute top-1/2 left-2.5 size-4 -translate-y-1/2 text-muted-foreground"
          aria-hidden
        />
        <Input
          type="search"
          placeholder="篩選名稱、帳號或地圖…"
          value={filter}
          onChange={(e) => setFilter(e.target.value)}
          className="pl-8"
          aria-label="篩選玩家"
        />
      </div>
      <div role="status" className="text-sm empty:hidden">
        {notice && <StatusBadge tone={notice.ok ? 'good' : 'critical'}>{notice.text}</StatusBadge>}
      </div>
      <DataTable
        columns={columns}
        data={data}
        getRowId={(r) => String(r.id)}
        globalFilter={filter}
        globalFilterFn={playerFilter}
        initialSorting={[
          { id: 'online', desc: true },
          { id: 'name', desc: false },
        ]}
        pageSize={50}
        emptyMessage={filter ? '沒有符合的玩家' : '還沒有任何角色'}
        loading={q.isPending}
        rowMenu={rowMenu}
      />
      <CharacterDialog id={editing} onClose={() => setEditing(null)} />
    </div>
  )
}
