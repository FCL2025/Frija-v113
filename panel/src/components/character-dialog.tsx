import { useEffect, useState, type FormEvent } from 'react'
import { AlertTriangle, LoaderCircle, Save, UserX } from 'lucide-react'
import { QueryError } from '@/components/query-error'
import { StatusBadge } from '@/components/status-badge'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { errorMessage } from '@/lib/api'
import { formatDateTime } from '@/lib/format'
import { GM_LEVELS } from '@/lib/gm'
import { useCharacter, useKickCharacter, useUpdateCharacter } from '@/lib/queries'
import type { CharacterPatch } from '@/lib/types'

const CHARACTER_FIELDS: { key: keyof CharacterPatch; label: string }[] = [
  { key: 'gm', label: 'GM 等級' },
  { key: 'level', label: '等級' },
  { key: 'exp', label: '經驗' },
  { key: 'job', label: '職業代碼' },
  { key: 'meso', label: '楓幣' },
  { key: 'fame', label: '人氣' },
  { key: 'ap', label: 'AP' },
  { key: 'str', label: 'STR' },
  { key: 'dex', label: 'DEX' },
  { key: 'int', label: 'INT' },
  { key: 'luk', label: 'LUK' },
  { key: 'hp', label: 'HP' },
  { key: 'maxhp', label: '最大 HP' },
  { key: 'mp', label: 'MP' },
  { key: 'maxmp', label: '最大 MP' },
  { key: 'map', label: '地圖' },
  { key: 'spawnpoint', label: '出生點' },
  { key: 'hair', label: '髮型' },
  { key: 'face', label: '臉型' },
  { key: 'skincolor', label: '膚色' },
  { key: 'gender', label: '性別' },
  { key: 'beans', label: '豆豆' },
  { key: 'sp', label: 'SP（逗號分隔）' },
]

/** 單一角色的完整編輯對話框；「玩家」的右鍵選單與「帳號與角色」共用 */
export function CharacterDialog({ id, onClose }: { id: number | null; onClose: () => void }) {
  const detail = useCharacter(id)
  const update = useUpdateCharacter()
  const kick = useKickCharacter()
  const c = detail.data
  const [draft, setDraft] = useState<Record<string, string>>({})
  useEffect(() => {
    if (!c) return
    const d: Record<string, string> = {}
    for (const f of CHARACTER_FIELDS) d[f.key] = String(c[f.key])
    setDraft(d)
  }, [c])
  useEffect(() => {
    update.reset()
    kick.reset()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id])

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!c) return
    const patch: Record<string, unknown> = {}
    for (const f of CHARACTER_FIELDS) {
      if (draft[f.key] !== String(c[f.key])) patch[f.key] = f.key === 'sp' ? draft[f.key] : Number(draft[f.key])
    }
    if (Object.keys(patch).length === 0) return
    update.mutate({ id: c.id, patch: patch as CharacterPatch })
  }

  return (
    <Dialog open={id !== null} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90svh] overflow-y-auto sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            角色 {c ? c.name : '…'}
            {c && <span className="text-sm font-normal text-muted-foreground">#{c.id} · 帳號 #{c.accountId}</span>}
            {c?.online && <StatusBadge tone="good">線上 · 頻道 {c.onlineChannel}</StatusBadge>}
          </DialogTitle>
          <DialogDescription>
            線上角色會直接改記憶體裡的角色並推送更新給玩家（立即看得到），同時寫入資料庫；離線角色只寫資料庫，下次登入生效。
          </DialogDescription>
        </DialogHeader>
        <QueryError error={detail.error} />
        {c && (
          <form onSubmit={submit} className="flex flex-col gap-4">
            {c.online && (
              <Alert>
                <AlertTriangle />
                <AlertTitle>角色在線上（頻道 {c.onlineChannel}，地圖 {c.onlineMap}）</AlertTitle>
                <AlertDescription className="flex flex-wrap items-center gap-2">
                  儲存會即時套用到線上角色；改地圖或出生點會把角色傳送過去，性別要重新登入才看得到。
                  <Button type="button" size="xs" variant="outline" disabled={kick.isPending} onClick={() => kick.mutate(c.id)}>
                    <UserX data-icon="inline-start" />
                    踢下線
                  </Button>
                  {kick.data && <span>已關閉連線，幾秒後重新整理</span>}
                  {kick.isError && <span className="text-red-600 dark:text-red-400">{errorMessage(kick.error)}</span>}
                </AlertDescription>
              </Alert>
            )}
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              {CHARACTER_FIELDS.map((f) => (
                <div key={f.key} className="flex flex-col gap-1">
                  <Label htmlFor={`chr-${f.key}`} className="text-xs">
                    {f.label}
                  </Label>
                  {f.key === 'gm' ? (
                    <Select value={draft.gm ?? ''} onValueChange={(v) => setDraft((d) => ({ ...d, gm: v }))}>
                      <SelectTrigger id="chr-gm" className="w-full text-xs">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        {GM_LEVELS.map((g) => (
                          <SelectItem key={g.level} value={String(g.level)}>
                            {g.level} · {g.label}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  ) : (
                    <Input
                      id={`chr-${f.key}`}
                      value={draft[f.key] ?? ''}
                      onChange={(e) => setDraft((d) => ({ ...d, [f.key]: e.target.value }))}
                      className="h-8 font-mono text-xs"
                      type={f.key === 'sp' ? 'text' : 'number'}
                      inputMode="numeric"
                    />
                  )}
                </div>
              ))}
            </div>
            <div className="text-xs text-muted-foreground">
              職業 {c.jobName}（{c.job}） · 公會 {c.guildid || '—'} · 建立於 {c.createdate ? formatDateTime(c.createdate) : '—'}
            </div>
            {update.isError && (
              <Alert variant="destructive">
                <AlertTitle>寫入失敗</AlertTitle>
                <AlertDescription>{errorMessage(update.error)}</AlertDescription>
              </Alert>
            )}
            {update.data && (
              <div className="flex flex-wrap items-center gap-2 text-xs">
                <StatusBadge tone="good">已寫入 {update.data.saved.columns.join(', ')}</StatusBadge>
                {update.data.applied.live && update.data.applied.live.length > 0 && (
                  <StatusBadge tone="good">線上已生效：{update.data.applied.live.join(', ')}</StatusBadge>
                )}
                {update.data.applied.nextLogin && update.data.applied.nextLogin.length > 0 && (
                  <StatusBadge tone="warning">重新登入後可見：{update.data.applied.nextLogin.join(', ')}</StatusBadge>
                )}
                {!update.data.applied.ok && <StatusBadge tone="critical">{update.data.applied.error}</StatusBadge>}
              </div>
            )}
            <DialogFooter>
              <Button type="submit" size="sm" disabled={update.isPending}>
                {update.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
                {c.online ? '儲存（即時套用）' : '儲存'}
              </Button>
            </DialogFooter>
          </form>
        )}
      </DialogContent>
    </Dialog>
  )
}
