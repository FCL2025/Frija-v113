import { useDeferredValue, useEffect, useMemo, useState, type FormEvent, type ReactNode } from 'react'
import { LoaderCircle, Plus, RotateCcw, Save, Search, Trash2, X } from 'lucide-react'
import { ItemLabel } from '@/components/data-fields'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Switch } from '@/components/ui/switch'
import { errorMessage } from '@/lib/api'
import { formatNumber } from '@/lib/format'
import { useDeleteMakerRecipe, useMakerRecipes, useSaveMakerRecipe } from '@/lib/queries'
import type { MakerRecipe, MakerRecipePatch, NameHit } from '@/lib/types'
import { cn } from '@/lib/utils'

const LEAVE = '這個配方的修改尚未存檔，確定要放棄？'

// 上限與後端的 server.MakerRecipe 和 MakerApi 相同
const MAX_MATERIALS = 6
const MAX_GEMS = 4
const MAX_REWARDS = 20
const MAX_LEVEL = 255
const MAX_MESO = 300_000_000
const MAX_EQUIPS = 10
const MAX_QUANTITY = 1000

const JOBS = [
  { bit: 1, label: '劍士' },
  { bit: 2, label: '法師' },
  { bit: 4, label: '弓箭手' },
  { bit: 8, label: '盜賊' },
  { bit: 16, label: '海盜' },
]

const jobText = (jobs: number) =>
  jobs === 0
    ? '所有職業'
    : JOBS.filter((j) => jobs & j.bit)
        .map((j) => j.label)
        .join('、')

/** 沒有用觸媒和寶石時，視窗顯示的手續費 */
const shownFee = (meso: number) => {
  const total = meso + Math.floor(meso / 10)
  return total - (total % 1000)
}

const isEquip = (id: number) => Math.floor(id / 1_000_000) === 1

type Filter = 'all' | 'enabled' | 'changed' | 'disabled'

