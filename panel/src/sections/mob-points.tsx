import { useEffect, useState, type FormEvent } from 'react'
import { Coins, LoaderCircle, Pencil, Plus, Save, Trash2 } from 'lucide-react'
import { Outcome } from '@/components/outcome'
import { QueryError } from '@/components/query-error'
import { SettingRow } from '@/components/setting-row'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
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
import { useChannels, useDeleteGlobalDrop, useGlobalDrops, usePutSetting, useSaveGlobalDrop, useSettings } from '@/lib/queries'
import type { GlobalDropRow } from '@/lib/types'

const KIND = 'tms.MobMaplePoints'
const LIMIT = 'tms.MobPointsDailyLimit'
const MAX_POINTS = 1_000_000

/** 打怪點數：drop_data_global 裡道具 0 的列，每一列是一個「機率＋點數區間」。 */
export function MobPointsTab() {
  return (
    <div className="grid items-start gap-4 xl:grid-cols-2">
      <SettingsCard />
      <TiersCard />
    </div>
  )
}

function SettingsCard() {
  const settings = useSettings()
  const kind = usePutSetting()
  const limit = usePutSetting()
  const [draft, setDraft] = useState<string>()
  const runtime = (key: string) => settings.data?.entries.find((e) => e.key === key)?.runtimeValue?.trim()
  const maple = kind.isPending ? kind.variables.value === 'true' : runtime(KIND)?.toLowerCase() === 'true'
  const value = draft ?? (settings.data ? runtime(LIMIT) || '0' : '')
  const valid = /^\d{1,9}$/.test(value.trim())

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!valid) return
    limit.mutate({ key: LIMIT, value: String(Number(value)) }, { onSuccess: () => setDraft(undefined) })
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <Coins className="size-4" aria-hidden />
          點數種類與上限
        </CardTitle>
        <CardDescription>立刻套用到線上玩家，並寫回 Settings.ini。</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        <QueryError error={settings.error} />
        <SettingRow id="mob-points-kind" label="掉落的點數" hint="關閉：CASH。開啟：楓葉點數。切換只影響之後打到的點數。">
          <div className="flex items-center gap-2 text-sm">
            <span className={maple ? 'text-muted-foreground' : 'font-medium'}>CASH</span>
            <Switch
              id="mob-points-kind"
              checked={maple}
              disabled={!settings.data || kind.isPending}
              onCheckedChange={(on) => kind.mutate({ key: KIND, value: String(on) })}
            />
            <span className={maple ? 'font-medium' : 'text-muted-foreground'}>楓葉點數</span>
          </div>
        </SettingRow>
        <form onSubmit={submit}>
          <SettingRow id="mob-points-limit" label="每日上限" hint="每個帳號一天最多能從打怪拿到多少點，同帳號的角色一起計算，每天午夜重新開始。0 = 不限制。">
            <div className="flex items-center gap-2">
              <Input
                id="mob-points-limit"
                type="number"
                inputMode="numeric"
                min={0}
                max={999_999_999}
                required
                disabled={!settings.data}
                value={value}
                onChange={(e) => setDraft(e.target.value)}
                className="w-32 text-right tabular-nums"
              />
              <span className="text-sm text-muted-foreground">點</span>
              <Button type="submit" size="sm" disabled={!valid || draft === undefined || limit.isPending}>
                {limit.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
                套用
              </Button>
            </div>
          </SettingRow>
        </form>
        {[kind, limit].map((m, i) =>
          m.isError ? (
            <Alert key={i} variant="destructive">
              <AlertTitle>套用失敗</AlertTitle>
              <AlertDescription>{errorMessage(m.error)}</AlertDescription>
            </Alert>
          ) : (
            m.data && <Outcome key={i} saved={m.data.saved} applied={m.data.applied} />
          ),
        )}
      </CardContent>
    </Card>
  )
}

