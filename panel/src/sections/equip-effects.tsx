import { useEffect, useMemo, useState, type FormEvent, type ReactNode } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { LoaderCircle, Pencil, Plus, Save, Trash2 } from 'lucide-react'
import { ItemLabel } from '@/components/data-fields'
import { SkillField } from '@/components/skill-field'
import { DataTable } from '@/components/data-table'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Switch } from '@/components/ui/switch'
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { errorMessage } from '@/lib/api'
import { useDeleteEquipEffect, useEquipEffects, useSaveEquipEffect } from '@/lib/queries'
import type { EquipEffectRow, NameHit, SkillHit } from '@/lib/types'
import { cn } from '@/lib/utils'

// 範圍與後端的 server.EquipEffects 相同
const MIN_RATE = 1
const MAX_RATE = 5
const MIN_PET_RANGE = 50
const MAX_PET_RANGE = 2000
const PET_PRESETS = [
  { label: '小', value: 200 },
  { label: '中', value: 400 },
  { label: '一個畫面', value: 800 },
  { label: '整張地圖', value: MAX_PET_RANGE },
]
const PRESETS = ['1', '1.1', '1.2', '1.5', '2']
/** 野外地圖原本的生怪間隔，v113 的 Map.wz 全部都是 9 秒 */
const BASE_SECONDS = 9
/** 預覽用的地圖怪物數 */
const SAMPLE_MONSTERS = 25

/** 乘以 10 的整數；不是 1.0–5.0、或超過一位小數時是 null */
function toTenths(value: string): number | null {
  if (!/^\d+(\.\d)?$/.test(value.trim())) return null
  const tenths = Math.round(Number(value) * 10)
  return tenths >= MIN_RATE * 10 && tenths <= MAX_RATE * 10 ? tenths : null
}

// 和伺服器的 ItemConstants 相同
const isEquip = (id: number) => Math.floor(id / 1000000) === 1
const isPet = (id: number) => Math.floor(id / 10000) === 500

type Filter = 'all' | 'equip' | 'item'

const FILTERS: { value: Filter; label: string; match: (r: EquipEffectRow) => boolean }[] = [
  { value: 'all', label: '全部', match: () => true },
  { value: 'equip', label: '裝備', match: (r) => isEquip(r.itemid) },
  { value: 'item', label: '其他道具', match: (r) => !isEquip(r.itemid) },
]

/** 效果在哪些位置生效，順序和編輯視窗相同 */
const places = (r: EquipEffectRow) => [isEquip(r.itemid) && '穿著', r.in_bag && '背包', r.in_storage && '倉庫'].filter((p) => p !== false)

const seconds = (tenths: number) => Number(((BASE_SECONDS * 10) / tenths).toFixed(1))
// 先算整數再除，和伺服器一樣四捨五入
const monsters = (tenths: number) => Math.floor((SAMPLE_MONSTERS * tenths + 5) / 10)

