// adminApi の GroupController が返すエラーコード（{"message": code}）を表示用の文言に変換する
const messages = {
  NOT_FOUND: 'グループが見つかりません',
  ALREADY_EXISTS: 'このグループコードは既に使われています（大文字小文字の違いも同一とみなします）',
  EMAIL_ALREADY_EXISTS: 'このメールアドレスは既に他のユーザーが使用しています',
  INVALID_GROUP_CODE: 'グループコードは半角英数字・ハイフン・アンダースコアの30文字以内で入力してください',
  INVALID_GROUP_NAME: 'グループ名を255文字以内で入力してください',
  INVALID_STATUS: 'ステータスが不正です',
  INVALID_ADMIN_USER: '管理者ユーザーの入力内容が不正です',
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
