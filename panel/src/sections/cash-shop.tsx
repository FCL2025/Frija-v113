import { useEffect, useMemo, useState, type FormEvent } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { LoaderCircle, Pencil, Plus, Save, Search, Trash2 } from 'lucide-react'
import { NumField, Pager } from '@/components/data-fields'
import { DataTable } from '@/components/data-table'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { StatusBadge } from '@/components/status-badge'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { errorMessage } from '@/lib/api'
import { formatNumber } from '@/lib/format'
import { useCashItems, useDeleteCashItem, useSaveCashItem } from '@/lib/queries'
import type { CashItemRow, NameHit } from '@/lib/types'

const PAGE_SIZE = 50

export function CashShopSection() {
  return (
    <div className="flex flex-col gap-4">
      <PageHeader title="商城" description="cashshop_modified_items；存檔後自動重載" />
      <CashTab />
    </div>
  )
}

function CashTab() {
  const [q, setQ] = useState('')
  const [filter, setFilter] = useState('')
  const [page, setPage] = useState(1)
  const [dq, setDq] = useState('')
  useEffect(() => {
    const t = setTimeout(() => setDq(q), 350)
    return () => clearTimeout(t)
  }, [q])
  useEffect(() => setPage(1), [dq, filter])
  const list = useCashItems(dq, filter, page, PAGE_SIZE)
  const del = useDeleteCashItem()
  const [editing, setEditing] = useState<CashItemRow | 'new' | null>(null)

  const columns = useMemo<ColumnDef<CashItemRow, unknown>[]>(
    () => [
      { accessorKey: 'serial', header: 'SN', meta: { className: 'tabular-nums w-24' } },
      {
        id: 'item',
        header: '道具',
        accessorFn: (r) => r.name,
        cell: ({ row }) => (
          <span>
            {row.original.name}
            <span className="ml-1 font-mono text-xs text-muted-foreground">{row.original.resolvedItemId || ''}</span>
          </span>
        ),
      },
      {
        id: 'price',
        header: '價格',
        accessorFn: (r) => r.effectivePrice ?? -1,
        meta: { className: 'tabular-nums text-right' },
        cell: ({ row }) => (
          <span>
            {row.original.effectivePrice === null ? '—' : formatNumber(row.original.effectivePrice)}
            {row.original.discount_price >= 0 && <span className="ml-1 text-[10px] text-amber-600 dark:text-amber-400">折扣</span>}
            {row.original.meso > 0 && <span className="ml-1 text-[10px] text-muted-foreground">楓幣</span>}
          </span>
        ),
      },
      {
        id: 'flags',
        header: '狀態',
        enableSorting: false,
        cell: ({ row }) => (
          <div className="flex flex-wrap gap-1">
            {row.original.showup > 0 ? <StatusBadge tone="good">上架</StatusBadge> : <StatusBadge tone="neutral">隱藏</StatusBadge>}
            {row.original.mark === 0 && <StatusBadge tone="warning">NEW</StatusBadge>}
            {row.original.package > 0 && <StatusBadge tone="neutral">套組</StatusBadge>}
          </div>
        ),
      },
      { accessorKey: 'period', header: '天數', meta: { className: 'tabular-nums text-right' }, cell: ({ getValue }) => (getValue() as number) || '' },
      { accessorKey: 'count', header: '數量', meta: { className: 'tabular-nums text-right' }, cell: ({ getValue }) => (getValue() as number) || '' },
      {
        id: 'actions',
        header: '',
        enableSorting: false,
        cell: ({ row }) => (
          <div className="flex justify-end gap-1">
            <Button size="icon-xs" variant="ghost" title="編輯" onClick={() => setEditing(row.original)}>
              <Pencil />
            </Button>
            <Button size="icon-xs" variant="ghost" title="刪除" disabled={del.isPending} onClick={() => window.confirm(`刪除 SN ${row.original.serial} 的修改資料？（商城會回到 Commodity.img 的原始設定）`) && del.mutate(row.original.serial)}>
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
        <div className="relative min-w-64 flex-1">
          <Search className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" aria-hidden />
          <Input value={q} onChange={(e) => setQ(e.target.value)} placeholder="名稱 / SN / 道具 id" className="pl-8" />
        </div>
        <Select value={filter || 'all'} onValueChange={(v) => setFilter(v === 'all' ? '' : v)}>
          <SelectTrigger size="sm" className="w-32" aria-label="篩選">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="all">全部</SelectItem>
            <SelectItem value="showup">上架中</SelectItem>
            <SelectItem value="hidden">隱藏</SelectItem>
            <SelectItem value="discount">有折扣</SelectItem>
          </SelectContent>
        </Select>
        <Button size="sm" onClick={() => setEditing('new')}>
          <Plus data-icon="inline-start" />
          新增
        </Button>
        {del.isError && <span className="text-xs text-red-600 dark:text-red-400">{errorMessage(del.error)}</span>}
      </div>
      <QueryError error={list.error} />
      <DataTable columns={columns} data={list.data?.items ?? []} getRowId={(r) => String(r.serial)} loading={list.isPending} emptyMessage="沒有符合的商城道具" />
      {list.data && <Pager page={list.data.page} size={list.data.size} total={list.data.total} onPage={setPage} />}
      <p className="text-xs text-muted-foreground">分頁載入（每頁 {PAGE_SIZE} 筆）。存檔後會重讀 cashshop_modified_items 進記憶體；已開著商城的玩家要重開商城。</p>
      <CashDialog row={editing} onClose={() => setEditing(null)} />
    </div>
  )
}

const CASH_FIELDS: { key: keyof CashItemRow; label: string; hint?: string }[] = [
  { key: 'discount_price', label: '折扣價', hint: '-1 = 不折扣' },
  { key: 'meso', label: '楓幣價', hint: '>0 時以楓幣計價' },
  { key: 'mark', label: '標記', hint: '0 = NEW，-1 = 無' },
  { key: 'priority', label: '優先', hint: '>= 0 會加上 0x10 旗標' },
  { key: 'period', label: '天數', hint: '0 = 用原設定' },
  { key: 'count', label: '數量', hint: '0 = 用原設定' },
  { key: 'gender', label: '性別', hint: '0 男 1 女 2 不限' },
  { key: 'extra_flags', label: 'extra_flags' },
  { key: 'unk_1', label: 'unk_1' },
  { key: 'unk_2', label: 'unk_2' },
  { key: 'unk_3', label: 'unk_3' },
]

function CashDialog({ row, onClose }: { row: CashItemRow | 'new' | null; onClose: () => void }) {
  const save = useSaveCashItem()
  const [serial, setSerial] = useState('')
  const [name, setName] = useState('')
  const [item, setItem] = useState<NameHit | null>(null)
  const [showup, setShowup] = useState('1')
  const [pkg, setPkg] = useState('0')
  const [f, setF] = useState<Record<string, string>>({})
  useEffect(() => {
    if (row === null) return
    if (row === 'new') {
      setSerial('')
      setName('')
      setItem(null)
      setShowup('1')
      setPkg('0')
      const d: Record<string, string> = {}
      for (const c of CASH_FIELDS) d[c.key] = c.key === 'discount_price' || c.key === 'mark' || c.key === 'priority' ? '-1' : c.key === 'gender' ? '2' : '0'
      setF(d)
    } else {
      setSerial(String(row.serial))
      setName(row.name)
      setItem(row.itemid > 0 ? { id: row.itemid, name: row.itemName ?? '' } : null)
      setShowup(String(row.showup))
      setPkg(String(row.package))
      const d: Record<string, string> = {}
      for (const c of CASH_FIELDS) d[c.key] = String(row[c.key])
      setF(d)
    }
    save.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [row])

  function submit(e: FormEvent) {
    e.preventDefault()
    const patch: Record<string, unknown> = { name, showup: Number(showup), package: Number(pkg), itemid: item?.id ?? 0 }
    for (const c of CASH_FIELDS) patch[c.key] = Number(f[c.key]) || 0
    save.mutate({ serial: Number(serial), create: row === 'new', patch }, { onSuccess: onClose })
  }

  return (
    <Dialog open={row !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90svh] overflow-y-auto sm:max-w-2xl">
        <form onSubmit={submit} className="flex flex-col gap-4">
          <DialogHeader>
            <DialogTitle>{row === 'new' ? '新增商城修改資料' : `商城 SN ${typeof row === 'object' && row ? row.serial : ''}`}</DialogTitle>
            <DialogDescription>這張表覆蓋 Commodity.img 的設定：折扣價、上架與否、天數等；0 / -1 代表沿用原始值。填 Commodity.img 沒有的 SN 就是新增商品：前三碼是分頁（例如 200 帽子、203 長袍、208 武器），要選道具並在折扣價填售價，玩家不用更新 WZ。</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3">
            <div className="flex flex-col gap-1">
              <Label htmlFor="cs-serial" className="text-xs">
                SN（serial）
              </Label>
              <Input id="cs-serial" type="number" inputMode="numeric" value={serial} onChange={(e) => setSerial(e.target.value)} disabled={row !== 'new'} className="h-8 font-mono text-xs" required />
            </div>
            <div className="col-span-2 flex flex-col gap-1">
              <Label htmlFor="cs-name" className="text-xs">
                名稱
              </Label>
              <Input id="cs-name" value={name} onChange={(e) => setName(e.target.value)} maxLength={70} className="h-8 text-xs" />
            </div>
            <div className="col-span-2 flex flex-col gap-1 sm:col-span-3">
              <Label className="text-xs">道具（留空 = 用 Commodity.img 的道具）</Label>
              <NamePicker kind="items" value={item?.id ?? 0} valueName={item?.name} onChange={setItem} />
            </div>
            <div className="flex flex-col gap-1">
              <Label className="text-xs">上架</Label>
              <Select value={showup} onValueChange={setShowup}>
                <SelectTrigger size="sm" className="h-8 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="1">上架（用這裡的設定）</SelectItem>
                  <SelectItem value="0">隱藏 / 沿用原設定</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="flex flex-col gap-1">
              <Label className="text-xs">套組</Label>
              <Select value={pkg} onValueChange={setPkg}>
                <SelectTrigger size="sm" className="h-8 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="0">否</SelectItem>
                  <SelectItem value="1">是</SelectItem>
                </SelectContent>
              </Select>
            </div>
            {CASH_FIELDS.map((c) => (
              <NumField key={c.key} id={`cs-${c.key}`} label={c.label} value={f[c.key] ?? ''} onChange={(v) => setF((s) => ({ ...s, [c.key]: v }))} hint={c.hint} />
            ))}
          </div>
          {save.isError && (
            <Alert variant="destructive">
              <AlertTitle>存檔失敗</AlertTitle>
              <AlertDescription>{errorMessage(save.error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter>
            <Button type="submit" size="sm" disabled={save.isPending || !serial}>
              {save.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              存檔並重載商城
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
