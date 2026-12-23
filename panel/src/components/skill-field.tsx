import { useEffect, useId, useState } from 'react'
import { LoaderCircle } from 'lucide-react'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { useDebounced } from '@/hooks/use-debounced'
import { useSkills } from '@/lib/queries'
import type { SkillHit } from '@/lib/types'
import { cn } from '@/lib/utils'

const ERROR = 'text-xs text-red-600 dark:text-red-400'
const isCode = (text: string) => /^\d+$/.test(text)

interface SkillFieldProps {
  code: string
  onCodeChange: (code: string) => void
  /** null = 最高等級 */
  level: string | null
  onLevelChange: (level: string) => void
  /** 目前的代碼查到的技能，查到之前是 null */
  hit: SkillHit | null
  onHit: (hit: SkillHit | null) => void
}

/**
 * 技能代碼與等級。輸入代碼會在下面顯示技能名稱；輸入名稱則從清單選一個，再填入它的代碼。
 * 能不能使用由伺服器判斷（server.EquipEffects.skillProblem），原因用紅字顯示。
 */
export function SkillField({ code, onCodeChange, level, onLevelChange, hit, onHit }: SkillFieldProps) {
  const [open, setOpen] = useState(false)
  const [active, setActive] = useState(0)
  const listId = useId()
  // WZ 裡的初心者技能前面有 0，例如 0001002
  const text = code.trim().replace(/^0+(?=\d)/, '')
  const query = useDebounced(text, 250)
  const skills = useSkills(query)
  const loading = text !== '' && (query !== text || skills.isPending)
  const hits = loading ? [] : (skills.data ?? [])
  const found = isCode(text) ? (hits.find((h) => h.id === Number(text)) ?? null) : null
  useEffect(() => onHit(found), [found, onHit])

  const choices = found === null ? hits : []
  const showList = open && text !== '' && choices.length > 0

  function pick(h: SkillHit) {
    onCodeChange(String(h.id))
    setOpen(false)
  }

  function onKey(e: React.KeyboardEvent<HTMLInputElement>) {
    if (!showList) return
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      setActive((a) => Math.min(choices.length - 1, a + 1))
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      setActive((a) => Math.max(0, a - 1))
    } else if (e.key === 'Enter' && choices[active]) {
      e.preventDefault()
      pick(choices[active])
    } else if (e.key === 'Escape') {
      e.stopPropagation()
      setOpen(false)
    }
  }

  let error: string | null = null
  if (text === '') error = '請輸入技能代碼'
  else if (loading) error = null
  else if (skills.isError) error = '查詢技能失敗，請確認伺服器是否正常'
  else if (!isCode(text)) error = hits.length > 0 ? '請從清單選擇一個技能' : '找不到這個名稱的技能'
  else if (found === null) error = '找不到這個技能代碼'
  else error = found.problem

  const shownLevel = level ?? (hit ? String(hit.maxLevel) : '')
  const levelOk = hit === null || (isCode(shownLevel.trim()) && Number(shownLevel) >= 1 && Number(shownLevel) <= hit.maxLevel)

  return (
    <div className="flex flex-col gap-1.5">
      <div className="flex items-end gap-2">
        <div className="relative flex min-w-0 flex-1 flex-col gap-1">
          <Label htmlFor="effect-skill-code" className="text-xs text-muted-foreground">
            技能代碼
          </Label>
          <Input
            id="effect-skill-code"
            value={code}
            onChange={(e) => {
              onCodeChange(e.target.value)
              setActive(0)
              setOpen(true)
            }}
            onFocus={() => setOpen(true)}
            onBlur={() => setOpen(false)}
            onKeyDown={onKey}
            placeholder="輸入代碼，或用名稱搜尋"
            autoComplete="off"
            role="combobox"
            aria-expanded={showList}
            aria-controls={listId}
            aria-autocomplete="list"
            aria-invalid={error !== null}
            aria-describedby="effect-skill-result"
          />
          {loading && <LoaderCircle className="absolute right-2.5 bottom-2.5 size-3.5 animate-spin text-muted-foreground" aria-hidden />}
          {showList && (
            <ul id={listId} role="listbox" className="absolute top-full z-20 mt-1 max-h-48 w-full overflow-y-auto rounded-md border bg-popover p-1 text-sm shadow-md">
              {choices.map((h, i) => (
                <li
                  key={h.id}
                  role="option"
                  aria-selected={i === active}
                  onMouseDown={(e) => {
                    e.preventDefault()
                    pick(h)
                  }}
                  onMouseEnter={() => setActive(i)}
                  className={cn('flex cursor-pointer items-center gap-2 rounded-sm px-2 py-1.5', i === active && 'bg-accent text-accent-foreground')}
                >
                  <span className="truncate">{h.name || '（無名稱）'}</span>
                  <span className="ml-auto font-mono text-xs text-muted-foreground">{h.id}</span>
                </li>
              ))}
            </ul>
          )}
        </div>
        <div className="flex w-20 flex-col gap-1">
          <Label htmlFor="effect-skill-level" className="text-xs text-muted-foreground">
            等級
          </Label>
          <Input
            id="effect-skill-level"
            type="number"
            inputMode="numeric"
            min={1}
            max={hit?.maxLevel}
            value={shownLevel}
            onChange={(e) => onLevelChange(e.target.value)}
            disabled={hit === null || hit.problem !== null}
            aria-invalid={!levelOk}
            className="text-right tabular-nums"
          />
        </div>
      </div>
      <div id="effect-skill-result" aria-live="polite" className="flex flex-col gap-1">
        {found && (
          <p className="text-sm font-medium">
            {found.name || '（無名稱）'}
            <span className="ml-2 text-xs font-normal text-muted-foreground">最高 {found.maxLevel} 級</span>
          </p>
        )}
        {loading && <p className="text-xs text-muted-foreground">查詢中…</p>}
        {error && <p className={ERROR}>{error}</p>}
        {!error && !levelOk && hit && <p className={ERROR}>等級請輸入 1 到 {hit.maxLevel}</p>}
        {!error && found?.weapon && <p className="text-xs text-muted-foreground">玩家要拿著{found.weapon}才能施放。</p>}
      </div>
    </div>
  )
}