function TiersCard() {
  const list = useGlobalDrops()
  const del = useDeleteGlobalDrop()
  const channels = useChannels()
  const [editing, setEditing] = useState<GlobalDropRow | 'new' | null>(null)
  const rate = channels.data?.[0]?.cashRate ?? 1
  const tiers = (list.data ?? []).filter((r) => r.itemid === 0)
  const average = tiers.reduce((sum, t) => sum + (Math.min(t.chance, PERCENT_TOTAL) / PERCENT_TOTAL) * ((t.minimum_quantity + t.maximum_quantity) / 2), 0) * rate

  return (
    <Card>
      <CardHeader>
        <CardTitle>點數區間與機率</CardTitle>
        <CardDescription>
          每打倒一隻怪物，每一列各自判定一次，中了就在區間裡隨機給點數。可以設定「常常給一點點」加上「偶爾給很多」。
        </CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        <QueryError error={list.error} />
        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>點數</TableHead>
              <TableHead>機率</TableHead>
              <TableHead>範圍</TableHead>
              <TableHead className="w-20" />
            </TableRow>
          </TableHeader>
          <TableBody>
            {tiers.map((t) => (
              <TableRow key={t.id}>
                <TableCell className="tabular-nums">
                  {formatNumber(t.minimum_quantity)}
                  {t.maximum_quantity !== t.minimum_quantity && ` – ${formatNumber(t.maximum_quantity)}`} 點
                </TableCell>
                <TableCell className="tabular-nums">{percentText(t.chance)}</TableCell>
                <TableCell>{t.continent < 0 ? '所有地圖' : `地圖代碼 ${t.continent} 開頭`}</TableCell>
                <TableCell>
                  <div className="flex justify-end gap-1">
                    <Button size="icon-xs" variant="ghost" title="編輯" onClick={() => setEditing(t)}>
                      <Pencil />
                    </Button>
                    <Button size="icon-xs" variant="ghost" title="刪除" disabled={del.isPending} onClick={() => window.confirm('刪除這個點數區間？') && del.mutate(t.id)}>
                      <Trash2 />
                    </Button>
                  </div>
                </TableCell>
              </TableRow>
            ))}
            {list.data && tiers.length === 0 && (
              <TableRow>
                <TableCell colSpan={4} className="py-6 text-center text-sm text-muted-foreground">
                  還沒有設定，打怪不會得到點數
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
        <div className="flex flex-wrap items-center gap-3">
          <Button size="sm" onClick={() => setEditing('new')}>
            <Plus data-icon="inline-start" />
            新增區間
          </Button>
          {tiers.length > 0 && (
            <span className="text-xs text-muted-foreground tabular-nums">
              目前點數倍率 {rate} 倍，平均每隻怪物約 {Number(average.toFixed(2))} 點
            </span>
          )}
          {del.isError && <span className="text-xs text-red-600 dark:text-red-400">{errorMessage(del.error)}</span>}
        </div>
      </CardContent>
      <TierDialog row={editing} rate={rate} onClose={() => setEditing(null)} />
    </Card>
  )
}

function TierDialog({ row, rate, onClose }: { row: GlobalDropRow | 'new' | null; rate: number; onClose: () => void }) {
  const save = useSaveGlobalDrop()
  const [f, setF] = useState({ min: '1', max: '5', chance: '10' })
  useEffect(() => {
    if (row === null) return
    setF(row === 'new' ? { min: '1', max: '5', chance: '10' } : { min: String(row.minimum_quantity), max: String(row.maximum_quantity), chance: String(row.chance / 10_000) })
    save.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [row])

  const min = Number(f.min)
  const max = Number(f.max)
  const chance = toMillionths(f.chance)
  const problem =
    ![min, max].every((n) => Number.isInteger(n) && n >= 1 && n <= MAX_POINTS)
      ? `點數要是 1 到 ${formatNumber(MAX_POINTS)} 的整數`
      : min > max
        ? '最少不能大於最多'
        : chance === null
          ? '機率要是 0.0001 到 100，最多四位小數'
          : null

  function submit(e: FormEvent) {
    e.preventDefault()
    if (problem || chance === null) return
    const patch = { minimum_quantity: min, maximum_quantity: max, chance }
    save.mutate(
      row !== null && row !== 'new'
        ? { id: row.id, patch }
        : { id: undefined, patch: { ...patch, continent: -1, dropType: 0, itemid: 0, questid: 0, comments: '打怪點數' } },
      { onSuccess: onClose },
    )
  }

  return (
    <Dialog open={row !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="sm:max-w-md">
        <form onSubmit={submit} className="flex flex-col gap-4">
          <DialogHeader>
            <DialogTitle>{row === 'new' ? '新增點數區間' : '編輯點數區間'}</DialogTitle>
            <DialogDescription>
              實際拿到的點數還會乘上點數倍率（目前 {rate} 倍）和角色的點數加成。
            </DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-3 gap-3">
            <Field id="points-min" label="最少（點）" value={f.min} onChange={(v) => setF((s) => ({ ...s, min: v }))} />
            <Field id="points-max" label="最多（點）" value={f.max} onChange={(v) => setF((s) => ({ ...s, max: v }))} />
            <Field id="points-chance" label="機率（%）" value={f.chance} onChange={(v) => setF((s) => ({ ...s, chance: v }))} />
          </div>
          {save.isError && (
            <Alert variant="destructive">
              <AlertTitle>存檔失敗</AlertTitle>
              <AlertDescription>{errorMessage(save.error)}</AlertDescription>
            </Alert>
          )}
          <DialogFooter className="items-center">
            {problem && <span className="text-xs text-red-600 dark:text-red-400">{problem}</span>}
            <Button type="submit" size="sm" disabled={save.isPending || problem !== null}>
              {save.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              存檔並生效
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}

function Field({ id, label, value, onChange }: { id: string; label: string; value: string; onChange: (v: string) => void }) {
  return (
    <div className="flex flex-col gap-1.5">
      <Label htmlFor={id}>{label}</Label>
      <Input id={id} inputMode="decimal" required value={value} onChange={(e) => onChange(e.target.value)} className="tabular-nums" />
    </div>
  )
}
