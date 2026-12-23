import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { LoaderCircle, Plus, Save, Search, Trash2, X } from 'lucide-react'
import { ItemLabel } from '@/components/data-fields'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Switch } from '@/components/ui/switch'
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table'
import { errorMessage } from '@/lib/api'
import { formatNumber } from '@/lib/format'
import { PERCENT_TOTAL, percentText, toMillionths } from '@/lib/percent'
import { useCreateGachapon, useDeleteGachapon, useGachapon, useGachaponList, useSaveGachapon } from '@/lib/queries'
import type { GachaponMachine, GachaponPatch, NameHit } from '@/lib/types'
import { cn } from '@/lib/utils'

const LEAVE = '這台轉蛋機的修改尚未存檔，確定要放棄？'

export function GachaponSection() {
  const list = useGachaponList()
  const [selected, setSelected] = useState<number | null>(null)
  const [dirty, setDirty] = useState(false)
  const [adding, setAdding] = useState(false)
  const current = selected ?? list.data?.[0]?.npcid ?? null

  useEffect(() => {
    if (!dirty) return
    const handler = (e: BeforeUnloadEvent) => e.preventDefault()
    window.addEventListener('beforeunload', handler)
    return () => window.removeEventListener('beforeunload', handler)
  }, [dirty])

  function select(npcid: number | null) {
    if (npcid !== current && dirty && !window.confirm(LEAVE)) return
    setDirty(false)
    setSelected(npcid)
  }

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="轉蛋機"
        description="一個 NPC 就是一台轉蛋機。存檔後立刻生效，下一次抽獎就用新的獎池"
        actions={
          <Button size="sm" onClick={() => setAdding(true)}>
            <Plus data-icon="inline-start" />
            新增轉蛋機
          </Button>
        }
      />
      <QueryError error={list.error} />
      <div className="grid items-start gap-4 xl:grid-cols-[18rem_1fr]">
        <Card className="py-2">
          <CardContent className="px-2">
            <ul className="flex max-h-[75svh] flex-col gap-0.5 overflow-y-auto" aria-label="轉蛋機清單">
              {list.data?.map((m) => (
                <li key={m.npcid}>
                  <button
                    type="button"
                    onClick={() => select(m.npcid)}
                    aria-current={current === m.npcid ? 'true' : undefined}
                    className={cn(
                      'flex w-full items-center gap-2 rounded-md px-2 py-1.5 text-left transition-colors hover:bg-muted',
                      current === m.npcid && 'bg-accent text-accent-foreground',
                    )}
                  >
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-sm">{m.name}</span>
                      <span className="block text-xs text-muted-foreground tabular-nums">
                        <span className="font-mono">{m.npcid}</span> · {formatNumber(m.prizes)} 個獎品
                      </span>
                    </span>
                    {!m.enabled ? <Badge variant="secondary">停用</Badge> : m.prizes === 0 && <Badge variant="outline">空的</Badge>}
                  </button>
                </li>
              ))}
              {list.data?.length === 0 && <li className="px-2 py-4 text-center text-sm text-muted-foreground">還沒有轉蛋機</li>}
            </ul>
          </CardContent>
        </Card>
        {current !== null && <MachineLoader key={current} npcid={current} onDirty={setDirty} onDeleted={() => { setDirty(false); setSelected(null) }} />}
      </div>
      <AddDialog
        open={adding}
        existing={list.data?.map((m) => m.npcid) ?? []}
        onClose={() => setAdding(false)}
        onCreated={(npcid) => {
          setAdding(false)
          select(npcid)
        }}
      />
    </div>
  )
}

function MachineLoader({ npcid, onDirty, onDeleted }: { npcid: number; onDirty: (dirty: boolean) => void; onDeleted: () => void }) {
  const machine = useGachapon(npcid)
  if (machine.error) return <QueryError error={machine.error} />
  if (!machine.data) return <div className="p-4 text-sm text-muted-foreground">載入中…</div>
  return <MachineEditor machine={machine.data} onDirty={onDirty} onDeleted={onDeleted} />
}

