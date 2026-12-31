import { useState, type FormEvent } from 'react'
import { Gamepad2, LoaderCircle, Save, Swords } from 'lucide-react'
import { Outcome } from '@/components/outcome'
import { PageHeader } from '@/components/page-header'
import { QueryError } from '@/components/query-error'
import { SettingGrid, SettingRow, SettingTile } from '@/components/setting-row'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Switch } from '@/components/ui/switch'
import { errorMessage } from '@/lib/api'
import { usePutSetting, useSettings } from '@/lib/queries'

// 送給 Frija-TMSLauncher 的設定。原本的客戶端收不到，所以和其他遊戲設置分開放。
export function LauncherSection() {
  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="登入器功能"
        description="只對使用 Frija-TMSLauncher 的玩家有效。立刻送給線上玩家，並寫回 Settings.ini，重啟後仍然有效"
      />
      <DamageCard />
      <OptionsCard />
    </div>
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
        <CardDescription>
          伺服器對所有玩家都會套用這個上限；超過 199,999 的部分只有使用登入器的玩家打得出來。
        </CardDescription>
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
/* 玩法開關                                                                 */
/* ---------------------------------------------------------------------- */

// 與後端的 server.ClientOptions.Option 相同，預設值也要一致。同性結婚和點裝不分性別伺服器也會檢查，其他只改變客戶端
const OPTIONS: { key: string; label: string; hint: string; defaultOn: boolean }[] = [
  {
    key: 'tms.DoubleJump',
    label: '二段跳',
    hint: '在空中再按一次跳躍鍵就使用二段跳，需要角色學會二段跳技能。',
    defaultOn: true,
  },
  {
    key: 'tms.NoMeleeSwing',
    label: '近戰不揮空',
    hint: '弓、弩、拳套、火槍貼著怪物時照樣射擊和施放技能，不會變成揮打。',
    defaultOn: false,
  },
  {
    key: 'tms.NoActionLock',
    label: '攻擊後立刻操作',
    hint: '攻擊或被怪物撞到後，可以馬上換裝備、換頻道、進商城，不會出現「現在無法操作，請稍後再試」。',
    defaultOn: false,
  },
  {
    key: 'tms.PrimaryStatOnly',
    label: '能力值只點主屬',
    hint: '能力值視窗的自動配點把所有點數加到職業的主要屬性，例如劍士加力量、盜賊加幸運。關閉時會先補足裝備需要的副屬性。',
    defaultOn: false,
  },
  {
    key: 'tms.SameSexMarriage',
    label: '同性結婚',
    hint: '相同性別的角色也可以求婚和結婚，女性角色也能做訂婚戒指、使用訂婚戒指盒、開始婚禮。關閉時只有男性能求婚，而且對象必須是不同性別。',
    defaultOn: false,
  },
  {
    key: 'tms.NoSkillJobLimit',
    label: '技能自由加點',
    hint: '一、二、三轉的技能點數沒有用完，也可以直接加後面轉職的技能。關閉時會顯示「一轉技能點數不足！」等訊息，必須先把前面的點數用完。技能本身需要的前置技能不受影響。',
    defaultOn: false,
  },
  {
    key: 'tms.NoCashGenderLimit',
    label: '點裝不分性別',
    hint: '角色可以穿另一個性別的點數裝備，商城也能購買、試穿和送禮。一般裝備仍有性別限制。關閉後，已經穿上的不會被脫下。',
    defaultOn: false,
  },
  {
    key: 'tms.AutoSkill',
    label: '自動施放技能',
    hint: '技能視窗的增益和召喚技能會多一個「自動」按鈕，玩家開啟後，效果消失時會自動再施放。城鎮裡會暫停，MP 和材料照常消耗。關閉後按鈕會消失。玩家的客戶端需要 UI2.wz。',
    defaultOn: false,
  },
  {
    key: 'tms.JumpAttack',
    label: '全職業跳打',
    hint: '所有職業都能在跳躍時使用普通攻擊和施放技能，例如法師、弓箭手和槍神。關閉時恢復各職業原有的跳躍攻擊限制。',
    defaultOn: false,
  },
]

function OptionsCard() {
  const settings = useSettings()
  const put = usePutSetting()

  // 檔案裡還沒有這個設定時用預設值，第一次切換會把它寫進去
  function isOn(o: (typeof OPTIONS)[number]) {
    if (put.isPending && put.variables.key === o.key) return put.variables.value === 'true'
    const value = settings.data?.entries.find((e) => e.key === o.key)?.runtimeValue?.trim().toLowerCase()
    return value === 'true' || (value !== 'false' && o.defaultOn)
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <Gamepad2 className="size-4" aria-hidden />
          玩法
        </CardTitle>
        <CardDescription>開關切換後立刻保存，線上玩家馬上生效，不用重新登入。</CardDescription>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        <QueryError error={settings.error} />
        <SettingGrid>
          {OPTIONS.map((o) => (
            <SettingTile key={o.key} id={o.key} label={o.label} hint={o.hint}>
              <Switch
                id={o.key}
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
