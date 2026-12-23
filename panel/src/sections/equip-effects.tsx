import { useEffect, useMemo, useState, type FormEvent } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { LoaderCircle, Pencil, Plus, Save, Trash2 } from 'lucide-react'
import { ItemLabel } from '@/components/data-fields'
import { SkillField } from '@/components/skill-field'
import { DataTable } from '@/components/data-table'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Switch } from '@/components/ui/switch'
import { errorMessage } from '@/lib/api'
import { useDeleteEquipEffect, useEquipEffects, useSaveEquipEffect } from '@/lib/queries'
import type { EquipEffectRow, NameHit, SkillHit } from '@/lib/types'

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

const seconds = (tenths: number) => Number(((BASE_SECONDS * 10) / tenths).toFixed(1))
// 先算整數再除，和伺服器一樣四捨五入
const monsters = (tenths: number) => Math.floor((SAMPLE_MONSTERS * tenths + 5) / 10)

export function EquipEffectsSection() {
  const list = useEquipEffects()
  const del = useDeleteEquipEffect()
  const [editing, setEditing] = useState<EquipEffectRow | 'new' | null>(null)

  const columns = useMemo<ColumnDef<EquipEffectRow, unknown>[]>(
    () => [
      {
        id: 'item',
        header: '裝備',
        accessorFn: (r) => r.itemName ?? '',
        cell: ({ row }) => <ItemLabel id={row.original.itemid} name={row.original.itemName} />,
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
              onClick={() => window.confirm(`移除「${row.original.itemName ?? row.original.itemid}」的效果？裝備本身不受影響。`) && del.mutate(row.original.itemid)}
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
        title="裝備效果"
        description="玩家穿上這些裝備時，所在的野外地圖會生出更多怪物或生得更快，寵物能從遠處撿東西，也能獲得額外的技能"
        actions={
          <Button size="sm" onClick={() => setEditing('new')}>
            <Plus data-icon="inline-start" />
            新增裝備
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
        <DataTable
          columns={columns}
          data={list.data ?? []}
          getRowId={(r) => String(r.itemid)}
          loading={list.isPending}
          emptyMessage="還沒有設定任何裝備，按右上角的「新增裝備」開始"
        />
        <ul className="list-disc space-y-1.5 rounded-lg border py-3 pr-3 pl-7 text-xs text-muted-foreground">
          <li>存檔後立刻生效，玩家不用重新登入或重新穿上。</li>
          <li>生怪效果作用在整張地圖，同地圖的其他玩家也會受益。</li>
          <li>同時有好幾件時不會相加，生怪倍率和生怪速率各取最高的一件。</li>
          <li>生怪效果只在一般野外地圖生效。副本、組隊任務、Boss 房、金字塔、武陵道場、迷你地城、轉職考驗和活動地圖都不生效。</li>
          <li>Boss 不會變多，有固定重生時間的怪物也照原本的時間出現。</li>
          <li>寵物吸取只對穿戴的人有效，所有地圖都能用，要先叫出寵物。只會撿自己打倒的怪物掉的東西，不會撿玩家丟的或別人的。</li>
          <li>附加技能只在穿著時擁有，脫下後技能和它的效果都會消失，不會存進角色。</li>
          <li>附加技能會出現在技能視窗的「初心者」分頁，玩家把它拖到自己要的快捷鍵。脫下後按鍵設定會保留，重新穿上就能直接用。</li>
          <li>玩家原本就會這個技能時，使用等級較高的一邊；好幾件裝備給同一個技能時，取等級最高的一件。</li>
          <li>別的職業的技能需要搭配新版登入器才會顯示。</li>
        </ul>
      </div>
      <EffectDialog row={editing} existing={list.data ?? []} onClose={() => setEditing(null)} />
    </div>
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

  const create = row === 'new'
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
  const valid = item !== null && !duplicate && countTenths !== null && speedTenths !== null && rangeOk && skillOk && !noEffect

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!valid) return
    const patch = {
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
            <DialogTitle>{create ? '新增裝備效果' : '編輯裝備效果'}</DialogTitle>
            <DialogDescription>倍率 1 代表不改變，最高 {MAX_RATE}，可以到小數點一位。</DialogDescription>
          </DialogHeader>
          <div className="flex flex-col gap-1.5">
            <Label>裝備</Label>
            {create ? (
              <NamePicker kind="equips" value={item?.id ?? 0} valueName={item?.name} onChange={setItem} placeholder="輸入裝備名稱或 id 搜尋" allowRawId={false} />
            ) : (
              item && <ItemLabel id={item.id} name={item.name || null} />
            )}
            {duplicate && <p className="text-xs text-red-600 dark:text-red-400">這件裝備已經設定過，請在清單中按編輯。</p>}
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
                <p className="text-xs text-muted-foreground">開啟後，玩家穿著這件裝備時可以使用指定的技能。</p>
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
