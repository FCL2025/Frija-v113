import { useState, type FormEvent, type ReactNode } from 'react'
import { EyeOff, LoaderCircle, Save, Swords, TrendingUp } from 'lucide-react'
import { Outcome } from '@/components/outcome'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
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
      <DamageCard />
      <GmCard />
    </div>
  )
}

/** 一列設定：左邊名稱與說明，右邊控制項。 */
function SettingRow({ id, label, hint, children }: { id: string; label: string; hint: string; children: ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-6 py-3 first:pt-0">
      <div className="min-w-0">
        <Label htmlFor={id}>{label}</Label>
        <p className="mt-1 text-xs text-muted-foreground">{hint}</p>
      </div>
      <div className="shrink-0">{children}</div>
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
/* 傷害上限                                                                 */
/* ---------------------------------------------------------------------- */

// 與後端的 server.DamageCap 相同
const MAX_DAMAGE = 'tms.MaxDamage'
const DEFAULT_MAX_DAMAGE = 199_999
const HIGHEST_MAX_DAMAGE = 999_999_999_999_999

const compactNumber = new Intl.NumberFormat('zh-TW', { notation: 'compact', maximumFractionDigits: 2 })

function DamageCard() {
  const settings = useSettings()
  const put = usePutSetting()
  const [draft, setDraft] = useState<string>()

  // 檔案裡還沒有這個設定時，伺服器用的是客戶端原本的上限
  const current = settings.data?.entries.find((e) => e.key === MAX_DAMAGE)?.runtimeValue?.trim()
  const value = draft ?? (settings.data ? current || String(DEFAULT_MAX_DAMAGE) : '')
  const amount = Number(value)
  const valid = Number.isInteger(amount) && amount >= 1 && amount <= HIGHEST_MAX_DAMAGE

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!valid) return
    put.mutate({ key: MAX_DAMAGE, value: String(amount) }, { onSuccess: () => setDraft(undefined) })
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <Swords className="size-4" aria-hidden />
          傷害
        </CardTitle>
        <CardDescription>套用到所有頻道，線上玩家不用重新登入。超過 199,999 需要使用新版登入器。</CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <QueryError error={settings.error} />
          <div className="border-b">
            <SettingRow
              id="max-damage"
              label="傷害上限"
              hint={`每一擊的最高傷害，原本是 199,999，最高可設 999,999,999,999,999。${valid ? `目前輸入：${compactNumber.format(amount)}` : ''}`}
            >
              <Input
                id="max-damage"
                type="number"
                inputMode="numeric"
                min={1}
                max={HIGHEST_MAX_DAMAGE}
                required
                disabled={!settings.data}
                value={value}
                onChange={(e) => setDraft(e.target.value)}
                className="w-48 text-right tabular-nums"
              />
            </SettingRow>
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <Button type="submit" disabled={put.isPending || !settings.data}>
              {put.isPending ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <Save data-icon="inline-start" />}
              套用並保存
            </Button>
            {draft !== undefined && (
              <Button type="button" variant="ghost" size="sm" onClick={() => setDraft(undefined)}>
                還原成線上值
              </Button>
            )}
            {put.data && <Outcome saved={put.data.saved} applied={put.data.applied} />}
          </div>
          {put.isError && (
            <Alert variant="destructive">
              <AlertTitle>套用失敗</AlertTitle>
              <AlertDescription>{errorMessage(put.error)}</AlertDescription>
            </Alert>
          )}
        </form>
      </CardContent>
    </Card>
  )
}

/* ---------------------------------------------------------------------- */
/* GM                                                                       */
/* ---------------------------------------------------------------------- */

const GM_AUTO_HIDE = 'tms.GmAutoHide'

function GmCard() {
  const settings = useSettings()
  const put = usePutSetting()

  // 檔案裡還沒有這個設定時視為關閉，第一次切換會把它寫進去
  const current = settings.data?.entries.find((e) => e.key === GM_AUTO_HIDE)?.runtimeValue
  const enabled = put.isPending ? put.variables.value === 'true' : current?.trim().toLowerCase() === 'true'

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <EyeOff className="size-4" aria-hidden />
          GM
        </CardTitle>
        <CardDescription>開關切換後立刻保存，不用另外按按鈕。</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        <QueryError error={settings.error} />
        <SettingRow
          id="gm-auto-hide"
          label="GM 自動隱身"
          hint="開啟：GM 下次登入、換頻道或離開商城時自動隱身。關閉：隱身中的 GM 立刻現身，之後只有輸入 !hide 才會隱身。"
        >
          <Switch
            id="gm-auto-hide"
            checked={enabled}
            disabled={!settings.data || put.isPending}
            onCheckedChange={(on) => put.mutate({ key: GM_AUTO_HIDE, value: String(on) })}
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
