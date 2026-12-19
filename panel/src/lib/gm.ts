/** 角色的 GM 等級，對應後端 ServerConstants.PlayerGMRank */
export const GM_LEVELS = [
  { level: 0, label: '一般玩家' },
  { level: 1, label: '實習 GM' },
  { level: 2, label: 'GM' },
  { level: 3, label: '管理員' },
] as const
