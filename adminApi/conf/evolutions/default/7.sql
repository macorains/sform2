# --- !Ups
-- グループ（会社・団体の単位）マスタ
-- group_code は既存の各テーブルの user_group と同じ値。d_apitoken やレシーバ（WP プラグイン）の
-- 設定値として外部にも出ているため、作成後は変更しない。
-- m_userinfo.user_group などが大文字小文字を区別しない照合順序（utf8mb3_general_ci）のため、
-- 大文字小文字違いの別グループ（例: Admin と admin）を作れないよう group_code も ci にする。
CREATE TABLE m_group (
  group_code    VARCHAR(30)  CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL,
  group_name    VARCHAR(255) NOT NULL,
  status        INT          NOT NULL DEFAULT 1,
  is_system     TINYINT      NOT NULL DEFAULT 0,
  created_user  VARCHAR(255) NOT NULL,
  modified_user VARCHAR(255) NOT NULL,
  created       DATETIME     NOT NULL,
  modified      DATETIME     NOT NULL,
  PRIMARY KEY (group_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin;

-- 既存データに存在するグループを登録する（重複は主キーで除外）
INSERT IGNORE INTO m_group (group_code, group_name, status, is_system, created_user, modified_user, created, modified)
SELECT g, g, 1, 0, 'migration', 'migration', NOW(), NOW() FROM (
  SELECT CONVERT(user_group USING utf8mb4) COLLATE utf8mb4_general_ci AS g FROM m_userinfo WHERE user_group IS NOT NULL AND user_group <> ''
  UNION SELECT CONVERT(user_group USING utf8mb4) COLLATE utf8mb4_general_ci FROM d_form WHERE user_group IS NOT NULL AND user_group <> ''
  UNION SELECT CONVERT(user_group USING utf8mb4) COLLATE utf8mb4_general_ci FROM d_transfer_config WHERE user_group <> ''
  UNION SELECT CONVERT(user_group USING utf8mb4) COLLATE utf8mb4_general_ci FROM d_apitoken WHERE user_group <> ''
) AS existing_groups;

-- システム管理グループ（サービス運営者）。従来から "admin" グループを特別扱いしている（UserDAO.countAdminUsers）
INSERT IGNORE INTO m_group (group_code, group_name, status, is_system, created_user, modified_user, created, modified)
VALUES ('Admin', 'Admin', 1, 1, 'migration', 'migration', NOW(), NOW());
UPDATE m_group SET is_system = 1 WHERE group_code = 'admin';

# --- !Downs
DROP TABLE IF EXISTS m_group;
