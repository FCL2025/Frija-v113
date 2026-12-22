import { useState, type FormEvent } from 'react'
import { Backpack, EyeOff, LoaderCircle, Save, TrendingUp, type LucideIcon } from 'lucide-react'
import { Outcome } from '@/components/outcome'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { SettingRow } from '@/components/setting-row'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Switch } from '@/components/ui/switch'
import { errorMessage } from '@/lib/api'
import { useChannels, usePutSetting, useSetRates, useSettings } from '@/lib/queries'
import type { RatesRequest } from '@/lib/types'

// 單欄排列：每張卡片的高度只由自己的內容決定，不會被旁邊的卡片撐開。
export function GameSection() {
  return (
    <div className="flex max-w-3xl flex-col gap-4">
      <PageHeader title="遊戲設置" description="立刻套用到線上伺服器，並寫回 Settings.ini，重啟後仍然有效" />
      <RatesCard />
      <SwitchCard
        icon={Backpack}
        title="新角色"
        id="new-char-full-slots"
        settingKey="tms.NewCharFullSlots"
        label="新角色欄位全開"
        hint="開啟：新創的角色背包每一欄都是 96 格，帳號的倉庫也擴充到 48 格，不用再購買擴充。已有的角色背包不變，關閉後也不會縮回。"
      />
      <SwitchCard
        icon={EyeOff}
        title="GM"
        id="gm-auto-hide"
        settingKey="tms.GmAutoHide"
        label="GM 自動隱身"
        hint="開啟：GM 下次登入、換頻道或離開商城時自動隱身。關閉：隱身中的 GM 立刻現身，之後只有輸入 !hide 才會隱身。"
      />
    </div>
  )
}

/* ---------------------------------------------------------------------- */
/* 倍率                                                                     */
/* ---------------------------------------------------------------------- */

const RATE_FIELDS: {
  key: keyof RatesRequest
  label: string
  hint: string
  channelKey: 'expRate' | 'mesoRate' | 'dropRate' | 'cashRate'
}[] = [
  { key: 'exp', label: '經驗', hint: '打怪獲得的經驗值', channelKey: 'expRate' },
  { key: 'meso', label: '楓幣', hint: '怪物掉落的楓幣數量', channelKey: 'mesoRate' },
  { key: 'drop', label: '掉寶', hint: '怪物掉落道具的機率', channelKey: 'dropRate' },
  { key: 'cash', label: '點數', hint: '打怪獲得的點數', channelKey: 'cashRate' },
]

function RatesCard() {
  const channels = useChannels()
  const mutation = useSetRates()
  // 只記改過的欄位，其餘跟著線上值走（頻道 1 代表全部）
  const [draft, setDraft] = useState<Partial<Record<keyof RatesRequest, string>>>({})
  const first = channels.data?.[0]
  const valueOf = (f: (typeof RATE_FIELDS)[number]) => draft[f.key] ?? (first ? String(first[f.channelKey]) : '')
  const touched = Object.keys(draft).length > 0

  const inconsistent = RATE_FIELDS.some((f) => new Set(channels.data?.map((c) => c[f.channelKey])).size > 1)

  function submit(e: FormEvent) {
    e.preventDefault()
    const body: RatesRequest = {}
    for (const f of RATE_FIELDS) {
      const n = Number(valueOf(f))
      if (!Number.isInteger(n) || n < 1) return
      body[f.key] = n
    }
    mutation.mutate(body, { onSuccess: () => setDraft({}) })
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <TrendingUp className="size-4" aria-hidden />
          倍率
        </CardTitle>
        <CardDescription>套用到所有頻道，線上玩家不用重新登入。</CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <QueryError error={channels.error} />
          {inconsistent && (
            <Alert>
              <AlertTitle>各頻道倍率不一致</AlertTitle>
              <AlertDescription>表單顯示的是頻道 1 的值；套用後所有頻道會一致。</AlertDescription>
            </Alert>
          )}
          <div className="flex flex-col divide-y border-b">
            {RATE_FIELDS.map((f) => (
              <SettingRow key={f.key} id={`rate-${f.key}`} label={f.label} hint={f.hint}>
                <div className="flex items-center gap-2">
                  <Input
                    id={`rate-${f.key}`}
                    type="number"
                    inputMode="numeric"
                    min={1}
                    max={100000}
                    required
                    value={valueOf(f)}
                    onChange={(e) => setDraft((d) => ({ ...d, [f.key]: e.target.value }))}
                    className="w-28 text-right tabular-nums"
                  />
                  <span className="text-sm text-muted-foreground">倍</span>
                </div>
              </SettingRow>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <Button type="submit" disabled={mutation.isPending || !channels.data}>
              {mutation.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              套用並保存
            </Button>
            {touched && (
              <Button type="button" variant="ghost" size="sm" onClick={() => setDraft({})}>
                還原成線上值
              </Button>
            )}
            {mutation.data && (
              <Outcome saved={mutation.data.saved} applied={{ ...mutation.data.applied, mode: 'live' }} />
            )}
          </div>
          {mutation.isError && (
            <Alert variant="destructive">
              <AlertTitle>套用失敗</AlertTitle>
              <AlertDescription>{errorMessage(mutation.error)}</AlertDescription>
            </Alert>
          )}
        </form>
      </CardContent>
    </Card>
  )
}

/* ---------------------------------------------------------------------- */
/* 開關                                                                     */
/* ---------------------------------------------------------------------- */

interface SwitchCardProps {
  icon: LucideIcon
  title: string
  id: string
  settingKey: string
  label: string
  hint: string
}

/** 只有一個開關的卡片，對應 Settings.ini 裡預設為 false 的設定。 */
function SwitchCard({ icon: Icon, title, id, settingKey, label, hint }: SwitchCardProps) {
  const settings = useSettings()
  const put = usePutSetting()

  // 檔案裡還沒有這個設定時視為關閉，第一次切換會把它寫進去
  const current = settings.data?.entries.find((e) => e.key === settingKey)?.runtimeValue
  const enabled = put.isPending ? put.variables.value === 'true' : current?.trim().toLowerCase() === 'true'

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <Icon className="size-4" aria-hidden />
          {title}
        </CardTitle>
        <CardDescription>開關切換後立刻保存，不用另外按按鈕。</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        <QueryError error={settings.error} />
        <SettingRow id={id} label={label} hint={hint}>
          <Switch
            id={id}
            checked={enabled}
            disabled={!settings.data || put.isPending}
            onCheckedChange={(on) => put.mutate({ key: settingKey, value: String(on) })}
          />
        </SettingRow>
        {put.isError && (
          <Alert variant="destructive">
            <AlertTitle>切換失敗</AlertTitle>
            <AlertDescription>{errorMessage(put.error)}</AlertDescription>
          </Alert>
        )}
        {put.data && <Outcome saved={put.data.saved} applied={put.data.applied} />}
      </CardContent>
    </Card>
  )
}
