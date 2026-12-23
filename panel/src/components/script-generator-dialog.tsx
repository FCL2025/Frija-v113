import { useEffect, useRef } from 'react'
import { AlertTriangle, CheckCircle2, FileCode2, LoaderCircle, WandSparkles } from 'lucide-react'
import { QueryError } from '@/components/query-error'
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Progress } from '@/components/ui/progress'
import { errorMessage } from '@/lib/api'
import { formatNumber } from '@/lib/format'
import { useGenerateStyles, useStyleGenerator } from '@/lib/queries'
import type { StyleGeneratorResult } from '@/lib/types'

/** 依伺服器的 wz 產生腳本內容。之後要加其他腳本，就在這裡多放一塊。 */
export function ScriptGeneratorDialog({
  open,
  onClose,
  editing,
  onGenerated,
  onOpenScript,
}: {
  open: boolean
  onClose: () => void
  /** 編輯器裡有未存檔修改的自訂腳本 */
  editing: string | null
  onGenerated: (script: string) => void
  onOpenScript: (script: string) => void
}) {
  const state = useStyleGenerator()
  const generate = useGenerateStyles()
  const data = state.data
  const running = generate.isPending || !!data?.running
  const blocked = !!data && editing === data.script

  // 從生成中變成完成的那一刻，通知編輯器重新讀檔
  const wasRunning = useRef(false)
  useEffect(() => {
    if (!data) return
    if (wasRunning.current && !data.running && data.result?.changed) onGenerated(data.script)
    wasRunning.current = data.running
  }, [data, onGenerated])

  return (
    <Dialog open={open} onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>腳本生成</DialogTitle>
          <DialogDescription>依伺服器 wz 資料夾現有的內容，自動產生腳本。</DialogDescription>
        </DialogHeader>
        <QueryError error={state.error} />

        <div className="flex flex-col gap-3 rounded-lg border p-3" data-generator="styles">
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0">
              <div className="text-sm font-medium">造型（髮型與臉型）</div>
              <div className="truncate font-mono text-xs text-muted-foreground">custom/{data?.script ?? '…'}</div>
            </div>
            <Button size="sm" onClick={() => generate.mutate()} disabled={!data || running || blocked}>
              {running ? <LoaderCircle className="animate-spin" data-icon="inline-start" /> : <WandSparkles data-icon="inline-start" />}
              {running ? '生成中' : '生成'}
            </Button>
          </div>
          <p className="text-xs text-muted-foreground">
            讀取 Character.wz（含 Character2.wz 等分割檔）的髮型和臉型，產生最新版的腳本。費用和每段的數量會保留，其他自己改過的內容會被換掉，原本的檔案會先備份。
            玩家的客戶端也要有同樣的造型，伺服器的 wz 必須和客戶端一致。
          </p>
          {blocked && <p className="text-xs text-amber-700 dark:text-amber-400">這支腳本有未存檔的修改，請先存檔或關閉它。</p>}

          {data?.running && (
            <div className="flex flex-col gap-1.5">
              <Progress value={data.total ? (data.done / data.total) * 100 : 0} />
              <div className="text-xs text-muted-foreground tabular-nums">
                {data.total ? `已檢查 ${formatNumber(data.done)} / ${formatNumber(data.total)} 個檔案` : '正在列出檔案…'}
                ，第一次讀取可能要幾分鐘
              </div>
            </div>
          )}
          {!running && (generate.isError || data?.error) && (
            <Alert variant="destructive">
              <AlertTriangle />
              <AlertTitle>沒有生成</AlertTitle>
              <AlertDescription>{generate.isError ? errorMessage(generate.error) : data?.error}</AlertDescription>
            </Alert>
          )}
          {!running && data?.result && <Result result={data.result} onOpen={() => onOpenScript(data.script)} />}
        </div>
      </DialogContent>
    </Dialog>
  )
}

function Result({ result, onOpen }: { result: StyleGeneratorResult; onOpen: () => void }) {
  const rows: [string, number[]][] = [
    ['髮型', result.hairs],
    ['臉型', result.faces],
  ]
  return (
    <Alert>
      <CheckCircle2 />
      <AlertTitle>{result.changed ? '已生成並生效' : '腳本已經是最新的，檔案沒有變更'}</AlertTitle>
      <AlertDescription>
        <ul className="tabular-nums">
          {rows.map(([label, [men, women, both]]) => (
            <li key={label}>
              {label} {formatNumber(men + women + both)} 種：男生 {formatNumber(men)}、女生 {formatNumber(women)}、共用 {formatNumber(both)}
            </li>
          ))}
        </ul>
        {result.unusable > 0 && <p>另有 {formatNumber(result.unusable)} 種的檔案不完整，已略過。</p>}
        {result.backup && <p>原本的檔案：{result.backup}</p>}
        <Button size="sm" variant="outline" className="mt-2" onClick={onOpen}>
          <FileCode2 data-icon="inline-start" />
          開啟腳本
        </Button>
      </AlertDescription>
    </Alert>
  )
}