/* ---------------------------------------------------------------------- */
/* 編輯一台                                                                 */
/* ---------------------------------------------------------------------- */

interface PrizeDraft {
  key: number
  itemid: number
  itemName: string | null
  quantity: string
  /** 百分比，空白 = 平分剩下的機率 */
  chance: string
  announce: boolean
  missing: boolean
}

interface Draft {
  name: string
  enabled: boolean
  ticket: number
  ticketName: string | null
  ticketCount: string
  minLevel: string
  maxLevel: string
  prizes: PrizeDraft[]
}

let nextKey = 0

function toDraft(m: GachaponMachine): Draft {
  return {
    name: m.name,
    enabled: m.enabled,
    ticket: m.ticket,
    ticketName: m.ticketName,
    ticketCount: String(m.ticket_count),
    minLevel: String(m.min_level),
    maxLevel: String(m.max_level),
    prizes: m.prizes.map((p) => ({
      key: nextKey++,
      itemid: p.itemid,
      itemName: p.itemName,
      quantity: String(p.quantity),
      chance: p.chance === null ? '' : String(p.chance / 10_000),
      announce: p.announce,
      missing: p.missing,
    })),
  }
}

function toPatch(d: Draft): GachaponPatch {
  return {
    name: d.name.trim(),
    enabled: d.enabled,
    ticket: d.ticket,
    ticket_count: Number(d.ticketCount),
    min_level: Number(d.minLevel),
    max_level: Number(d.maxLevel),
    prizes: d.prizes.map((p) => ({
      itemid: p.itemid,
      quantity: Number(p.quantity),
      chance: p.chance.trim() === '' ? null : toMillionths(p.chance),
      announce: p.announce,
    })),
  }
}

/** 與後端的 GachaponApi 相同：指定的加起來不能超過 100%，留空的平分剩下的 */
function odds(prizes: PrizeDraft[]) {
  let fixed = 0
  let blank = 0
  let invalid = false
  for (const p of prizes) {
    if (p.chance.trim() === '') {
      blank++
      continue
    }
    const n = toMillionths(p.chance)
    if (n === null) invalid = true
    else fixed += n
  }
  const rest = PERCENT_TOTAL - fixed
  const problem = invalid
    ? '有獎品的機率不正確，請輸入 0.0001 到 100，最多四位小數'
    : rest < 0
      ? `指定的機率加起來是 ${percentText(fixed)}，不能超過 100%`
      : prizes.length > 0 && blank === 0 && rest > 0
        ? `指定的機率加起來只有 ${percentText(fixed)}，必須剛好 100%，或讓至少一個獎品留空`
        : blank > 0 && rest === 0
          ? '沒有剩下的機率可以分給留空的獎品'
          : null
  return { fixed, blank, rest, share: blank > 0 ? Math.max(0, rest) / blank : 0, problem }
}

