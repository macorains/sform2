# --- !Ups
-- グループごとの上限数（NULL は無制限）
-- 上限を超えた既存データはそのまま残し、新規作成だけを拒否する
ALTER TABLE m_group
  ADD COLUMN max_users INT NULL AFTER is_system,
  ADD COLUMN max_forms INT NULL AFTER max_users;

# --- !Downs
ALTER TABLE m_group
  DROP COLUMN max_forms,
  DROP COLUMN max_users;
