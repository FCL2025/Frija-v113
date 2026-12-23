import { useEffect, useMemo, useState, type FormEvent } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { LoaderCircle, Pencil, Plus, Save, Trash2 } from 'lucide-react'
import { ItemLabel, NumField, Pager } from '@/components/data-fields'
import { DataTable } from '@/components/data-table'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { errorMessage } from '@/lib/api'
import { formatNumber } from '@/lib/format'
import {
  useDeleteDrop,
  useDeleteGlobalDrop,
  useDrops,
  useGlobalDrops,
  useSaveDrop,
  useSaveGlobalDrop,
} from '@/lib/queries'
import type { DropRow, GlobalDropRow, NameHit } from '@/lib/types'
import { MobPointsTab } from '@/sections/mob-points'

type Tab = 'drops' | 'global' | 'points'
const PAGE_SIZE = 50

export function DropsSection() {
  const [tab, setTab] = useState<Tab>('drops')
  return (
    <div className="flex flex-col gap-4">
      <PageHeader title="掉寶" description="drop_data / drop_data_global；每次寫入後自動清掉對應的快取" />
      <Tabs value={tab} onValueChange={(v) => setTab(v as Tab)}>
        <TabsList>
          <TabsTrigger value="drops">掉寶</TabsTrigger>
          <TabsTrigger value="global">全域掉寶</TabsTrigger>
          <TabsTrigger value="points">打怪點數</TabsTrigger>
        </TabsList>
      </Tabs>
      {tab === 'drops' && <DropsTab />}
      {tab === 'global' && <GlobalDropsTab />}
      {tab === 'points' && <MobPointsTab />}
    </div>
  )
}

function chancePercent(chance: number) {
  return `${((chance / 1_000_000) * 100).toFixed(chance >= 100_000 ? 0 : chance >= 10_000 ? 1 : 3)}%`
}

/* ---------------------------------------------------------------------- */
/* 掉寶                                                                     */
/* ---------------------------------------------------------------------- */

