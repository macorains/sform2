// adminApi の GroupServiceImpl.MaxLimit と同じ値
export const MAX_LIMIT = 100000

// adminApi の GroupController が返すエラーコード（{"message": code}）を表示用の文言に変換する
const messages = {
  NOT_FOUND: 'グループが見つかりません',
  ALREADY_EXISTS: 'このグループコードは既に使われています（大文字小文字の違いも同一とみなします）',
  EMAIL_ALREADY_EXISTS: 'このメールアドレスは既に他のユーザーが使用しています',
  INVALID_GROUP_CODE: 'グループコードは半角英数字・ハイフン・アンダースコアの30文字以内で入力してください',
  INVALID_GROUP_NAME: 'グループ名を255文字以内で入力してください',
  INVALID_STATUS: 'ステータスが不正です',
  INVALID_ADMIN_USER: '管理者ユーザーの入力内容が不正です',
  INVALID_LIMIT: `上限数は0〜${MAX_LIMIT}の整数で入力してください（空欄は無制限）`,
  RESERVED_GROUP_CODE: 'このグループコードはシステムで予約されているため使用できません',
  CANNOT_DISABLE_SYSTEM_GROUP: 'システム管理グループは停止できません',
  FORBIDDEN: 'この操作を行う権限がありません'
}

export const groupErrorMessage = (error) => {
  const code = error?.response?.data?.message
  return messages[code] || code || '保存に失敗しました'
}

export const GROUP_STATUS_ACTIVE = 1
export const GROUP_STATUS_DISABLED = 0

export const groupStatusOptions = [
  { value: GROUP_STATUS_ACTIVE, text: '有効' },
  { value: GROUP_STATUS_DISABLED, text: '停止' }
]

export const GROUP_CODE_PATTERN = /^[A-Za-z0-9_-]{1,30}$/

// adminApi の GroupServiceImpl.ReservedGroupCodes と同じ（ルーティングと衝突するもの）
export const RESERVED_GROUP_CODES = ['list', 'new']

// 上限数の入力値（文字列）→ API の値。空欄は無制限（null）、不正な値は undefined
export const parseLimit = (value) => {
  const text = String(value ?? '').trim()
  if (text === '') return null
  if (!/^\d+$/.test(text)) return undefined
  const n = Number(text)
  return n <= MAX_LIMIT ? n : undefined
}

// 現在数 / 上限 の表示（上限なしは「無制限」）
export const usageText = (count, max) => `${count} / ${max === null || max === undefined ? '無制限' : max}`
