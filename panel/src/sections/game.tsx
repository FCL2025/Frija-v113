import { useState, type FormEvent } from 'react'
import { ChevronsUp, LoaderCircle, Save, ToggleRight, TrendingUp } from 'lucide-react'
import { Outcome } from '@/components/outcome'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { SettingGrid, SettingTile } from '@/components/setting-row'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Switch } from '@/components/ui/switch'
import { errorMessage } from '@/lib/api'
import { useChannels, usePutSetting, useSetRates, useSettings } from '@/lib/queries'
import type { RatesRequest } from '@/lib/types'

// 倍率和等級並排，開關一列三格，寬螢幕上不用捲動。items-start 讓卡片高度只由自己的內容決定。
export function GameSection() {
  return (
    <div className="flex flex-col gap-4">
      <PageHeader title="遊戲設置" description="立刻套用到線上伺服器，並寫回 Settings.ini，重啟後仍然有效" />
      <div className="grid items-start gap-4 xl:grid-cols-3">
        <div className="xl:col-span-2">
          <RatesCard />
        </div>
        <MaxLevelCard />
      </div>
      <SwitchesCard />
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
  { key: 'cash', label: '點數', hint: '打怪獲得的點數，機率和多寡在「掉寶」頁的「打怪點數」設定', channelKey: 'cashRate' },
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
          <div className="grid gap-3 md:grid-cols-2">
            {RATE_FIELDS.map((f) => (
              <SettingTile key={f.key} id={`rate-${f.key}`} label={f.label} hint={f.hint}>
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
              </SettingTile>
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
/* 等級上限                                                                 */
/* ---------------------------------------------------------------------- */

// 與後端的 server.MaxLevel 相同
const MAX_LEVEL = 'tms.MaxLevel'
const DEFAULT_MAX_LEVEL = 200
const HIGHEST_MAX_LEVEL = 999

function MaxLevelCard() {
  const settings = useSettings()
  const put = usePutSetting()
  const [draft, setDraft] = useState<string>()

  // 檔案裡還沒有這個設定時，伺服器用的是 v113 原本的上限
  const current = settings.data?.entries.find((e) => e.key === MAX_LEVEL)?.runtimeValue?.trim()
  const value = draft ?? (settings.data ? current || String(DEFAULT_MAX_LEVEL) : '')
  const level = Number(value)
  const valid = Number.isInteger(level) && level >= 1 && level <= HIGHEST_MAX_LEVEL

  function submit(e: FormEvent) {
    e.preventDefault()
    if (!valid) return
    put.mutate({ key: MAX_LEVEL, value: String(level) }, { onSuccess: () => setDraft(undefined) })
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <ChevronsUp className="size-4" aria-hidden />
          等級
        </CardTitle>
        <CardDescription>
          超過 200 等需要玩家使用新版的 Frija-TMSLauncher，否則經驗條會超出畫面，超過 255 的等級也顯示不出來。
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <QueryError error={settings.error} />
          <SettingTile
            id="max-level"
            label="最高等級"
            hint="原本是 200，最高可設 999。滿等後不再累積經驗值，200 等以上每一級需要 2,147,483,647 經驗值。皇家騎士團的上限仍是 120。調低時，已經超過的角色等級不變。"
          >
            <Input
              id="max-level"
              type="number"
              inputMode="numeric"
              min={1}
              max={HIGHEST_MAX_LEVEL}
              required
              disabled={!settings.data}
              value={value}
              onChange={(e) => setDraft(e.target.value)}
              className="w-28 text-right tabular-nums"
            />
          </SettingTile>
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
/* 開關                                                                     */
/* ---------------------------------------------------------------------- */

// 預設值要和伺服器一致
const SWITCHES: { key: string; id: string; label: string; hint: string; defaultOn: boolean }[] = [
  {
    key: 'tms.NewCharFullSlots',
    id: 'new-char-full-slots',
    label: '新角色欄位全開',
    hint: '開啟：新創的角色背包每一欄都是 96 格，帳號的倉庫也擴充到 48 格，不用再購買擴充。已有的角色背包不變，關閉後也不會縮回。',
    defaultOn: false,
  },
  {
    key: 'tms.PetNoHunger',
    id: 'pet-no-hunger',
    label: '寵物不會餓',
    hint: '開啟：寵物的飢餓度不再下降，不用餵食也不會自己回家。已經餓了的寵物不會自動恢復，餵一次就好。',
    defaultOn: false,
  },
  {
    key: 'tms.AuctionMenu',
    id: 'auction-menu',
    label: '拍賣按鈕開啟功能選單',
    hint: '開啟：玩家按拍賣按鈕會出現功能選單，有傳送、倉庫、商店、宅配、獎勵和造型。內容在「腳本」頁的「自訂」修改。關閉：顯示目前暫停使用。',
    defaultOn: true,
  },
  {
    key: 'tms.GmAutoHide',
    id: 'gm-auto-hide',
    label: 'GM 自動隱身',
    hint: '開啟：GM 下次登入、換頻道或離開商城時自動隱身。關閉：隱身中的 GM 立刻現身，之後只有輸入 !hide 才會隱身。',
    defaultOn: false,
  },
]

function SwitchesCard() {
  const settings = useSettings()
  const put = usePutSetting()

  // 檔案裡還沒有這個設定時用預設值，第一次切換會把它寫進去
  function isOn(o: (typeof SWITCHES)[number]) {
    if (put.isPending && put.variables.key === o.key) return put.variables.value === 'true'
    const value = settings.data?.entries.find((e) => e.key === o.key)?.runtimeValue?.trim().toLowerCase()
    return value === 'true' || (value !== 'false' && o.defaultOn)
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <ToggleRight className="size-4" aria-hidden />
          開關
        </CardTitle>
        <CardDescription>切換後立刻保存，不用另外按按鈕。</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        <QueryError error={settings.error} />
        <SettingGrid>
          {SWITCHES.map((o) => (
            <SettingTile key={o.key} id={o.id} label={o.label} hint={o.hint}>
              <Switch
                id={o.id}
                checked={isOn(o)}
                disabled={!settings.data || put.isPending}
                onCheckedChange={(on) => put.mutate({ key: o.key, value: String(on) })}
              />
            </SettingTile>
          ))}
        </SettingGrid>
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
