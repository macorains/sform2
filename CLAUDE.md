# CLAUDE.md

このファイルは、このリポジトリでコードを扱う際に Claude Code (claude.ai/code) に向けたガイダンスを提供します。

## プロジェクト概要

SForm2 は Web フォームの作成・ホスティングシステムです。サイト運営者は管理画面でフォームを設定し、
外部サイトに埋め込まれた小さな「レシーバ」スクリプトがフォームを表示し、送信データを送り返します。
また、送信されたフォームデータを外部システム（現状は Salesforce）へ転送する機能や、自動返信メール
の送信機能もサポートしています。

## リポジトリ構成

リポジトリルート（`/workspace`）は sbt/Scala（Play Framework）によるマルチモジュール構成であり、
それとは別に Vue の SPA と WordPress プラグインが存在します。

- `domain/` — 共有ライブラリ。エンティティ、DAO（ScalikeJDBC）、サービスを含む。両 API モジュールから依存される。
- `adminApi/` — 管理画面バックエンド（フォーム/転送/ユーザー管理、認証）を提供する Play アプリ。
- `formApi/` — レシーバスクリプトから呼び出される、公開向けフォームエンドポイントを提供する Play アプリ。
- `adminUi/` — 管理画面フロントエンド（Vue 3 の SPA）。Vite でビルド。
- `receiver/wp-plugin/` — 外部の WordPress サイトにフォームを埋め込み、`formApi` と通信する WordPress プラグイン（PHP）。
- `wordpress/` — `receiver/wp-plugin` のテスト用ホスト環境として使われる、vendored かつ gitignore 対象の
  WordPress コア一式。このプロジェクトのソースコードではないため、アプリケーションコードとして編集・
  ドキュメント化の対象にしないこと。
- `docker/`, `.devcontainer/` — ローカル/開発用および本番用イメージのコンテナ定義。
- `testdata/` — `domain/src/test/data` とは別に存在する、独立した SQL フィクスチャ群。

## コマンド

### Scala/Play バックエンド（domain, adminApi, formApi）

この環境には sbt がインストールされており、Scala モジュールのコンパイル・テストを検証に使えます。
コードを読んで判断するだけで済ませず、変更後は必ず該当モジュールの sbt コマンドを実行してください。

**注意**: sbt のプロジェクト ID はディレクトリ名（`adminApi`/`formApi`）とは異なります。`build.sbt`
上の ID は `domain`（一致）、`admin`（`adminApi/` に対応）、`form`（`formApi/` に対応）です。不明な
場合は `sbt projects` で確認してください。

```
sbt "domain/test"                 # domain モジュールの ScalaTest スイートを実行
sbt "admin/run"                   # 管理 API（Play の開発サーバー）を起動
sbt "form/run"                    # フォーム API（Play の開発サーバー）を起動
sbt "domain/testOnly *ClassName*" # 単一のテストクラスを実行（他モジュールも同様に <id>/testOnly）
```

domain のテストは `sform-mysql` の `sform_test` スキーマを使い、テスト開始時に `adminApi/conf/evolutions/default`
を自動適用する（`models/helper/TestDatabase`）。テスト用に DDL を別途書かないこと。evolution の状態が食い違って
適用に失敗する場合は、`sform_test` を `DROP DATABASE` して `CREATE DATABASE sform_test CHARACTER SET utf8mb4 COLLATE utf8mb4_bin`
で作り直せばよい（データは各 Spec の fixture が投入するので失うものはない）。`SalesforceTransferSpec` は本物の
Salesforce に接続するため、`SF_API_URL` などの環境変数が無いとキャンセル（skip）される。

なお `formApi/build.gradle`（この モジュール向けの、Gradle/Play を使った別のビルド経路）も存在します
が、`build.sbt`（`domain` + `adminApi` + `formApi` を aggregate する）が主となる sbt ビルドです。

### adminUi（Vue SPA）

```
cd adminUi
npm run dev        # Vite の開発サーバー
npm run build       # 本番ビルド
npm run lint         # eslint --fix
npm run format      # prettier --write src/
```

### receiver/wp-plugin（WordPress での動作確認）

devcontainer 作成時に `.devcontainer/setup-wordpress.sh`（冪等、手動再実行可）が `wordpress/` を
用意する。DB は `sform-mysql` の `wp` スキーマ、プラグインは `receiver/wp-plugin` へのシンボリック
リンクなので、`receiver/wp-plugin` を編集すればそのまま反映される。