function MachineEditor({ machine, onDirty, onDeleted }: { machine: GachaponMachine; onDirty: (dirty: boolean) => void; onDeleted: () => void }) {
  const save = useSaveGachapon()
  const del = useDeleteGachapon()
  const [draft, setDraft] = useState(() => toDraft(machine))
  const [saved, setSaved] = useState(() => JSON.stringify(toPatch(draft)))
  const [filter, setFilter] = useState('')
  const patch = useMemo(() => toPatch(draft), [draft])
  const dirty = JSON.stringify(patch) !== saved
  const chances = useMemo(() => odds(draft.prizes), [draft.prizes])
  const missing = draft.prizes.filter((p) => p.missing).length

  useEffect(() => onDirty(dirty), [dirty, onDirty])

  const set = (v: Partial<Draft>) => setDraft((d) => ({ ...d, ...v }))
  const setPrize = (key: number, v: Partial<PrizeDraft>) =>
    setDraft((d) => ({ ...d, prizes: d.prizes.map((p) => (p.key === key ? { ...p, ...v } : p)) }))

  function add(hit: NameHit | null) {
    if (!hit) return
    // 新的放最上面，才看得到
    setDraft((d) => ({
      ...d,
      prizes: [{ key: nextKey++, itemid: hit.id, itemName: hit.name || null, quantity: '1', chance: '', announce: false, missing: false }, ...d.prizes],
    }))
    setFilter('')
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    if (chances.problem) return
    save.mutate(
      { npcid: machine.npcid, patch },
      {
        onSuccess: (res) => {
          const fresh = toDraft(res)
          setDraft(fresh)
          setSaved(JSON.stringify(toPatch(fresh)))
        },
      },
    )
  }

  function remove() {
    if (!window.confirm(`刪除「${machine.name}」和它的 ${machine.prizes.length} 個獎品？NPC 本身不受影響。只是暫時不用的話，可以改成停用。`)) return
    del.mutate(machine.npcid, { onSuccess: onDeleted })
  }

  const needle = filter.trim().toLowerCase()
  const rows = draft.prizes.filter((p) => !needle || String(p.itemid).startsWith(needle) || (p.itemName ?? '').toLowerCase().includes(needle))

  return (
    <form onSubmit={submit} className="grid min-w-0 items-start gap-4 min-[1800px]:grid-cols-[24rem_minmax(0,1fr)]">
      <Card>
        <CardHeader>
          <CardTitle>{machine.name}</CardTitle>
          <CardDescription>
            NPC {machine.npcName ?? '（未知）'} <span className="font-mono">{machine.npcid}</span>。地圖上沒有這個 NPC 時，用 GM 角色站到想放的位置，輸入{' '}
            <code>!pnpc {machine.npcid}</code> 就會永久放在那裡。
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          <div className="flex items-center justify-between gap-6">
            <div>
              <Label htmlFor="gacha-enabled">啟用</Label>
              <p className="mt-1 text-xs text-muted-foreground">
                {draft.enabled
                  ? '點這個 NPC 就會開啟轉蛋。'
                  : `停用中，點這個 NPC 會${machine.script ? '執行它自己的腳本' : '使用它原本的功能'}。`}
                {draft.enabled && machine.script && ' 它自己的腳本不會執行。'}
              </p>
            </div>
            <Switch id="gacha-enabled" checked={draft.enabled} onCheckedChange={(enabled) => set({ enabled })} />
          </div>
          <div className="grid gap-4 md:grid-cols-2">
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="gacha-name">名稱</Label>
              <Input id="gacha-name" value={draft.name} maxLength={50} required onChange={(e) => set({ name: e.target.value })} />
            </div>
            <div className="flex flex-col gap-1.5">
              <Label>轉蛋券</Label>
              <NamePicker
                kind="items"
                value={draft.ticket}
                valueName={draft.ticketName}
                onChange={(h) => set({ ticket: h?.id ?? 0, ticketName: h?.name ?? null })}
                placeholder="玩家要付出的道具"
                allowRawId={false}
              />
            </div>
          </div>
          <div className="grid grid-cols-3 gap-4">
            <Count id="gacha-ticket-count" label="每次使用幾張" min={1} max={1000} value={draft.ticketCount} onChange={(ticketCount) => set({ ticketCount })} />
            <Count id="gacha-min-level" label="最低等級" hint="0 = 不限制" min={0} max={999} value={draft.minLevel} onChange={(minLevel) => set({ minLevel })} />
            <Count id="gacha-max-level" label="最高等級" hint="0 = 不限制" min={0} max={999} value={draft.maxLevel} onChange={(maxLevel) => set({ maxLevel })} />
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>獎池</CardTitle>
          <CardDescription>機率留空的獎品，會平分其他獎品剩下的機率。只要替稀有獎品填機率就好。</CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          <div className="grid gap-3 md:grid-cols-2">
            <div className="flex flex-col gap-1.5">
              <Label>加入獎品</Label>
              <NamePicker kind="items" value={-1} onChange={add} placeholder="輸入道具或裝備的名稱、id" allowRawId={false} />
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="gacha-filter">在獎池裡尋找</Label>
              <div className="relative">
                <Search className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" aria-hidden />
                <Input
                  id="gacha-filter"
                  value={filter}
                  onChange={(e) => setFilter(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && e.preventDefault()}
                  className="pl-8"
                  placeholder="名稱或 id"
                />
              </div>
            </div>
          </div>

          <ChanceBar chances={chances} count={draft.prizes.length} />
          {missing > 0 && (
            <Alert variant="destructive">
              <AlertTitle>有 {missing} 個獎品不存在於這個版本</AlertTitle>
              <AlertDescription>
                <p>它們不會被抽到。存檔前必須先移除。</p>
                <Button type="button" size="sm" variant="outline" className="mt-2" onClick={() => set({ prizes: draft.prizes.filter((p) => !p.missing) })}>
                  全部移除
                </Button>
              </AlertDescription>
            </Alert>
          )}

          <div className="max-h-[60svh] overflow-auto rounded-lg border">
            <Table>
              <TableHeader className="sticky top-0 z-10 bg-background">
                <TableRow>
                  <TableHead>獎品</TableHead>
                  <TableHead className="w-24">數量</TableHead>
                  <TableHead className="w-32">機率（%）</TableHead>
                  <TableHead className="w-24 text-right">實際機率</TableHead>
                  <TableHead className="w-20 text-center" title="抽中時全伺服器廣播">廣播</TableHead>
                  <TableHead className="w-10" />
                </TableRow>
              </TableHeader>
              <TableBody>
                {rows.map((p) => {
                  const n = p.chance.trim() === '' ? chances.share : toMillionths(p.chance)
                  const label = p.itemName ?? String(p.itemid)
                  return (
                    <TableRow key={p.key} className={p.missing ? 'bg-red-500/10' : undefined}>
                      <TableCell className="whitespace-normal">
                        <ItemLabel id={p.itemid} name={p.itemName} />
                        {p.missing && <span className="ml-2 text-xs text-red-600 dark:text-red-400">不存在</span>}
                      </TableCell>
                      <TableCell>
                        <Input type="number" min={1} max={1000} required value={p.quantity} aria-label={`${label} 的數量`} onChange={(e) => setPrize(p.key, { quantity: e.target.value })} className="h-8 text-right tabular-nums" />
                      </TableCell>
                      <TableCell>
                        <Input inputMode="decimal" value={p.chance} placeholder="平分" aria-label={`${label} 的機率`} aria-invalid={n === null} onChange={(e) => setPrize(p.key, { chance: e.target.value })} className="h-8 text-right tabular-nums" />
                      </TableCell>
                      <TableCell className={cn('text-right tabular-nums', p.chance.trim() === '' && 'text-muted-foreground')}>{n === null ? '—' : percentText(n)}</TableCell>
                      <TableCell className="text-center">
                        <Switch checked={p.announce} aria-label={`抽中 ${label} 時廣播`} onCheckedChange={(announce) => setPrize(p.key, { announce })} />
                      </TableCell>
                      <TableCell>
                        <Button type="button" size="icon-xs" variant="ghost" title="移除" aria-label={`移除 ${label}`} onClick={() => set({ prizes: draft.prizes.filter((x) => x.key !== p.key) })}>
                          <X />
                        </Button>
                      </TableCell>
                    </TableRow>
                  )
                })}
                {rows.length === 0 && (
                  <TableRow>
                    <TableCell colSpan={6} className="py-8 text-center text-sm text-muted-foreground">
                      {draft.prizes.length === 0 ? '獎池是空的，玩家會看到「補貨中」。從上面的「加入獎品」開始。' : '沒有符合的獎品'}
                    </TableCell>
                  </TableRow>
                )}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>

      <div className="sticky bottom-0 z-10 col-span-full flex flex-wrap items-center gap-3 border-t bg-background py-3">
        <Button type="submit" disabled={!dirty || save.isPending || chances.problem !== null || missing > 0 || draft.ticket === 0}>
          {save.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
          存檔並生效
        </Button>
        {dirty && (
          <Button type="button" variant="ghost" size="sm" onClick={() => setDraft(toDraft(machine))}>
            還原
          </Button>
        )}
        {(save.isError || del.isError) && <span className="text-sm text-red-600 dark:text-red-400">{errorMessage(save.error ?? del.error)}</span>}
        {save.isSuccess && !dirty && <span className="text-sm text-muted-foreground">已存檔並生效</span>}
        <Button type="button" variant="ghost" size="sm" className="ml-auto" disabled={del.isPending} onClick={remove}>
          <Trash2 data-icon="inline-start" />
          刪除這台
        </Button>
      </div>
    </form>
  )
}

function ChanceBar({ chances, count }: { chances: ReturnType<typeof odds>; count: number }) {
  if (count === 0) return null
  return (
    <div className="flex flex-col gap-1.5">
      <div className="h-2 overflow-hidden rounded-full bg-muted" aria-hidden>
        <div className={cn('h-full', chances.problem ? 'bg-red-500' : 'bg-primary')} style={{ width: `${Math.min(100, chances.fixed / 10_000)}%` }} />
      </div>
      <p className={cn('text-xs tabular-nums', chances.problem ? 'text-red-600 dark:text-red-400' : 'text-muted-foreground')} role="status">
        {chances.problem ??
          `共 ${formatNumber(count)} 個獎品。已指定 ${percentText(chances.fixed)}` +
            (chances.blank > 0 ? `，其餘 ${percentText(chances.rest)} 由 ${chances.blank} 個獎品平分，每個 ${percentText(chances.share)}` : '')}
      </p>
    </div>
  )
}

function Count({ id, label, hint, min, max, value, onChange }: { id: string; label: string; hint?: string; min: number; max: number; value: string; onChange: (v: string) => void }) {
  return (
    <div className="flex flex-col gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      <Input id={id} type="number" inputMode="numeric" min={min} max={max} required value={value} onChange={(e) => onChange(e.target.value)} className="tabular-nums" />
      {hint && <span className="text-xs text-muted-foreground">{hint}</span>}
    </div>
  )
}

/* ---------------------------------------------------------------------- */
/* 新增                                                                     */
/* ---------------------------------------------------------------------- */

function AddDialog({ open, existing, onClose, onCreated }: { open: boolean; existing: number[]; onClose: () => void; onCreated: (npcid: number) => void }) {
  const create = useCreateGachapon()
  const [npc, setNpc] = useState<NameHit | null>(null)
  const [name, setName] = useState('')
  useEffect(() => {
    if (!open) return
    setNpc(null)
    setName('')
    create.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open])
  const duplicate = npc !== null && existing.includes(npc.id)

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!npc || duplicate) return
    create.mutate({ npcid: npc.id, name: name.trim() }, { onSuccess: (m) => onCreated(m.npcid) })
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="sm:max-w-lg">
        <form onSubmit={submit} className="flex flex-col gap-5">
          <DialogHeader>
            <DialogTitle>新增轉蛋機</DialogTitle>
            <DialogDescription>選一個 NPC 當轉蛋機。新增後是停用的，放好獎品再啟用，之前 NPC 維持原本的功能。</DialogDescription>
          </DialogHeader>
          <div className="flex flex-col gap-1.5">
            <Label>NPC</Label>
            <NamePicker
              kind="npcs"
              value={npc?.id ?? 0}
              valueName={npc?.name}
              onChange={(h) => {
                setNpc(h)
                if (h && !name) setName(h.name)
              }}
              placeholder="輸入 NPC 名稱或 id 搜尋"
              allowRawId={false}
            />
            {duplicate && <p className="text-xs text-red-600 dark:text-red-400">這個 NPC 已經是轉蛋機。</p>}
          </div>
          <div className="flex flex-col gap-1.5">
            <Label htmlFor="gacha-new-name">名稱</Label>
            <Input id="gacha-new-name" value={name} maxLength={50} required onChange={(e) => setName(e.target.value)} placeholder="顯示在對話和廣播裡" />
          </div>
          {create.isError && (
            <Alert variant="destructive">
              <AlertTitle>新增失敗</AlertTitle>
              <AlertDescription>{errorMessage(create.error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter>
            <Button type="submit" size="sm" disabled={create.isPending || !npc || duplicate || !name.trim()}>
              {create.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Plus data-icon="inline-start" />}
              新增
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
