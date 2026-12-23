import { useEffect, useMemo, useState, type FormEvent } from 'react'
import type { ColumnDef } from '@tanstack/react-table'
import { LoaderCircle, Pencil, Plus, Save, Trash2 } from 'lucide-react'
import { ItemLabel } from '@/components/data-fields'
import { DataTable } from '@/components/data-table'
import { NamePicker } from '@/components/name-picker'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { errorMessage } from '@/lib/api'
import { useDeleteEquipEffect, useEquipEffects, useSaveEquipEffect } from '@/lib/queries'
import type { EquipEffectRow, NameHit } from '@/lib/types'

// 範圍與後端的 server.EquipEffects 相同
const MIN_RATE = 1
const MAX_RATE = 5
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
    <div className="flex max-w-4xl flex-col gap-4">
      <PageHeader
        title="裝備效果"
        description="玩家穿上這些裝備時，所在的野外地圖會生出更多怪物，或生得更快"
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
      <DataTable
        columns={columns}
        data={list.data ?? []}
        getRowId={(r) => String(r.itemid)}
        loading={list.isPending}
        emptyMessage="還沒有設定任何裝備，按右上角的「新增裝備」開始"
      />
      <ul className="list-disc space-y-1 pl-5 text-xs text-muted-foreground">
        <li>存檔後立刻生效，玩家不用重新登入或重新穿上。</li>
        <li>效果作用在整張地圖，同地圖的其他玩家也會受益。</li>
        <li>同時有好幾件時不會相加，生怪倍率和生怪速率各取最高的一件。</li>
        <li>只在一般野外地圖生效。副本、組隊任務、Boss 房、金字塔、武陵道場、迷你地城、轉職考驗和活動地圖都不生效。</li>
        <li>Boss 不會變多，有固定重生時間的怪物也照原本的時間出現。</li>
      </ul>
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
  useEffect(() => {
    if (row === null) return
    setItem(row === 'new' ? null : { id: row.itemid, name: row.itemName ?? '' })
    setCount(row === 'new' ? '1' : String(row.mob_count))
    setSpeed(row === 'new' ? '1' : String(row.spawn_speed))
    save.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [row])

  const create = row === 'new'
  const countTenths = toTenths(count)
  const speedTenths = toTenths(speed)
  const duplicate = create && item !== null && existing.some((e) => e.itemid === item.id)
  const noEffect = countTenths === 10 && speedTenths === 10
  const valid = item !== null && !duplicate && countTenths !== null && speedTenths !== null && !noEffect

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!valid) return
    save.mutate({ itemid: item.id, create, patch: { mob_count: countTenths / 10, spawn_speed: speedTenths / 10 } }, { onSuccess: onClose })
  }

  return (
    <Dialog open={row !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="sm:max-w-lg">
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
          {save.isError && (
            <Alert variant="destructive">
              <AlertTitle>存檔失敗</AlertTitle>
              <AlertDescription>{errorMessage(save.error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter className="items-center">
            {noEffect && <span className="text-xs text-muted-foreground">至少要有一個倍率大於 1</span>}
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
