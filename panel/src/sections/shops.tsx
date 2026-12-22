import { ItemLabel, NumField } from '@/components/data-fields'
import { useEffect, useMemo, useState } from 'react'
import { ArrowDown, ArrowUp, LoaderCircle, Pencil, Plus, Save, Search, Trash2 } from 'lucide-react'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { errorMessage } from '@/lib/api'
import { formatNumber } from '@/lib/format'
import {
  useAddShopItem,
  useCreateShop,
  useDeleteShop,
  useDeleteShopItem,
  useReorderShop,
  useShop,
  useShops,
  useUpdateShopItem,
} from '@/lib/queries'
import type { NameHit, ShopItemRow } from '@/lib/types'
import { cn } from '@/lib/utils'

export function ShopsSection() {
  return (
    <div className="flex flex-col gap-4">
      <PageHeader title="商店" description="shops + shopitems；每次寫入後自動清掉對應的快取" />
      <ShopsTab />
    </div>
  )
}

function ShopsTab() {
  const shops = useShops()
  const [q, setQ] = useState('')
  const [selected, setSelected] = useState<number | null>(null)
  const create = useCreateShop()
  const [newNpc, setNewNpc] = useState<NameHit | null>(null)
  const needle = q.trim().toLowerCase()
  const rows = useMemo(
    () => (shops.data ?? []).filter((s) => !needle || String(s.shopid).startsWith(needle) || String(s.npcid).startsWith(needle) || (s.npcName ?? '').toLowerCase().includes(needle)),
    [shops.data, needle],
  )

  return (
    <div className="grid gap-4 xl:grid-cols-[20rem_1fr]">
      <div className="flex flex-col gap-2">
        <div className="relative">
          <Search className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" aria-hidden />
          <Input value={q} onChange={(e) => setQ(e.target.value)} placeholder="NPC 名稱 / NPC id / 商店 id" className="pl-8" />
        </div>
        <QueryError error={shops.error} />
        <Card className="gap-2 py-2">
          <CardContent className="px-1">
            <ul className="flex max-h-[55svh] flex-col gap-0.5 overflow-y-auto">
              {rows.map((s) => (
                <li key={s.shopid}>
                  <button
                    type="button"
                    onClick={() => setSelected(s.shopid)}
                    className={cn('flex w-full items-center gap-2 rounded-md px-2 py-1.5 text-left text-sm hover:bg-muted', selected === s.shopid && 'bg-accent text-accent-foreground')}
                  >
                    <span className="truncate">{s.npcName ?? <span className="text-muted-foreground">（未知 NPC）</span>}</span>
                    <span className="ml-auto shrink-0 text-[11px] text-muted-foreground tabular-nums">
                      #{s.shopid} · {s.items} 項
                    </span>
                  </button>
                </li>
              ))}
              {shops.data && rows.length === 0 && <li className="px-2 py-3 text-xs text-muted-foreground">沒有符合的商店</li>}
            </ul>
          </CardContent>
        </Card>
        <form
          className="flex flex-col gap-2 rounded-lg border p-2"
          onSubmit={(e) => {
            e.preventDefault()
            if (!newNpc) return
            create.mutate(newNpc.id, {
              onSuccess: (r) => {
                setNewNpc(null)
                if (r.shopid) setSelected(r.shopid)
              },
            })
          }}
        >
          <Label className="text-xs">為 NPC 建立商店</Label>
          <NamePicker kind="npcs" value={newNpc?.id ?? 0} valueName={newNpc?.name} onChange={setNewNpc} placeholder="NPC 名稱或 id" />
          <Button type="submit" size="sm" variant="secondary" disabled={!newNpc || create.isPending}>
            <Plus data-icon="inline-start" />
            建立商店
          </Button>
          {create.isError && <span className="text-xs text-red-600 dark:text-red-400">{errorMessage(create.error)}</span>}
        </form>
      </div>
      <div className="min-w-0">
        {selected === null ? (
          <Card className="py-10">
            <CardContent className="text-center text-sm text-muted-foreground">從左側選一間商店</CardContent>
          </Card>
        ) : (
          <ShopEditor shopid={selected} onDeleted={() => setSelected(null)} />
        )}
      </div>
    </div>
  )
}