function DropsTab() {
  const [mob, setMob] = useState<NameHit | null>(null)
  const [item, setItem] = useState<NameHit | null>(null)
  const [page, setPage] = useState(1)
  useEffect(() => setPage(1), [mob, item])
  const drops = useDrops(mob?.id ?? 0, item?.id ?? 0, page, PAGE_SIZE)
  const del = useDeleteDrop()
  const [editing, setEditing] = useState<DropRow | 'new' | null>(null)

  const columns = useMemo<ColumnDef<DropRow, unknown>[]>(
    () => [
      { accessorKey: 'id', header: 'ID', meta: { className: 'tabular-nums text-right w-20' } },
      {
        id: 'mob',
        header: '怪物',
        accessorFn: (r) => r.mobName ?? String(r.dropperid),
        cell: ({ row }) => (
          <span>
            {row.original.mobName ?? <span className="text-muted-foreground">（未知）</span>}
            <span className="ml-1 font-mono text-xs text-muted-foreground">{row.original.dropperid}</span>
          </span>
        ),
      },
      { id: 'item', header: '道具', accessorFn: (r) => r.itemName ?? String(r.itemid), cell: ({ row }) => <ItemLabel id={row.original.itemid} name={row.original.itemName} /> },
      { id: 'qty', header: '數量', accessorFn: (r) => r.minimum_quantity, cell: ({ row }) => <span className="tabular-nums">{row.original.minimum_quantity}–{row.original.maximum_quantity}</span> },
      { accessorKey: 'questid', header: '任務', meta: { className: 'tabular-nums text-right' }, cell: ({ getValue }) => (getValue() as number) || '' },
      {
        accessorKey: 'chance',
        header: '機率',
        meta: { className: 'tabular-nums text-right' },
        cell: ({ getValue }) => (
          <span title={`${formatNumber(getValue() as number)} / 1,000,000`}>
            {chancePercent(getValue() as number)}
          </span>
        ),
      },
      {
        id: 'actions',
        header: '',
        enableSorting: false,
        cell: ({ row }) => (
          <div className="flex justify-end gap-1">
            <Button size="icon-xs" variant="ghost" title="編輯" onClick={() => setEditing(row.original)}>
              <Pencil />
            </Button>
            <Button size="icon-xs" variant="ghost" title="刪除" disabled={del.isPending} onClick={() => window.confirm(`刪除這筆掉寶（#${row.original.id}）？`) && del.mutate(row.original.id)}>
              <Trash2 />
            </Button>
          </div>
        ),
      },
    ],
    [del],
  )

  return (
    <div className="flex flex-col gap-3">
      <div className="grid gap-2 sm:grid-cols-2">
        <div className="flex flex-col gap-1">
          <Label className="text-xs">怪物</Label>
          <NamePicker kind="mobs" value={mob?.id ?? 0} valueName={mob?.name} onChange={setMob} placeholder="怪物名稱或 id" />
        </div>
        <div className="flex flex-col gap-1">
          <Label className="text-xs">道具（反查哪些怪會掉）</Label>
          <NamePicker kind="items" value={item?.id ?? 0} valueName={item?.name} onChange={setItem} placeholder="道具名稱或 id" />
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        <Button size="sm" onClick={() => setEditing('new')} disabled={!mob && !item}>
          <Plus data-icon="inline-start" />
          新增掉寶
        </Button>
        {del.isError && <span className="text-xs text-red-600 dark:text-red-400">{errorMessage(del.error)}</span>}
        <span className="ml-auto text-xs text-muted-foreground">機率分母 1,000,000；999999 = 必掉。道具 0 = 楓幣。</span>
      </div>
      <QueryError error={drops.error} />
      {!mob && !item ? (
        <Card className="py-10">
          <CardContent className="text-center text-sm text-muted-foreground">先選一隻怪物，或用道具反查</CardContent>
        </Card>
      ) : (
        <>
          <DataTable columns={columns} data={drops.data?.items ?? []} getRowId={(r) => String(r.id)} loading={drops.isPending} emptyMessage="這隻怪沒有掉寶資料" initialSorting={[{ id: 'chance', desc: true }]} />
          {drops.data && <Pager page={drops.data.page} size={drops.data.size} total={drops.data.total} onPage={setPage} />}
        </>
      )}
      <DropDialog row={editing} defaultMob={mob} defaultItem={item} onClose={() => setEditing(null)} />
    </div>
  )
}