export function MakerSection() {
  const list = useMakerRecipes()
  const [selected, setSelected] = useState<number | null>(null)
  /** 還沒有配方的道具，存檔後才會出現在清單裡 */
  const [added, setAdded] = useState<MakerRecipe | null>(null)
  const [dirty, setDirty] = useState(false)
  const [text, setText] = useState('')
  const [filter, setFilter] = useState<Filter>('all')
  const [job, setJob] = useState('all')
  const needle = useDeferredValue(text.trim().toLowerCase())

  const all = useMemo(() => list.data ?? [], [list.data])
  const rows = useMemo(
    () =>
      all.filter((r) => {
        if (filter === 'changed' && !r.changed) return false
        if (filter === 'enabled' && !r.enabled) return false
        if (filter === 'disabled' && r.enabled) return false
        if (job === '0' && r.jobs !== 0) return false
        if (job !== 'all' && job !== '0' && !(r.jobs & Number(job))) return false
        return (
          !needle ||
          String(r.itemid).startsWith(needle) ||
          (r.itemName ?? '').toLowerCase().includes(needle) ||
          r.materials.some((m) => (m.itemName ?? '').toLowerCase().includes(needle))
        )
      }),
    [all, filter, job, needle],
  )
  const current = added ?? all.find((r) => r.itemid === selected) ?? all[0]

  function open(recipe: MakerRecipe, isNew = false) {
    if (recipe.itemid !== current?.itemid && dirty && !window.confirm(LEAVE)) return
    setDirty(false)
    setAdded(isNew ? recipe : null)
    setSelected(recipe.itemid)
  }

  function add(hit: NameHit | null) {
    if (!hit) return
    const existing = all.find((r) => r.itemid === hit.id)
    open(existing ?? emptyRecipe(hit), !existing)
  }

  return (
    <div className="flex flex-col gap-4">
      <PageHeader title="強化合成" description="玩家用「強化合成」技能可以製作的道具、條件和材料。存檔後立刻生效" />
      <QueryError error={list.error} />
      <div className="grid items-start gap-4 xl:grid-cols-[22rem_minmax(0,1fr)]">
        <Card className="py-4">
          <CardContent className="flex flex-col gap-3 px-4">
            <div className="flex flex-col gap-1.5">
              <Label>新增可以製作的道具</Label>
              <NamePicker kind="items" value={-1} onChange={add} placeholder="輸入道具或裝備的名稱、id" allowRawId={false} />
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="maker-search">尋找配方</Label>
              <div className="relative">
                <Search className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" aria-hidden />
                <Input id="maker-search" value={text} onChange={(e) => setText(e.target.value)} className="pl-8" placeholder="道具、材料名稱或 id" />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-2">
              <Select value={job} onValueChange={setJob}>
                <SelectTrigger className="w-full" aria-label="職業">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">不分職業</SelectItem>
                  <SelectItem value="0">所有職業共用</SelectItem>
                  {JOBS.map((j) => (
                    <SelectItem key={j.bit} value={String(j.bit)}>
                      {j.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <Select value={filter} onValueChange={(v) => setFilter(v as Filter)}>
                <SelectTrigger className="w-full" aria-label="狀態">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">全部</SelectItem>
                  <SelectItem value="enabled">可以製作</SelectItem>
                  <SelectItem value="changed">修改過</SelectItem>
                  <SelectItem value="disabled">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <p className="text-xs text-muted-foreground tabular-nums" role="status">
              {list.isPending ? '載入中…' : `${formatNumber(rows.length)} / ${formatNumber(all.length)} 個配方`}
            </p>
            <ul className="-mx-2 flex max-h-[60svh] flex-col gap-0.5 overflow-y-auto" aria-label="配方清單">
              {rows.map((r) => (
                <li key={r.itemid} className="[contain-intrinsic-size:auto_3rem] [content-visibility:auto]">
                  <button
                    type="button"
                    onClick={() => open(r)}
                    aria-current={current?.itemid === r.itemid ? 'true' : undefined}
                    className={cn(
                      'flex w-full items-center gap-2 rounded-md px-2 py-1.5 text-left transition-colors hover:bg-muted',
                      current?.itemid === r.itemid && 'bg-accent text-accent-foreground',
                    )}
                  >
                    <span className="min-w-0 flex-1">
                      <span className="block truncate text-sm">{r.itemName ?? '（未知道具）'}</span>
                      <span className="block truncate text-xs text-muted-foreground tabular-nums">
                        <span className="font-mono">{r.itemid}</span> · {jobText(r.jobs)} · Lv.{r.req_level}
                      </span>
                    </span>
                    {r.problem ? (
                      <Badge variant="destructive">無效</Badge>
                    ) : !r.enabled ? (
                      <Badge variant="secondary">停用</Badge>
                    ) : (
                      r.changed && <Badge variant="outline">{r.original ? '已修改' : '新增'}</Badge>
                    )}
                  </button>
                </li>
              ))}
              {!list.isPending && rows.length === 0 && <li className="px-2 py-4 text-center text-sm text-muted-foreground">沒有符合的配方</li>}
            </ul>
          </CardContent>
        </Card>
        {current && (
          <RecipeEditor
            key={current.itemid}
            recipe={current}
            isNew={added !== null}
            onDirty={setDirty}
            onSaved={() => setAdded(null)}
            onRemoved={() => {
              setDirty(false)
              setAdded(null)
              setSelected(null)
            }}
          />
        )}
      </div>
    </div>
  )
}

function emptyRecipe(hit: NameHit): MakerRecipe {
  return {
    itemid: hit.id,
    itemName: hit.name || null,
    original: false,
    changed: false,
    enabled: true,
    problem: null,
    jobs: 0,
    req_level: 45,
    skill_level: 1,
    meso: 0,
    quantity: 1,
    tuc: 0,
    catalyst: 0,
    catalystName: null,
    equip: isEquip(hit.id),
    conditions: false,
    conditionText: [],
    materials: [],
    rewards: [],
  }
}

/* ---------------------------------------------------------------------- */
/* 編輯一個配方                                                             */
/* ---------------------------------------------------------------------- */

interface MaterialDraft {
  itemid: number
  itemName: string | null
  count: string
}

interface RewardDraft extends MaterialDraft {
  key: number
  weight: string
}

interface Draft {
  enabled: boolean
  jobs: number
  reqLevel: string
  skillLevel: string
  meso: string
  quantity: string
  tuc: string
  catalyst: number
  catalystName: string | null
  conditions: boolean
  materials: MaterialDraft[]
  rewards: RewardDraft[]
}

let nextKey = 0

function toDraft(r: MakerRecipe): Draft {
  return {
    enabled: r.enabled,
    jobs: r.jobs,
    reqLevel: String(r.req_level),
    skillLevel: String(r.skill_level),
    meso: String(r.meso),
    quantity: String(r.quantity),
    tuc: String(r.tuc),
    catalyst: r.catalyst,
    catalystName: r.catalystName,
    conditions: r.conditions,
    materials: r.materials.map((m) => ({ ...m, count: String(m.count) })),
    rewards: r.rewards.map((w) => ({ ...w, key: nextKey++, count: String(w.count), weight: String(w.weight) })),
  }
}

function toPatch(d: Draft): MakerRecipePatch {
  return {
    enabled: d.enabled,
    jobs: d.jobs,
    req_level: Number(d.reqLevel),
    skill_level: Number(d.skillLevel),
    meso: Number(d.meso),
    quantity: Number(d.quantity),
    tuc: Number(d.tuc),
    catalyst: d.catalyst,
    conditions: d.conditions,
    materials: d.materials.map((m) => ({ itemid: m.itemid, count: Number(m.count) })),
    rewards: d.rewards.map((w) => ({ itemid: w.itemid, count: Number(w.count), weight: Number(w.weight) })),
  }
}

function RecipeEditor({
  recipe,
  isNew,
  onDirty,
  onSaved,
  onRemoved,
}: {
  recipe: MakerRecipe
  isNew: boolean
  onDirty: (dirty: boolean) => void
  onSaved: () => void
  onRemoved: () => void
}) {
  const save = useSaveMakerRecipe()
  const del = useDeleteMakerRecipe()
  const [draft, setDraft] = useState(() => toDraft(recipe))
  const [saved, setSaved] = useState(() => JSON.stringify(toPatch(draft)))
  const patch = useMemo(() => toPatch(draft), [draft])
  const dirty = JSON.stringify(patch) !== saved
  const canSave = isNew || dirty
  const totalWeight = draft.rewards.reduce((sum, w) => sum + (Number(w.weight) || 0), 0)
  const stats = recipe.equip && draft.rewards.length === 0

  useEffect(() => onDirty(canSave), [canSave, onDirty])

  const set = (v: Partial<Draft>) => setDraft((d) => ({ ...d, ...v }))

  function reset(r: MakerRecipe) {
    const fresh = toDraft(r)
    setDraft(fresh)
    setSaved(JSON.stringify(toPatch(fresh)))
  }

  function toggleJob(bit: number) {
    const jobs = draft.jobs ^ bit
    // 五個都選就是所有職業，這樣初心者也看得到
    set({ jobs: jobs === 31 ? 0 : jobs })
  }

  function addMaterial(hit: NameHit | null) {
    if (!hit || draft.materials.length >= MAX_MATERIALS || draft.materials.some((m) => m.itemid === hit.id)) return
    set({ materials: [...draft.materials, { itemid: hit.id, itemName: hit.name || null, count: '1' }] })
  }

  function addReward(hit: NameHit | null) {
    if (!hit || draft.rewards.length >= MAX_REWARDS) return
    set({ rewards: [...draft.rewards, { key: nextKey++, itemid: hit.id, itemName: hit.name || null, count: '1', weight: '1' }] })
  }

  function submit(e: FormEvent) {
    e.preventDefault()
    if (draft.materials.length === 0) return
    save.mutate(
      { itemid: recipe.itemid, patch },
      {
        onSuccess: (res) => {
          reset(res)
          onSaved()
        },
      },
    )
  }

  function restore() {
    const question = recipe.original
      ? `「${recipe.itemName ?? recipe.itemid}」改回遊戲原本的配方？`
      : `刪除「${recipe.itemName ?? recipe.itemid}」的配方？玩家之後不能再製作它。`
    if (!window.confirm(question)) return
    del.mutate(recipe.itemid, { onSuccess: onRemoved })
  }

  const name = recipe.itemName ?? String(recipe.itemid)

  return (
    <form onSubmit={submit} className="grid min-w-0 items-start gap-4 min-[1500px]:grid-cols-2">
      <Card>
        <CardHeader>
          <CardTitle>{name}</CardTitle>
          <CardDescription>
            <span className="font-mono">{recipe.itemid}</span>
            {recipe.original ? '，遊戲原本就有的配方' : '，自己新增的配方'}
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          {recipe.problem && (
            <Alert variant="destructive">
              <AlertTitle>存檔的設定沒有生效</AlertTitle>
              <AlertDescription>
                {recipe.problem}。{recipe.original ? '目前使用遊戲原本的配方。' : '目前不能製作。'}請重新設定，或用下方的按鈕移除。
              </AlertDescription>
            </Alert>
          )}
          <Toggle
            id="maker-enabled"
            label="可以製作"
            hint={draft.enabled ? '符合條件的玩家會在製作清單裡看到它。' : '停用中，製作清單裡不會出現。'}
            checked={draft.enabled}
            onChange={(enabled) => set({ enabled })}
          />
          <div className="flex flex-col gap-1.5">
            <Label id="maker-jobs">可以製作的職業</Label>
            <div className="flex flex-wrap gap-1.5" role="group" aria-labelledby="maker-jobs">
              <Button type="button" size="sm" variant={draft.jobs === 0 ? 'default' : 'outline'} aria-pressed={draft.jobs === 0} onClick={() => set({ jobs: 0 })}>
                所有職業
              </Button>
              {JOBS.map((j) => {
                const on = (draft.jobs & j.bit) !== 0
                return (
                  <Button key={j.bit} type="button" size="sm" variant={on ? 'default' : 'outline'} aria-pressed={on} onClick={() => toggleJob(j.bit)}>
                    {j.label}
                  </Button>
                )
              })}
            </div>
            <span className="text-xs text-muted-foreground">可以選好幾個。皇家騎士團和狂狼勇士算在對應的職業。</span>
          </div>
          <div className="grid grid-cols-2 gap-4 md:grid-cols-3">
            <Count id="maker-level" label="角色等級" min={0} max={MAX_LEVEL} value={draft.reqLevel} onChange={(reqLevel) => set({ reqLevel })} />
            <Count id="maker-skill" label="技能等級" hint="1 到 3" min={1} max={3} value={draft.skillLevel} onChange={(skillLevel) => set({ skillLevel })} />
            <Count
              id="maker-quantity"
              label="製作數量"
              hint={draft.rewards.length > 0 ? '由隨機結果決定' : undefined}
              min={1}
              max={recipe.equip ? MAX_EQUIPS : MAX_QUANTITY}
              value={draft.quantity}
              onChange={(quantity) => set({ quantity })}
            />
            <Count
              id="maker-meso"
              label="手續費（楓幣）"
              hint={`玩家要付 ${formatNumber(shownFee(Number(draft.meso) || 0))}，遊戲會多加一成`}
              min={0}
              max={MAX_MESO}
              value={draft.meso}
              onChange={(meso) => set({ meso })}
            />
            {stats && <Count id="maker-tuc" label="強化寶石" hint={`最多能放幾顆，0 到 ${MAX_GEMS}`} min={0} max={MAX_GEMS} value={draft.tuc} onChange={(tuc) => set({ tuc })} />}
          </div>
          {stats && (
            <div className="flex flex-col gap-1.5">
              <Label>觸媒</Label>
              <NamePicker
                kind="items"
                value={draft.catalyst || -1}
                valueName={draft.catalystName}
                onChange={(h) => set({ catalyst: h?.id ?? 0, catalystName: h?.name ?? null })}
                placeholder="不使用觸媒"
                allowRawId={false}
              />
              <span className="text-xs text-muted-foreground">玩家可以選擇放入一個，做出來的裝備能力值會隨機變動。</span>
            </div>
          )}
          {recipe.original && recipe.conditionText.length > 0 && (
            <Toggle
              id="maker-conditions"
              label="保留原本的特殊條件"
              hint={`玩家要${recipe.conditionText.join('，並且要')}才看得到這個配方。`}
              checked={draft.conditions}
              onChange={(conditions) => set({ conditions })}
            />
          )}
        </CardContent>
      </Card>

      <div className="flex min-w-0 flex-col gap-4">
        <Card>
          <CardHeader>
            <CardTitle>材料</CardTitle>
            <CardDescription>
              {draft.materials.length} / {MAX_MATERIALS} 種。遊戲的製作視窗最多只能放 {MAX_MATERIALS} 種。
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3">
            {draft.materials.length < MAX_MATERIALS && (
              <NamePicker kind="items" value={-1} onChange={addMaterial} placeholder="加入材料：輸入名稱或 id" allowRawId={false} />
            )}
            {draft.materials.length === 0 && <p className="text-sm text-red-600 dark:text-red-400">至少要有一種材料。</p>}
            <ul className="flex flex-col gap-2" aria-label="材料">
              {draft.materials.map((m) => {
                const label = m.itemName ?? String(m.itemid)
                return (
                  <Row key={m.itemid} id={m.itemid} name={m.itemName} onRemove={() => set({ materials: draft.materials.filter((x) => x.itemid !== m.itemid) })}>
                    <Input
                      type="number"
                      min={1}
                      max={9999}
                      required
                      value={m.count}
                      aria-label={`${label} 的數量`}
                      onChange={(e) => set({ materials: draft.materials.map((x) => (x.itemid === m.itemid ? { ...x, count: e.target.value } : x)) })}
                      className="h-8 w-24 text-right tabular-nums"
                    />
                  </Row>
                )
              })}
            </ul>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle>隨機結果</CardTitle>
            <CardDescription>
              {draft.rewards.length === 0
                ? '選填。放入道具後，玩家會隨機得到其中一個，而不是固定得到這個道具。'
                : `玩家會得到其中一個，權重越大越容易出現。`}
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3">
            {draft.rewards.length < MAX_REWARDS && (
              <NamePicker kind="items" value={-1} onChange={addReward} placeholder="加入可能得到的道具" allowRawId={false} />
            )}
            <ul className="flex flex-col gap-2" aria-label="隨機結果">
              {draft.rewards.map((w) => {
                const label = w.itemName ?? String(w.itemid)
                const change = (v: Partial<RewardDraft>) => set({ rewards: draft.rewards.map((x) => (x.key === w.key ? { ...x, ...v } : x)) })
                const percent = totalWeight > 0 ? ((Number(w.weight) || 0) * 100) / totalWeight : 0
                return (
                  <Row key={w.key} id={w.itemid} name={w.itemName} onRemove={() => set({ rewards: draft.rewards.filter((x) => x.key !== w.key) })}>
                    <Input
                      type="number"
                      min={1}
                      max={isEquip(w.itemid) ? MAX_EQUIPS : MAX_QUANTITY}
                      required
                      value={w.count}
                      title="數量"
                      aria-label={`${label} 的數量`}
                      onChange={(e) => change({ count: e.target.value })}
                      className="h-8 w-20 text-right tabular-nums"
                    />
                    <Input
                      type="number"
                      min={1}
                      max={1_000_000}
                      required
                      value={w.weight}
                      title="權重"
                      aria-label={`${label} 的權重`}
                      onChange={(e) => change({ weight: e.target.value })}
                      className="h-8 w-20 text-right tabular-nums"
                    />
                    <span className="w-14 text-right text-xs text-muted-foreground tabular-nums">{Number(percent.toFixed(2))}%</span>
                  </Row>
                )
              })}
            </ul>
          </CardContent>
        </Card>
      </div>

      <ul className="col-span-full list-disc space-y-1 rounded-lg border py-3 pr-3 pl-7 text-xs text-muted-foreground">
        <li>玩家要使用支援這個功能的登入器，製作清單才會照這裡的設定改變。沒有更新登入器的玩家看到的還是原本的清單，但是伺服器仍然以這裡的設定為準。</li>
        <li>玩家正開著製作視窗時，要關掉再開一次才會看到新的清單。</li>
        <li>玩家只看得到自己做得了的配方：職業、角色等級和技能等級都要符合。</li>
      </ul>

      <div className="sticky bottom-0 z-10 col-span-full flex flex-wrap items-center gap-3 border-t bg-background py-3">
        <Button type="submit" disabled={!canSave || save.isPending || draft.materials.length === 0}>
          {save.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : isNew ? <Plus data-icon="inline-start" /> : <Save data-icon="inline-start" />}
          存檔並生效
        </Button>
        {dirty && (
          <Button type="button" variant="ghost" size="sm" onClick={() => reset(recipe)}>
            放棄修改
          </Button>
        )}
        {(save.isError || del.isError) && <span className="text-sm text-red-600 dark:text-red-400">{errorMessage(save.error ?? del.error)}</span>}
        {save.isSuccess && !dirty && <span className="text-sm text-muted-foreground">已存檔並生效</span>}
        {recipe.changed && (
          <Button type="button" variant="ghost" size="sm" className="ml-auto" disabled={del.isPending} onClick={restore}>
            {recipe.original ? <RotateCcw data-icon="inline-start" /> : <Trash2 data-icon="inline-start" />}
            {recipe.original ? '還原成原本的配方' : '刪除這個配方'}
          </Button>
        )}
      </div>
    </form>
  )
}

function Row({ id, name, onRemove, children }: { id: number; name: string | null; onRemove: () => void; children: ReactNode }) {
  return (
    <li className="flex items-center gap-2">
      <span className="min-w-0 flex-1 text-sm">
        <ItemLabel id={id} name={name} />
      </span>
      {children}
      <Button type="button" size="icon-xs" variant="ghost" title="移除" aria-label={`移除 ${name ?? id}`} onClick={onRemove}>
        <X />
      </Button>
    </li>
  )
}

function Toggle({ id, label, hint, checked, onChange }: { id: string; label: string; hint: string; checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <div className="flex items-center justify-between gap-6">
      <div>
        <Label htmlFor={id}>{label}</Label>
        <p className="mt-1 text-xs text-muted-foreground">{hint}</p>
      </div>
      <Switch id={id} checked={checked} onCheckedChange={onChange} />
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