function ShopEditor({ shopid, onDeleted }: { shopid: number; onDeleted: () => void }) {
  const shop = useShop(shopid)
  const add = useAddShopItem()
  const update = useUpdateShopItem()
  const del = useDeleteShopItem()
  const reorder = useReorderShop()
  const delShop = useDeleteShop()
  const [newItem, setNewItem] = useState<NameHit | null>(null)
  const [newPrice, setNewPrice] = useState('0')
  const [editing, setEditing] = useState<ShopItemRow | null>(null)
  const items = shop.data?.items ?? []

  function move(index: number, dir: -1 | 1) {
    const ids = items.map((i) => i.shopitemid)
    const j = index + dir
    if (j < 0 || j >= ids.length) return
    ;[ids[index], ids[j]] = [ids[j], ids[index]]
    reorder.mutate({ shopid, ids })
  }

  const busy = add.isPending || update.isPending || del.isPending || reorder.isPending
  const err = add.error ?? update.error ?? del.error ?? reorder.error ?? delShop.error

  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap items-center gap-2">
        <h2 className="text-base font-medium">
          {shop.data?.npcName ?? '…'} <span className="text-sm font-normal text-muted-foreground">商店 #{shopid} · NPC {shop.data?.npcid}</span>
        </h2>
        <Button size="sm" variant="ghost" className="ml-auto text-red-600 dark:text-red-400" disabled={delShop.isPending} onClick={() => window.confirm(`刪除整間商店 #${shopid} 與它的 ${items.length} 個品項？`) && delShop.mutate(shopid, { onSuccess: onDeleted })}>
          <Trash2 data-icon="inline-start" />
          刪除商店
        </Button>
      </div>
      <QueryError error={shop.error} />
      {err && (
        <Alert variant="destructive">
          <AlertTitle>操作失敗</AlertTitle>
          <AlertDescription>{errorMessage(err)}</AlertDescription>
        </Alert>
      )}
      <div className="overflow-x-auto rounded-lg border">
        <table className="w-full text-sm">
          <thead className="bg-muted/50 text-xs text-muted-foreground">
            <tr>
              <th className="px-2 py-1.5 text-left">#</th>
              <th className="px-2 py-1.5 text-left">道具</th>
              <th className="px-2 py-1.5 text-right">價格</th>
              <th className="px-2 py-1.5 text-right">pitch</th>
              <th className="px-2 py-1.5 text-left">需求道具</th>
              <th className="px-2 py-1.5 text-right">position</th>
              <th className="px-2 py-1.5" />
            </tr>
          </thead>
          <tbody className="divide-y">
            {items.map((it, i) => (
              <tr key={it.shopitemid} className="hover:bg-muted/30">
                <td className="px-2 py-1 text-xs text-muted-foreground tabular-nums">{i + 1}</td>
                <td className="px-2 py-1">
                  <ItemLabel id={it.itemid} name={it.itemName} />
                </td>
                <td className="px-2 py-1 text-right tabular-nums">{formatNumber(it.price)}</td>
                <td className="px-2 py-1 text-right tabular-nums">{it.pitch}</td>
                <td className="px-2 py-1 text-xs">{it.reqitem > 0 ? <span>{it.reqitemName ?? it.reqitem} × {it.reqitemq}</span> : <span className="text-muted-foreground">—</span>}</td>
                <td className="px-2 py-1 text-right font-mono text-xs text-muted-foreground tabular-nums">{it.position}</td>
                <td className="px-2 py-1">
                  <div className="flex justify-end gap-0.5">
                    <Button size="icon-xs" variant="ghost" title="上移" disabled={busy || i === 0} onClick={() => move(i, -1)}>
                      <ArrowUp />
                    </Button>
                    <Button size="icon-xs" variant="ghost" title="下移" disabled={busy || i === items.length - 1} onClick={() => move(i, 1)}>
                      <ArrowDown />
                    </Button>
                    <Button size="icon-xs" variant="ghost" title="編輯" onClick={() => setEditing(it)}>
                      <Pencil />
                    </Button>
                    <Button size="icon-xs" variant="ghost" title="移除" disabled={busy} onClick={() => del.mutate(it.shopitemid)}>
                      <Trash2 />
                    </Button>
                  </div>
                </td>
              </tr>
            ))}
            {shop.data && items.length === 0 && (
              <tr>
                <td colSpan={7} className="px-2 py-6 text-center text-sm text-muted-foreground">
                  這間商店沒有品項
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      <form
        className="flex flex-wrap items-end gap-2 rounded-lg border p-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (!newItem) return
          add.mutate({ shopid, patch: { itemid: newItem.id, price: Number(newPrice) || 0 } }, { onSuccess: () => setNewItem(null) })
        }}
      >
        <div className="flex min-w-64 flex-1 flex-col gap-1">
          <Label className="text-xs">加入道具（排在最後，position 自動 +4）</Label>
          <NamePicker kind="items" value={newItem?.id ?? 0} valueName={newItem?.name} onChange={setNewItem} />
        </div>
        <NumField id="shop-new-price" label="價格" value={newPrice} onChange={setNewPrice} />
        <Button type="submit" size="sm" disabled={!newItem || busy}>
          <Plus data-icon="inline-start" />
          加入
        </Button>
      </form>
      <p className="text-xs text-muted-foreground">每次改動都會清掉商店快取（MapleShopFactory.clear），玩家下次開店就是新內容；已開著的商店視窗要重開。</p>
      <ShopItemDialog row={editing} onClose={() => setEditing(null)} onSave={(patch) => editing && update.mutate({ shopitemid: editing.shopitemid, patch }, { onSuccess: () => setEditing(null) })} pending={update.isPending} error={update.error} />
    </div>
  )
}