export function EquipEffectsSection() {
  const list = useEquipEffects()
  const del = useDeleteEquipEffect()
  const [editing, setEditing] = useState<EquipEffectRow | 'new' | null>(null)
  const [filter, setFilter] = useState<Filter>('all')
  const all = list.data ?? []
  const rows = all.filter(FILTERS.find((f) => f.value === filter)!.match)

  const columns = useMemo<ColumnDef<EquipEffectRow, unknown>[]>(
    () => [
      {
        id: 'item',
        header: '道具',
        accessorFn: (r) => r.itemName ?? '',
        cell: ({ row }) => <ItemLabel id={row.original.itemid} name={row.original.itemName} />,
      },
      {
        id: 'places',
        header: '生效位置',
        accessorFn: (r) => places(r).join(' '),
        cell: ({ row }) => (
          <div className="flex gap-1">
            {places(row.original).map((p) => (
              <Badge key={p} variant="secondary">
                {p}
              </Badge>
            ))}
          </div>
        ),
      },
      {
        accessorKey: 'mob_count',
        header: '生怪倍率',
        meta: { className: 'tabular-nums' },
        cell: ({ row }) => <Rate value={row.original.mob_count} />,
      },
      {
        accessorKey: 'spawn_speed',
        header: '生怪速率',
        meta: { className: 'tabular-nums' },
        cell: ({ row }) => (
          <Rate value={row.original.spawn_speed} result={`每 ${seconds(Math.round(row.original.spawn_speed * 10))} 秒`} />
        ),
      },
      {
        accessorKey: 'pet_loot_range',
        header: '寵物吸取',
        meta: { className: 'tabular-nums' },
        cell: ({ row }) => (row.original.pet_loot_range > 0 ? `${row.original.pet_loot_range} 像素` : <span className="text-muted-foreground">—</span>),
      },
      {
        accessorKey: 'skillid',
        header: '附加技能',
        cell: ({ row }) =>
          row.original.skillid > 0 ? (
            <span>
              {row.original.skillName || <span className="text-muted-foreground">（未知技能）</span>}
              <span className="ml-1 font-mono text-xs text-muted-foreground">{row.original.skillid}</span>
              <span className="ml-2 text-xs text-muted-foreground">Lv. {row.original.skill_level}</span>
            </span>
          ) : (
            <span className="text-muted-foreground">—</span>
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
            <Button
              size="icon-xs"
              variant="ghost"
              title="刪除"
              disabled={del.isPending}
              onClick={() => window.confirm(`移除「${row.original.itemName ?? row.original.itemid}」的效果？道具本身不受影響。`) && del.mutate(row.original.itemid)}
            >
              <Trash2 />
            </Button>
          </div>
        ),
      },
    ],
    [del],
  )

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="道具效果"
        description="玩家穿著裝備，或把道具放在背包、倉庫時，所在的野外地圖會生出更多怪物或生得更快，寵物能從遠處撿東西，也能獲得額外的技能"
        actions={
          <Button size="sm" onClick={() => setEditing('new')}>
            <Plus data-icon="inline-start" />
            新增道具
          </Button>
        }
      />
      <QueryError error={list.error} />
      {del.isError && (
        <Alert variant="destructive">
          <AlertTitle>刪除失敗</AlertTitle>
          <AlertDescription>{errorMessage(del.error)}</AlertDescription>
        </Alert>
      )}
      <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_20rem]">
        <div className="flex min-w-0 flex-col gap-3">
          <Tabs value={filter} onValueChange={(v) => setFilter(v as Filter)}>
            <TabsList>
              {FILTERS.map((f) => (
                <TabsTrigger key={f.value} value={f.value}>
                  {f.label}
                  <span className="text-xs text-muted-foreground tabular-nums">{all.filter(f.match).length}</span>
                </TabsTrigger>
              ))}
            </TabsList>
          </Tabs>
          <DataTable
            columns={columns}
            data={rows}
            getRowId={(r) => String(r.itemid)}
            loading={list.isPending}
            emptyMessage={all.length === 0 ? '還沒有設定任何道具，按右上角的「新增道具」開始' : '這個分類還沒有設定'}
          />
        </div>
        <div className="flex flex-col gap-4 rounded-lg border p-4 text-xs text-muted-foreground">
          <Rules title="生效方式">
            <li>存檔後立刻生效，玩家不用重新登入或重新穿上。</li>
            <li>裝備穿著時一定生效；放在背包或倉庫是否生效，由每個道具各自的開關決定。</li>
            <li>放在背包或倉庫時，數量多不會變強。取出、丟掉或用完後，效果就消失。</li>
            <li>同時有好幾個道具時不會相加，每種效果各取最高的一個。</li>
          </Rules>
          <Rules title="生怪倍率與生怪速率">
            <li>作用在整張地圖，同地圖的其他玩家也會受益。</li>
            <li>只在一般野外地圖生效。副本、組隊任務、Boss 房、金字塔、武陵道場、迷你地城、轉職考驗和活動地圖都不生效。</li>
            <li>Boss 不會變多，有固定重生時間的怪物也照原本的時間出現。</li>
          </Rules>
          <Rules title="寵物吸取">
            <li>只對擁有道具的人有效，所有地圖都能用，要先叫出寵物。</li>
            <li>只會撿自己打倒的怪物掉的東西，不會撿玩家丟的或別人的。</li>
          </Rules>
          <Rules title="附加技能">
            <li>只在道具生效時擁有，之後技能和它的效果都會消失，不會存進角色。</li>
            <li>技能會出現在技能視窗的「初心者」分頁，玩家把它拖到自己要的快捷鍵。按鍵設定會保留，道具再次生效就能直接用。</li>
            <li>玩家原本就會這個技能時，使用等級較高的一邊。</li>
            <li>別的職業的技能需要搭配新版登入器才會顯示。</li>
          </Rules>
        </div>
      </div>
      <EffectDialog row={editing} existing={list.data ?? []} onClose={() => setEditing(null)} />
    </div>
  )
}