function DropDialog({ row, defaultMob, defaultItem, onClose }: { row: DropRow | 'new' | null; defaultMob: NameHit | null; defaultItem: NameHit | null; onClose: () => void }) {
  const save = useSaveDrop()
  const [mob, setMob] = useState<NameHit | null>(null)
  const [item, setItem] = useState<NameHit | null>(null)
  const [f, setF] = useState({ min: '1', max: '1', questid: '0', chance: '10000' })
  useEffect(() => {
    if (row === null) return
    if (row === 'new') {
      setMob(defaultMob)
      setItem(defaultItem)
      setF({ min: '1', max: '1', questid: '0', chance: '10000' })
    } else {
      setMob({ id: row.dropperid, name: row.mobName ?? '' })
      setItem({ id: row.itemid, name: row.itemid === 0 ? '楓幣' : (row.itemName ?? '') })
      setF({ min: String(row.minimum_quantity), max: String(row.maximum_quantity), questid: String(row.questid), chance: String(row.chance) })
    }
    save.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [row])

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!mob || !item) return
    save.mutate(
      {
        id: row && row !== 'new' ? row.id : undefined,
        patch: { dropperid: mob.id, itemid: item.id, minimum_quantity: Number(f.min), maximum_quantity: Number(f.max), questid: Number(f.questid), chance: Number(f.chance) },
      },
      { onSuccess: onClose },
    )
  }

  return (
    <Dialog open={row !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="sm:max-w-lg">
        <form onSubmit={submit} className="flex flex-col gap-4">
          <DialogHeader>
            <DialogTitle>{row === 'new' ? '新增掉寶' : `編輯掉寶 #${typeof row === 'object' && row ? row.id : ''}`}</DialogTitle>
            <DialogDescription>存檔後會清掉掉寶快取，下一隻被打死的怪就用新資料。</DialogDescription>
          </DialogHeader>
          <div className="flex flex-col gap-1">
            <Label className="text-xs">怪物</Label>
            <NamePicker kind="mobs" value={mob?.id ?? 0} valueName={mob?.name} onChange={setMob} />
          </div>
          <div className="flex flex-col gap-1">
            <Label className="text-xs">道具（輸入 0 並按 Enter = 楓幣）</Label>
            <NamePicker kind="items" value={item?.id ?? -1} valueName={item ? (item.id === 0 ? '楓幣' : item.name) : null} onChange={(h) => setItem(h ? { id: h.id, name: h.id === 0 ? '楓幣' : h.name } : null)} />
          </div>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            <NumField id="drop-min" label="最小數量" value={f.min} onChange={(v) => setF((s) => ({ ...s, min: v }))} />
            <NumField id="drop-max" label="最大數量" value={f.max} onChange={(v) => setF((s) => ({ ...s, max: v }))} />
            <NumField id="drop-quest" label="任務 ID" value={f.questid} onChange={(v) => setF((s) => ({ ...s, questid: v }))} hint="0 = 不限" />
            <NumField id="drop-chance" label="機率" value={f.chance} onChange={(v) => setF((s) => ({ ...s, chance: v }))} hint={Number.isFinite(Number(f.chance)) ? chancePercent(Number(f.chance)) : ''} />
          </div>
          {save.isError && (
            <Alert variant="destructive">
              <AlertTitle>存檔失敗</AlertTitle>
              <AlertDescription>{errorMessage(save.error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter>
            <Button type="submit" size="sm" disabled={save.isPending || !mob || !item}>
              {save.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              存檔並重載掉寶
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

/* ---------------------------------------------------------------------- */
/* 全域掉寶                                                                 */
/* ---------------------------------------------------------------------- */

function GlobalDropsTab() {
  const list = useGlobalDrops()
  const del = useDeleteGlobalDrop()
  const [editing, setEditing] = useState<GlobalDropRow | 'new' | null>(null)
  // 道具 0 是點數，在「打怪點數」分頁
  const rows = useMemo(() => (list.data ?? []).filter((r) => r.itemid !== 0), [list.data])

  const columns = useMemo<ColumnDef<GlobalDropRow, unknown>[]>(
    () => [
      { accessorKey: 'id', header: 'ID', meta: { className: 'tabular-nums text-right w-16' } },
      { id: 'item', header: '道具', accessorFn: (r) => r.itemName ?? String(r.itemid), cell: ({ row }) => <ItemLabel id={row.original.itemid} name={row.original.itemName} /> },
      { accessorKey: 'continent', header: '範圍', meta: { className: 'tabular-nums' }, cell: ({ getValue }) => ((getValue() as number) < 0 ? '全部' : String(getValue())) },
      { accessorKey: 'dropType', header: '類型', meta: { className: 'tabular-nums' } },
      { id: 'qty', header: '數量', accessorFn: (r) => r.minimum_quantity, cell: ({ row }) => <span className="tabular-nums">{row.original.minimum_quantity}–{row.original.maximum_quantity}</span> },
      { accessorKey: 'chance', header: '機率', meta: { className: 'tabular-nums text-right' }, cell: ({ getValue }) => chancePercent(getValue() as number) },
      { accessorKey: 'comments', header: '備註' },
      {
        id: 'actions',
        header: '',
        enableSorting: false,
        cell: ({ row }) => (
          <div className="flex justify-end gap-1">
            <Button size="icon-xs" variant="ghost" title="編輯" onClick={() => setEditing(row.original)}>
              <Pencil />
            </Button>
            <Button size="icon-xs" variant="ghost" title="刪除" disabled={del.isPending} onClick={() => window.confirm(`刪除這筆全域掉寶（#${row.original.id}）？`) && del.mutate(row.original.id)}>
              <Trash2 />
            </Button>
          </div>
        ),
      },
    ],
    [del],
  )

  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap items-center gap-2">
        <Button size="sm" onClick={() => setEditing('new')}>
          <Plus data-icon="inline-start" />
          新增全域掉寶
        </Button>
        <span className="ml-auto text-xs text-muted-foreground">所有怪都可能掉；範圍 -1 = 全部，1 位數 = 大洲、2 位數 = 區域、3 位數 = 地圖前綴。chance 為 0 的列不會載入。</span>
      </div>
      <QueryError error={list.error} />
      <DataTable columns={columns} data={rows} getRowId={(r) => String(r.id)} loading={list.isPending} emptyMessage="沒有全域掉寶" />
      <GlobalDropDialog row={editing} onClose={() => setEditing(null)} />
    </div>
  )
}

function GlobalDropDialog({ row, onClose }: { row: GlobalDropRow | 'new' | null; onClose: () => void }) {
  const save = useSaveGlobalDrop()
  const [item, setItem] = useState<NameHit | null>(null)
  const [f, setF] = useState({ continent: '-1', dropType: '0', min: '1', max: '1', questid: '0', chance: '10000', comments: '' })
  useEffect(() => {
    if (row === null) return
    if (row === 'new') {
      setItem(null)
      setF({ continent: '-1', dropType: '0', min: '1', max: '1', questid: '0', chance: '10000', comments: '' })
    } else {
      setItem({ id: row.itemid, name: row.itemName ?? '' })
      setF({ continent: String(row.continent), dropType: String(row.dropType), min: String(row.minimum_quantity), max: String(row.maximum_quantity), questid: String(row.questid), chance: String(row.chance), comments: row.comments ?? '' })
    }
    save.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [row])

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!item) return
    save.mutate(
      {
        id: row && row !== 'new' ? row.id : undefined,
        patch: { continent: Number(f.continent), dropType: Number(f.dropType), itemid: item.id, minimum_quantity: Number(f.min), maximum_quantity: Number(f.max), questid: Number(f.questid), chance: Number(f.chance), comments: f.comments },
      },
      { onSuccess: onClose },
    )
  }

  return (
    <Dialog open={row !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="sm:max-w-lg">
        <form onSubmit={submit} className="flex flex-col gap-4">
          <DialogHeader>
            <DialogTitle>{row === 'new' ? '新增全域掉寶' : `編輯全域掉寶 #${typeof row === 'object' && row ? row.id : ''}`}</DialogTitle>
          </DialogHeader>
          <div className="flex flex-col gap-1">
            <Label className="text-xs">道具</Label>
            <NamePicker kind="items" value={item?.id ?? 0} valueName={item?.name} onChange={setItem} />
          </div>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
            <NumField id="g-continent" label="範圍" value={f.continent} onChange={(v) => setF((s) => ({ ...s, continent: v }))} hint="-1 = 全部" />
            <NumField id="g-type" label="類型" value={f.dropType} onChange={(v) => setF((s) => ({ ...s, dropType: v }))} />
            <NumField id="g-quest" label="任務 ID" value={f.questid} onChange={(v) => setF((s) => ({ ...s, questid: v }))} />
            <NumField id="g-min" label="最小數量" value={f.min} onChange={(v) => setF((s) => ({ ...s, min: v }))} />
            <NumField id="g-max" label="最大數量" value={f.max} onChange={(v) => setF((s) => ({ ...s, max: v }))} />
            <NumField id="g-chance" label="機率" value={f.chance} onChange={(v) => setF((s) => ({ ...s, chance: v }))} hint={Number.isFinite(Number(f.chance)) ? chancePercent(Number(f.chance)) : ''} />
          </div>
          <div className="flex flex-col gap-1">
            <Label htmlFor="g-comments" className="text-xs">
              備註
            </Label>
            <Input id="g-comments" value={f.comments} onChange={(e) => setF((s) => ({ ...s, comments: e.target.value }))} maxLength={45} className="h-8 text-xs" />
          </div>
          {save.isError && (
            <Alert variant="destructive">
              <AlertTitle>存檔失敗</AlertTitle>
              <AlertDescription>{errorMessage(save.error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter>
            <Button type="submit" size="sm" disabled={save.isPending || !item}>
              {save.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              存檔並重載掉寶
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
