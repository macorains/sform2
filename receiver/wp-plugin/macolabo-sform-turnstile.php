<?php
/**
 * Cloudflare Turnstile による送信前の人間確認
 *
 * プラグイン設定（msform_setting）にサイトキーとシークレットキーが両方入っているときだけ有効になる。
 * 確認画面にウィジェットを表示し（macolabo-sform.php の JS）、「送信」時に受け取ったトークンを
 * msform_save_form で siteverify API に問い合わせて検証する。formApi はプラグインの APIトークン無しには
 * 呼べないため、ここ（admin-ajax の入口）で止めれば十分。
 */
class MacolaboSformTurnstile {

    const VERIFY_URL = 'https://challenges.cloudflare.com/turnstile/v0/siteverify';

    /** Turnstile のトークンの最大長（公式ドキュメント記載） */
    const MAX_TOKEN_LENGTH = 2048;

    /** siteverify のエラーコードのうち、利用者ではなくシークレットキーの設定の問題を示すもの */
    const CONFIG_ERROR_CODES = ['invalid-input-secret', 'missing-input-secret'];

    /** ウィジェットに指定する action（macolabo-sform.php の JS と同じ値）。siteverify の結果と照合する */
    const ACTION = 'msform_save';

    /**
     * Cloudflare のテスト用シークレットキー。siteverify の応答に action が含まれないので、これらのときだけ action の照合を省く
     * https://developers.cloudflare.com/turnstile/troubleshooting/testing/
     */
    const TEST_SECRET_KEYS = [
        '1x0000000000000000000000000000000AA',
        '2x0000000000000000000000000000000AA',
        '3x0000000000000000000000000000000AA',
    ];

    /**
     * サイトキーとシークレットキーが両方設定されているか
     */
    public static function is_enabled() {
        return self::site_key() !== '' && self::secret_key() !== '';
    }

    /**
     * ブラウザに渡すサイトキー。無効時は空文字
     */
    public static function public_site_key() {
        return self::is_enabled() ? self::site_key() : '';
    }

    /**
     * 有効なら $_POST['turnstile_token'] の形式だけを確認し、不正なら 403 を返して処理を終了する（siteverify は呼ばない）。
     * 連続リクエスト制限より前に呼び、トークンの無い送信で利用者の制限回数を消費させないためのもの。
     */
    public static function guard_token_format() {
        if (self::is_enabled() && !self::is_valid_token_format(self::posted_token())) {
            self::reject();
        }
    }

    /**
     * 有効なら $_POST['turnstile_token'] を siteverify で検証し、失敗なら 403 を返して処理を終了する。成功・無効時は戻る。
     * siteverify を連打させないよう、連続リクエスト制限の後に呼ぶ。
     */
    public static function guard() {
        if (self::is_enabled() && !self::verify(self::posted_token())) {
            self::reject();
        }
    }

    private static function posted_token() {
        return isset($_POST['turnstile_token']) && is_string($_POST['turnstile_token']) ? wp_unslash($_POST['turnstile_token']) : '';
    }

    private static function is_valid_token_format($token) {
        return is_string($token) && $token !== '' && strlen($token) <= self::MAX_TOKEN_LENGTH;
    }

    private static function reject() {
        wp_send_json_error(['code' => 'turnstile_failed'], 403);
    }

    /**
     * トークンを siteverify API で検証する。通信エラーなど判定できない場合も false（送信させない）
     */
    public static function verify($token) {
        if (!self::is_valid_token_format($token)) {
            return false;
        }
        $body = [
            'secret'   => self::secret_key(),
            'response' => $token,
        ];
        $ip = self::remote_ip();
        if ($ip !== '') {
            $body['remoteip'] = $ip;
        }

        $response = wp_remote_post(self::VERIFY_URL, [
            'timeout' => 10,
            'body'    => $body,
        ]);
        if (is_wp_error($response)) {
            _log('msform turnstile: siteverify request failed: ' . $response->get_error_message());
            return false;
        }
        $status = wp_remote_retrieve_response_code($response);
        $result = json_decode(wp_remote_retrieve_body($response), true);
        if (!is_array($result)) {
            _log("msform turnstile: unexpected siteverify response (status={$status})");
            return false;
        }
        // シークレットキーの不備は HTTP 400 + JSON の error-codes で返るので、ステータスより先にエラーコードを見る
        if (($result['success'] ?? false) !== true) {
            $error_codes = array_map('strval', (array) ($result['error-codes'] ?? []));
            if (array_intersect($error_codes, self::CONFIG_ERROR_CODES)) {
                // 利用者ではなく設定の問題で、直すまで誰も送信できないので WP_DEBUG に関係なく記録する（キーの値は出さない）
                error_log('msform turnstile: シークレットキーの設定が不正なため、送信をすべて拒否しています。Sform設定の Turnstile シークレットキーを確認してください (' . implode(',', $error_codes) . ')');
            } else {
                _log('msform turnstile: verification failed: ' . implode(',', $error_codes));
            }
            return false;
        }
        if ($status !== 200) {
            _log("msform turnstile: unexpected siteverify response (status={$status})");
            return false;
        }
        // 同じサイトキーの別のウィジェット（別の用途）で発行されたトークンを通さない
        if (!in_array(self::secret_key(), self::TEST_SECRET_KEYS, true) && ($result['action'] ?? null) !== self::ACTION) {
            _log('msform turnstile: action mismatch: ' . (is_scalar($result['action'] ?? null) ? $result['action'] : '(none)'));
            return false;
        }
        return true;
    }

    private static function site_key() {
        return self::option('turnstile_site_key');
    }

    private static function secret_key() {
        return self::option('turnstile_secret_key');
    }

    private static function option($key) {
        $options = get_option('msform_setting');
        return is_array($options) && isset($options[$key]) && is_string($options[$key]) ? $options[$key] : '';
    }

    /**
     * siteverify に渡すクライアント IP（任意項目）。連続リクエスト制限と同じく msform_client_ip フィルタで差し替えられる
     */
    private static function remote_ip() {
        $ip = isset($_SERVER['REMOTE_ADDR']) ? (string) $_SERVER['REMOTE_ADDR'] : '';
        $ip = (string) apply_filters('msform_client_ip', $ip);
        return filter_var($ip, FILTER_VALIDATE_IP) ? $ip : '';
    }
}
