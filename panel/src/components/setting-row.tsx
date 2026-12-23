import type { ReactNode } from 'react'
import { Label } from '@/components/ui/label'

/** 一列設定：左邊名稱與說明，右邊控制項。 */
export function SettingRow({ id, label, hint, children }: { id: string; label: string; hint: ReactNode; children: ReactNode }) {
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

/** 並排的設定格子，寬螢幕一列三格。 */
export function SettingGrid({ children }: { children: ReactNode }) {
  return <div className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">{children}</div>
}

/** 一格設定：名稱和控制項在上面，說明用整格的寬度。 */
export function SettingTile({ id, label, hint, children }: { id: string; label: string; hint: ReactNode; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-1.5 rounded-lg border p-3">
      <div className="flex min-h-8 items-center justify-between gap-3">
        <Label htmlFor={id}>{label}</Label>
        <div className="shrink-0">{children}</div>
      </div>
      <p className="text-xs text-muted-foreground">{hint}</p>
    </div>
  )
}