function Rules({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-1.5">
      <h3 className="font-medium text-foreground">{title}</h3>
      <ul className="list-disc space-y-1.5 pl-4">{children}</ul>
    </section>
  )
}

function Rate({ value, result }: { value: number; result?: string }) {
  if (value <= MIN_RATE) return <span className="text-muted-foreground">—</span>
  return (
    <span>
      {value} 倍{result && <span className="ml-2 text-xs text-muted-foreground">{result}</span>}
    </span>
  )
}

function EffectDialog({ row, existing, onClose }: { row: EquipEffectRow | 'new' | null; existing: EquipEffectRow[]; onClose: () => void }) {
  const save = useSaveEquipEffect()
  const [item, setItem] = useState<NameHit | null>(null)
  const [bag, setBag] = useState(false)
  const [storage, setStorage] = useState(false)
  const [count, setCount] = useState('1')
  const [speed, setSpeed] = useState('1')
  const [pet, setPet] = useState(false)
  const [range, setRange] = useState('400')
  const [skill, setSkill] = useState(false)
  const [code, setCode] = useState('')
  // null = 最高等級，換了技能也跟著變
  const [level, setLevel] = useState<string | null>(null)
  const [found, setFound] = useState<SkillHit | null>(null)
  useEffect(() => {
    if (row === null) return
    setItem(row === 'new' ? null : { id: row.itemid, name: row.itemName ?? '' })
    setBag(row !== 'new' && row.in_bag)
    setStorage(row !== 'new' && row.in_storage)
    setCount(row === 'new' ? '1' : String(row.mob_count))
    setSpeed(row === 'new' ? '1' : String(row.spawn_speed))
    setPet(row !== 'new' && row.pet_loot_range > 0)
    setRange(row === 'new' || row.pet_loot_range === 0 ? '400' : String(row.pet_loot_range))
    setSkill(row !== 'new' && row.skillid > 0)
    setCode(row === 'new' || row.skillid === 0 ? '' : String(row.skillid))
    setLevel(row === 'new' || row.skillid === 0 ? null : String(row.skill_level))
    save.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [row])

  // 裝備預設只有穿著時生效，其他道具預設放在背包就生效
  function pickItem(hit: NameHit | null) {
    setItem(hit)
    setBag(hit !== null && !isEquip(hit.id))
    setStorage(false)
  }

  const create = row === 'new'
  const equip = item !== null && isEquip(item.id)
  const petItem = item !== null && isPet(item.id)
  const noPlace = item !== null && !equip && !bag && !storage
  const countTenths = toTenths(count)
  const speedTenths = toTenths(speed)
  const duplicate = create && item !== null && existing.some((e) => e.itemid === item.id)
  const pixels = /^\d+$/.test(range.trim()) ? Number(range) : 0
  const rangeOk = !pet || (pixels >= MIN_PET_RANGE && pixels <= MAX_PET_RANGE)
  // 打開另一件裝備時，查到的可能還是上一個代碼的技能
  const hit = found !== null && found.id === Number(code) ? found : null
  const skillLevel = hit === null ? 0 : level === null ? hit.maxLevel : /^\d+$/.test(level.trim()) ? Number(level) : 0
  const skillOk = !skill || (hit !== null && hit.problem === null && skillLevel >= 1 && skillLevel <= hit.maxLevel)
  const noEffect = countTenths === 10 && speedTenths === 10 && !pet && !skill
  const valid = item !== null && !duplicate && countTenths !== null && speedTenths !== null && rangeOk && skillOk && !noEffect && !noPlace

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!valid) return
    const patch = {
      in_bag: bag,
      in_storage: storage,
      mob_count: countTenths / 10,
      spawn_speed: speedTenths / 10,
      pet_loot_range: pet ? pixels : 0,
      skillid: skill && hit ? hit.id : 0,
      skill_level: skill ? skillLevel : 0,
    }
    save.mutate({ itemid: item.id, create, patch }, { onSuccess: onClose })
  }

  return (
    <Dialog open={row !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[calc(100dvh-2rem)] overflow-y-auto sm:max-w-3xl">
        <form onSubmit={submit} className="flex flex-col gap-5">
          <DialogHeader>
            <DialogTitle>{create ? '新增道具效果' : '編輯道具效果'}</DialogTitle>
            <DialogDescription>倍率 1 代表不改變，最高 {MAX_RATE}，可以到小數點一位。</DialogDescription>
          </DialogHeader>
          <div className="flex flex-col gap-1.5">
            <Label>道具</Label>
            {create ? (
              <NamePicker kind="items" value={item?.id ?? 0} valueName={item?.name} onChange={pickItem} placeholder="輸入裝備或道具的名稱、id 搜尋" allowRawId={false} />
            ) : (
              item && <ItemLabel id={item.id} name={item.name || null} />
            )}
            {duplicate && <p className="text-xs text-red-600 dark:text-red-400">這個道具已經設定過，請在清單中按編輯。</p>}
          </div>
          <div className="flex flex-col gap-1.5">
            <Label>生效位置</Label>
            {item === null ? (
              <p className="text-xs text-muted-foreground">先選擇道具，再決定放在哪裡才生效。</p>
            ) : (
              <>
                <div className={cn('grid gap-2', equip ? 'sm:grid-cols-3' : 'sm:grid-cols-2')}>
                  {equip && <PlaceTile id="effect-worn" label="穿著時" hint="裝備穿在身上時一定生效" checked disabled />}
                  <PlaceTile id="effect-bag" label="放在背包" hint={equip ? '沒有穿上，放在背包裡也生效' : '放在背包裡就生效，不用使用它'} checked={bag} onChange={setBag} />
                  <PlaceTile
                    id="effect-storage"
                    label="放在倉庫"
                    hint={petItem ? '寵物不能放進倉庫' : '倉庫是帳號共用的，同帳號的每個角色都生效。不能交易的道具放不進倉庫'}
                    checked={storage}
                    onChange={setStorage}
                    disabled={petItem}
                  />
                </div>
                {noPlace && <p className="text-xs text-red-600 dark:text-red-400">請至少開啟一個生效位置</p>}
              </>
            )}
          </div>
          <div className="grid items-start gap-x-8 gap-y-5 sm:grid-cols-2">
            <RateField
              id="effect-count"
              label="生怪倍率"
              value={count}
              onChange={setCount}
              result={countTenths === null ? null : `原本 ${SAMPLE_MONSTERS} 隻的地圖 → ${monsters(countTenths)} 隻（四捨五入）`}
            />
            <RateField
              id="effect-speed"
              label="生怪速率"
              value={speed}
              onChange={setSpeed}
              result={speedTenths === null ? null : `原本每 ${BASE_SECONDS} 秒重生一次 → 每 ${seconds(speedTenths)} 秒`}
            />
            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between">
                <Label htmlFor="effect-pet">寵物吸取</Label>
                <Switch id="effect-pet" checked={pet} onCheckedChange={setPet} />
              </div>
              {pet ? (
                <>
                  <div className="flex flex-wrap items-center gap-1.5">
                    <Input
                      id="effect-pet-range"
                      type="number"
                      inputMode="numeric"
                      min={MIN_PET_RANGE}
                      max={MAX_PET_RANGE}
                      required
                      value={range}
                      onChange={(e) => setRange(e.target.value)}
                      aria-label="寵物吸取範圍"
                      aria-invalid={!rangeOk}
                      className="w-24 text-right tabular-nums"
                    />
                    <span className="mr-2 text-sm text-muted-foreground">像素</span>
                    {PET_PRESETS.map((p) => (
                      <Button key={p.value} type="button" size="sm" variant={pixels === p.value ? 'default' : 'outline'} onClick={() => setRange(String(p.value))}>
                        {p.label}
                      </Button>
                    ))}
                  </div>
                  <p className={rangeOk ? 'text-xs text-muted-foreground' : 'text-xs text-red-600 dark:text-red-400'}>
                    {rangeOk ? '以角色為中心的半徑，範圍內的掉落物會一次全部撿起來。' : `請輸入 ${MIN_PET_RANGE} 到 ${MAX_PET_RANGE}`}
                  </p>
                </>
              ) : (
                <p className="text-xs text-muted-foreground">關閉時，寵物照原本的方式走過去撿。</p>
              )}
            </div>
            <div className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between">
                <Label htmlFor="effect-skill">附加技能</Label>
                <Switch id="effect-skill" checked={skill} onCheckedChange={setSkill} />
              </div>
              {skill ? (
                <SkillField
                  code={code}
                  onCodeChange={(v) => {
                    setCode(v)
                    setLevel(null)
                  }}
                  level={level}
                  onLevelChange={setLevel}
                  hit={hit}
                  onHit={setFound}
                />
              ) : (
                <p className="text-xs text-muted-foreground">開啟後，道具生效時玩家可以使用指定的技能。</p>
              )}
            </div>
          </div>
          {save.isError && (
            <Alert variant="destructive">
              <AlertTitle>存檔失敗</AlertTitle>
              <AlertDescription>{errorMessage(save.error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter className="items-center">
            {noEffect && <span className="text-xs text-muted-foreground">至少要有一種效果</span>}
            <Button type="submit" size="sm" disabled={save.isPending || !valid}>
              {save.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              存檔並生效
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

/** 一個生效位置；整塊都能按。 */
function PlaceTile({ id, label, hint, checked, onChange, disabled }: { id: string; label: string; hint: string; checked: boolean; onChange?: (v: boolean) => void; disabled?: boolean }) {
  return (
    <label
      htmlFor={id}
      className={cn('flex items-start justify-between gap-3 rounded-lg border p-3 transition-colors', checked && 'border-primary/40 bg-muted/50', disabled ? 'cursor-not-allowed' : 'cursor-pointer hover:bg-muted/50')}
    >
      <span className="flex flex-col gap-1">
        <span className="text-sm font-medium">{label}</span>
        <span id={`${id}-hint`} className="text-xs text-muted-foreground">
          {hint}
        </span>
      </span>
      <Switch id={id} checked={checked} onCheckedChange={onChange} disabled={disabled} aria-label={label} aria-describedby={`${id}-hint`} />
    </label>
  )
}

/** 倍率：常用值一鍵選，也可以自己輸入；下面一行顯示結果。 */
function RateField({ id, label, value, onChange, result }: { id: string; label: string; value: string; onChange: (v: string) => void; result: string | null }) {
  return (
    <div className="flex flex-col gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      <div className="flex flex-wrap items-center gap-1.5">
        <Input
          id={id}
          type="number"
          inputMode="decimal"
          min={MIN_RATE}
          max={MAX_RATE}
          step={0.1}
          required
          value={value}
          onChange={(e) => onChange(e.target.value)}
          aria-invalid={result === null}
          aria-describedby={`${id}-result`}
          className="w-24 text-right tabular-nums"
        />
        <span className="mr-2 text-sm text-muted-foreground">倍</span>
        {PRESETS.map((p) => (
          <Button key={p} type="button" size="sm" variant={toTenths(value) === toTenths(p) ? 'default' : 'outline'} onClick={() => onChange(p)}>
            {p === '1' ? '不變' : p}
          </Button>
        ))}
      </div>
      <p id={`${id}-result`} className={result === null ? 'text-xs text-red-600 dark:text-red-400' : 'text-xs text-muted-foreground tabular-nums'}>
        {result ?? `請輸入 ${MIN_RATE} 到 ${MAX_RATE}，最多一位小數`}
      </p>
    </div>
  )
}