```
wp server --host=0.0.0.0 --port=8081 --path=wordpress   # WordPress（http://localhost:8081, 新規作成時は admin/admin）
sbt "form/run 9002"                                       # プラグインの接続先 formApi
```

プラグイン設定（管理画面「Sform設定」）の URL は `http://localhost:9002`。グループ/パスワードは手動で入力する。

テストは PHPUnit + wp-phpunit（WordPress 公式テストライブラリ）による結合テスト。`wordpress/` のコアと
`sform-mysql` の `wp_test` スキーマ（実行のたびに初期化される）を使い、formApi はモック
（`tests/mock-api/router.php`）を自動起動するので sbt の起動は不要。

```
cd receiver/wp-plugin
composer install                        # 初回のみ（vendor/ は gitignore 対象）
vendor/bin/phpunit                      # 全テスト（known-bug グループは除外）
vendor/bin/phpunit --filter RateLimiter # 一部のみ
vendor/bin/phpunit --group known-bug    # 既知の不具合を記録したテスト（修正するまで失敗する）
```

## アーキテクチャ

### domain モジュール

- `models/entity/**` — ScalikeJDBC の `SQLSyntaxSupport` を介して DB テーブルにマッピングされる
  case class 群。アグリゲート（`form`, `transfer`, `formtransfertask`, `user`, `api_token` など）
  ごとにグループ化されている。
- `models/daos/**` — テーブルごとに `XxxDAO` トレイトと `XxxDAOImpl` クラスが1組ずつ存在する。
  コントローラ/サービスはトレイトに依存し、DB アクセスは常に暗黙の `DBSession` を通して行う。
- `services/**` — アグリゲートごと、さらに動詞のサブパッケージごとに整理されている（例:
  `services/Form/{insert,update,delete,get,list,load,post,sendtestmail,validate}`）。各サブパッ
  ケージには、その1つの操作用の Request/Response DTO と、それを実装するサービスクラスが入っている。
  既存アグリゲートに新しい操作を追加する場合は、単一の巨大なサービスにメソッドを追加するのではなく、
  この動詞サブパッケージの規約に従うこと。
- JSON のシリアライズ/デシリアライズには、コンパニオンオブジェクト内で Play JSON の
  `Json.format[T]` マクロを使用する。カスタムの `Reads`/`Writes` は、フィールド名が実際に食い違う
  場合（例: リクエストの camelCase フィールドと DB/JSON の snake_case キーの違い、`_type`/
  `auto_number` のようにリマップが必要なフィールドなど）にのみ書かれている。新しいフィールドを
  追加する前に、同じアグリゲート内の既存 DTO で期待されるキー名を確認すること。この不一致がこれ
  までにも繰り返しバグの原因となっている。

### adminApi / formApi（Play アプリ）

- どちらも独立した Play アプリケーション（それぞれ独自の `conf/routes`、`conf/application.conf`
  を持つ）であり、いずれも `.dependsOn(domain)` する。同一プロセスは共有しない。
- `adminApi` はフォーム/転送/ユーザーの CRUD と管理者認証を担当し、`formApi` は外部のレシーバ
  スクリプトが呼び出す最小限のインターフェース（`/signin`, `/validate`, `/confirm`, `/save`,
  `/load`, `/forminputjs/*`）を提供する。
- 認証には `pac4j`（`play-pac4j`）を使用し、各アプリの `modules/SecurityModule.scala` で配線されて
  いる。アプリごとに方式が異なる点に注意:
  - `adminApi`: ログインは `OidcClient`（Google OIDC、`/oidc`）。ログイン後の状態は Play のセッション
    Cookie（HttpOnly / SameSite=Lax、`user_id`/`user_group`/`user_role` のみ）だけで管理し、各 API は
    `controllers/SessionAuthentication.scala` の `Authenticated`（セッション不備・所属グループ停止なら 401）、
    `GroupAdminAuthenticated`（role = admin、不足なら 403）、`SystemAdminAuthenticated`（システム管理
    グループの admin）のいずれかで保護する。グループの有効判定はリクエストごとに `m_group` を引くため、
    `SessionAuthentication` を mix-in するコントローラは `val groupService: GroupService` を注入すること。
    JWT/`HeaderClient` は使わない。Cookie 認証なので CSRF 対策（`X-Requested-With` ヘッダー必須 +
    CORS の `allowedOrigins` + `bypassCorsTrustedOrigins = false`）を崩さないこと。管理画面と
    adminApi は same-site に配置する必要がある。
  - `formApi`: `HeaderClient`（`X-Auth-Token` による JWT）。レシーバ（WordPress プラグイン）が使う。
    JWT の署名（`SignInController`）と検証（`SecurityModule.jwtVerificationSecret`）はどちらも `sform.jwt.secret`
    （環境変数 `SFORM_JWT_SECRET`）を使う。JWT の `user_group` でフォームのグループを判定するので、検証側に固定値を
    書かないこと（誰でも JWT を偽造できてしまう）。未設定なら `/signin` は 500、検証は起動ごとのランダム値で全て拒否する。
    JWT には `sform.jwt.expiration`（既定 5 分）の `exp` を付け、検証側（`security/ExpiringJwtAuthenticator`）は
    期限切れと `exp` の無い JWT を拒否する。プラグインは API を呼ぶたびに `/signin` するので短くてよい。停止したグループは
    発行済みの JWT でも使えないよう、`FormController` がリクエストごとに `m_group` を確認して 403 を返す。
  - `FormClient`/`DirectFormClient`（`SqlAuthencator` によるユーザー名/パスワード認証）も登録されている。
