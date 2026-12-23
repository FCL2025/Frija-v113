import type { LucideIcon } from 'lucide-react'
import { Code2, Database, Dices, FileText, Gamepad2, Hammer, LayoutDashboard, Radio, Settings2, ShoppingBag, SlidersHorizontal, Sparkles, Store, Terminal, UserCog, Users, Zap } from 'lucide-react'

export type SectionId =
  | 'dashboard'
  | 'channels'
  | 'players'
  | 'logs'
  | 'settings'
  | 'game'
  | 'launcher'
  | 'actions'
  | 'scripts'
  | 'accounts'
  | 'data'
  | 'shops'
  | 'cashshop'
  | 'equipeffects'
  | 'gachapon'
  | 'maker'
  | 'commands'

export type SectionGroup = '監控' | '管理' | '說明'

export interface SectionMeta {
  id: SectionId
  label: string
  icon: LucideIcon
  group: SectionGroup
}

export const SECTIONS: readonly SectionMeta[] = [
  { id: 'dashboard', label: '儀表板', icon: LayoutDashboard, group: '監控' },
  { id: 'channels', label: '頻道', icon: Radio, group: '監控' },
  { id: 'players', label: '玩家', icon: Users, group: '監控' },
  { id: 'logs', label: '日誌', icon: FileText, group: '監控' },
  { id: 'game', label: '遊戲設置', icon: SlidersHorizontal, group: '管理' },
  { id: 'launcher', label: '登入器功能', icon: Gamepad2, group: '管理' },
  { id: 'actions', label: '即時操作', icon: Zap, group: '管理' },
  { id: 'settings', label: '設定檔', icon: Settings2, group: '管理' },
  { id: 'accounts', label: '帳號與角色', icon: UserCog, group: '管理' },
  { id: 'data', label: '掉寶', icon: Database, group: '管理' },
  { id: 'shops', label: '商店', icon: Store, group: '管理' },
  { id: 'cashshop', label: '商城', icon: ShoppingBag, group: '管理' },
  { id: 'equipeffects', label: '道具效果', icon: Sparkles, group: '管理' },
  { id: 'gachapon', label: '轉蛋機', icon: Dices, group: '管理' },
  { id: 'maker', label: '強化合成', icon: Hammer, group: '管理' },
  { id: 'scripts', label: '腳本', icon: Code2, group: '管理' },
  { id: 'commands', label: 'GM 指令', icon: Terminal, group: '說明' },
]

export const SECTION_GROUPS: readonly SectionGroup[] = ['監控', '管理', '說明']

export const DEFAULT_SECTION: SectionId = 'dashboard'

export function isSectionId(v: string): v is SectionId {
  return SECTIONS.some((s) => s.id === v)
}

/** 從 location.hash 讀目前的分頁（`#players` → 'players'） */
export function sectionFromHash(hash: string = location.hash): SectionId {
  const id = hash.replace(/^#\/?/, '')
  return isSectionId(id) ? id : DEFAULT_SECTION
}