function ShopItemDialog({ row, onClose, onSave, pending, error }: { row: ShopItemRow | null; onClose: () => void; onSave: (patch: { price: number; pitch: number; reqitem: number; reqitemq: number; itemid: number }) => void; pending: boolean; error: unknown }) {
  const [item, setItem] = useState<NameHit | null>(null)
  const [req, setReq] = useState<NameHit | null>(null)
  const [f, setF] = useState({ price: '0', pitch: '0', reqitemq: '0' })
  useEffect(() => {
    if (!row) return
    setItem({ id: row.itemid, name: row.itemName ?? '' })
    setReq(row.reqitem > 0 ? { id: row.reqitem, name: row.reqitemName ?? '' } : null)
    setF({ price: String(row.price), pitch: String(row.pitch), reqitemq: String(row.reqitemq) })
  }, [row])
  return (
    <Dialog open={row !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="sm:max-w-lg">
        <form
          onSubmit={(e) => {
            e.preventDefault()
            if (!item) return
            onSave({ itemid: item.id, price: Number(f.price) || 0, pitch: Number(f.pitch) || 0, reqitem: req?.id ?? 0, reqitemq: req ? Number(f.reqitemq) || 0 : 0 })
          }}
          className="flex flex-col gap-4"
        >
          <DialogHeader>
            <DialogTitle>編輯品項 #{row?.shopitemid}</DialogTitle>
          </DialogHeader>
          <div className="flex flex-col gap-1">
            <Label className="text-xs">道具</Label>
            <NamePicker kind="items" value={item?.id ?? 0} valueName={item?.name} onChange={setItem} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <NumField id="si-price" label="價格（楓幣）" value={f.price} onChange={(v) => setF((s) => ({ ...s, price: v }))} />
            <NumField id="si-pitch" label="pitch" value={f.pitch} onChange={(v) => setF((s) => ({ ...s, pitch: v }))} hint="以其他道具計價時的單位" />
          </div>
          <div className="flex flex-col gap-1">
            <Label className="text-xs">需求道具（以物易物；留空 = 用楓幣）</Label>
            <NamePicker kind="items" value={req?.id ?? 0} valueName={req?.name} onChange={setReq} />
          </div>
          {req && <NumField id="si-reqq" label="需求數量" value={f.reqitemq} onChange={(v) => setF((s) => ({ ...s, reqitemq: v }))} />}
          {error != null && (
            <Alert variant="destructive">
              <AlertTitle>存檔失敗</AlertTitle>
              <AlertDescription>{errorMessage(error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter>
            <Button type="submit" size="sm" disabled={pending || !item}>
              {pending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              存檔
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