- adminUi のログイン状態は Pinia の `stores/auth.js`（`/me` で取得）が持ち、`router/index.js` の
  `beforeEach` でガードする。401 は `main.js` で登録したハンドラが一括でログイン画面へ遷移させる。
- ルーティングは通常の Play のルートファイル（`conf/routes`）でコントローラのアクションに直接
  マッピングされており、別途 API バージョニング層は存在しない。

### adminUi

- `vue` を `@vue/compat` に alias した Vue 3 アプリ。ランタイムは `src/main.js` の `configureCompat` で
  MODE 3（Vue 3 の挙動）だが、テンプレートのコンパイラは `vite.config.js` の `compatConfig` で MODE 2
  （Vue 2 互換）のまま。コンポーネント追加時は Vue 2/3 の API の差異に注意すること。UI キットは
  Bootstrap 5 + `bootstrap-vue-3`。
- ルーティングは `src/router/index.js` にフラットな `vue-router` テーブルとして定義され、状態管理
  は Pinia（`src/stores`）を使用する。
- `adminApi` とは `axios` 経由の HTTP 通信で連携する。

### receiver/wp-plugin

- ビルドステップを持たない素の PHP 製 WordPress プラグイン。`macolabo-sform.php` がエントリー
  ポイントで、WP のフック/ショートコードを `macolabo-sform-loader.php`（表示/読み込みロジック）
  と `macolabo-sform-setting.php`（プラグイン設定）に接続する。`macolabo-sform.js` は確認/キャン
  セルといったフォームのクライアント側フローを、`formApi` への AJAX 通信で処理する。
- このリポジトリ内に vendored されている `wordpress/` をホスト WP 環境として、そこに対してプラグ
  インの動作確認を行う。ただし WP コア自体はプロジェクトのコードではない。
- 送信前の人間確認は Cloudflare Turnstile（`macolabo-sform-turnstile.php`）。プラグイン設定にサイトキーと
  シークレットキーが両方あるときだけ有効で、確認画面にウィジェットを出し、`msform_save_form` で siteverify を
  検証してから `/save` を呼ぶ（失敗は 403 `turnstile_failed`、通信エラーも拒否）。formApi はプラグインの APIトークン
  無しに呼べないので検証はプラグインだけで行い、formApi/DB 側には設定を持たない。キーは英数字・`_`・`-` 以外を
  含むと設定画面で保存しない。シークレットキーの不備は siteverify が HTTP 400 + `invalid-input-secret` で返すので、
  ステータスより先に error-codes を見て、WP_DEBUG に関係なく error_log に残す。siteverify の `action` は
  `MacolaboSformTurnstile::ACTION`（JS にも同じ値を出力）と照合する。ただしテスト用シークレットの応答には `action` が無いので、
  そのときだけ照合しない（`hostname` はテスト用だと常に `example.com` で、複数ドメイン運用もあるため照合しない）。トークンが
  無い・形式不正の送信は連続リクエスト制限より前に弾き（制限の回数を消費させない）、siteverify は制限の後に呼ぶ。ローカル確認は Cloudflare の
  テスト用キー（サイトキー `1x00000000000000000000AA` / シークレット `1x0000000000000000000000000000000AA`）で行える。

### グループ（テナント）

- `m_group`（evolution 7）がグループのマスタ。`group_code` は各テーブルの `user_group` と同じ値で、
  `d_apitoken` や WP プラグインの設定値にもなるため作成後は変更しない。`m_userinfo.user_group` などが
  大文字小文字を区別しない照合順序のため、`group_code` も ci（`Admin` と `admin` は同一）。
- `is_system = 1` のグループ（既存の `Admin`）の admin ロールがシステム管理者で、`/system/group/*` と
  管理画面の `/system` でグループの作成・編集・停止を行う。停止したグループは adminApi へのログイン・
  API 呼び出しと、formApi の `/signin`（JWT 発行）が拒否される。
- ログインはメールアドレスだけでユーザーを特定するため、メールアドレスはグループをまたいで一意
  （`UserDAO.isEmailTaken`）。
- 上限数は `m_group.max_users` / `max_forms`（evolution 8、NULL は無制限）。ユーザー・フォームを新規作成する
  処理は `GroupQuotaService.withinUserQuota` / `withinFormQuota` の block 内で、渡された DBSession を使って
  行うこと（グループ行を `FOR UPDATE` でロックしてから件数を数えるので、同時作成でも上限を超えない）。
  `FormDAO.update` は `id` が無いと新規作成になるため、`/form` からの保存も上限の対象。上限を下げても既存データは
  消さない。超過時は 409 + `{"message":"USER_LIMIT_EXCEEDED" | "FORM_LIMIT_EXCEEDED"}`。現在数と上限は
  `GET /group/usage`（adminUi の `composables/useGroupUsage.js`）。
- formApi は JWT の `user_group` に属するフォームだけを扱う（`FormController` がグループを取り出し、`FormExecuteService` →
  `FormDAO.findByHashedId(userGroup, hashedFormId)`）。別グループのフォームは 404、グループの無い JWT は 403。
  `FormDAO.get(hashedFormId)`（グループ条件なし）はレシーバからの入力に使わないこと。
- グループコード `list` / `new` は `/system/group/*` のルートと衝突するため予約語。
- システム管理者は `/system/group/:group_code/user`（`SystemUserController`、管理画面は
  `/system/group/:group_code/user`）で任意のグループ（停止中も含む）のユーザーを管理できる。グループ管理者用の
  `/user` と同じ `UserService` を対象グループを明示して呼ぶので、チェック内容（メールアドレスの一意・上限数・
  他グループのユーザーの付け替え防止・ロールは admin / operator のみ）は共通。UserService の
  `getList` / `save` / `checkSaveRequest` / `delete` は SessionInfo ではなく対象のグループコードを受け取る。
- 自分自身のユーザーは削除できない（`UserService.delete` が `CANNOT_DELETE_SELF` を返し、API は 400）。
- グループ最後の管理者は自分自身を admin 以外に変更できない（`UserService.save` が `CANNOT_DEMOTE_LAST_ADMIN`、
  API は 400）。同時に降格して 0 人にならないよう、`GroupQuotaService.withGroupLock` でグループ行をロックして
  他の管理者数（`UserDAO.countAdmins`）を数えてから、同じトランザクションで `UserDAO.updateUser` する。
  他の管理者による降格・削除は制限していない。

## 既知の注意点（Known gotchas）

- `domain` 内のカスタム Play JSON `Reads`/`Writes` は、これまで実際の DB カラム名からズレることが
  たびたびあった（`type_Code`/`uce_bcc` のようなタイプミス、`form_transfer_task_condition` と
  `form_transfer_task_conditions` のような単数/複数の不一致、同じアグリゲートの似た Insert/Update
  リクエスト DTO 間で誤ったキー参照を使い回してしまう問題 — 例: Transfer config のリクエストで
  誤った id フィールド名を再利用していたケースなど）。シリアライズ関連のコードを触る際は、兄弟
  DTO との比較だけでなく、DAO/エンティティ側の実際の DB カラム名と突き合わせて確認すること。
- レシーバに返すフォーム画面（入力・確認・完了）の HTML は `services/Form/render/FormHtmlRenderer`（DB に
  アクセスしない純粋な関数）が生成し、formApi の `FormExecuteService` と adminApi のプレビュー
  （`POST /form/preview`、`services/Form/preview`）で共用している。出力を変えると実際のフォーム画面も変わる。
  文言（`input_header` など）は HTML としてそのまま埋め込むため、管理画面ではプレビューを sandbox の
  iframe でしか表示しないこと。
- `SalesforceSObjectsDescribeResponseField` と `UserSaveRequest` は、Salesforce の Describe API
  とのフィールド名の食い違いや camelCase と snake_case の違いにより、意図的にカスタムの
  Reads/Writes を持つ DTO の例である。これらを安易に `Json.format[T]` に「簡略化」しないこと。
