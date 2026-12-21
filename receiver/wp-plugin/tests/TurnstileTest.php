<?php
/**
 * Cloudflare Turnstile による送信前の人間確認のテスト
 *
 * siteverify API へのリクエストは pre_http_request フィルタで横取りし、外部へは送らない。
 */
class TurnstileTest extends WP_Ajax_UnitTestCase {

    use MsformTestSetup;

    const CACHE_ID = '0f8fad5b-d9cb-469f-a165-70867728950e';
    const SITE_KEY = '1x00000000000000000000AA';
    const SECRET_KEY = '1x0000000000000000000000000000000AA';
    const TOKEN = 'XXXX.DUMMY.TOKEN.XXXX';
    /** テスト用ではないシークレットキー（action を照合する） */
    const REAL_SECRET_KEY = '0x4AAAAAAAreal-secret_key';

    /** 横取りした siteverify へのリクエスト  [['url' => ..., 'body' => [...]], ...] */
    private $verify_requests = [];

    /** siteverify の応答（array: HTTP 応答, WP_Error: 通信エラー） */
    private $verify_response;

    public function set_up() {
        parent::set_up();
        $this->set_up_msform();
        $this->verify_requests = [];
        $this->respond_verify(200, ['success' => true, 'error-codes' => []]);
        add_filter('pre_http_request', [$this, 'intercept_http'], 10, 3);
    }

    public function tear_down() {
        remove_filter('pre_http_request', [$this, 'intercept_http'], 10);
        $this->tear_down_msform();
        parent::tear_down();
    }

    public function intercept_http($pre, $args, $url) {
        if ($url !== MacolaboSformTurnstile::VERIFY_URL) {
            return $pre;
        }
        $this->verify_requests[] = ['url' => $url, 'args' => $args];
        return $this->verify_response;
    }

    private function respond_verify($status, $body) {
        $this->verify_response = [
            'headers'  => [],
            'body'     => is_string($body) ? $body : json_encode($body),
            'response' => ['code' => $status, 'message' => ''],
            'cookies'  => [],
            'filename' => null,
        ];
    }

    private function enable_turnstile($site_key = self::SITE_KEY, $secret_key = self::SECRET_KEY) {
        update_option('msform_setting', array_merge(get_option('msform_setting'), [
            'turnstile_site_key'   => $site_key,
            'turnstile_secret_key' => $secret_key,
        ]));
    }

    private function call_ajax($action, array $post) {
        $_POST = $post;
        $this->_last_response = '';
        try {
            $this->_handleAjax($action);
        } catch (WPAjaxDieStopException $e) {
            return $e->getMessage();
        } catch (WPAjaxDieContinueException $e) {
            return $this->_last_response;
        }
        $this->fail("{$action} が wp_die() で終了しませんでした");
    }

    private function save(array $extra = []) {
        return $this->call_ajax('msform_save_form', array_merge(['form_id' => 'form-1', 'cache_id' => self::CACHE_ID], $extra));
    }

    private function assert_saved($response) {
        $html = json_decode(json_decode($response, true)['html']);
        $this->assertSame('<div class="sform-form-wrapper">SAVED:form-1:' . self::CACHE_ID . '</div>', $html);
        $this->assertCount(1, MsformMockApi::requests_to('/save'));
    }

    private function assert_rejected($response) {
        $response = json_decode($response, true);
        $this->assertFalse($response['success']);
        $this->assertSame('turnstile_failed', $response['data']['code']);
        $this->assertSame([], MsformMockApi::requests_to('/save'), '確認に失敗したら formApi に送らないこと');
        $this->assertSame([], MsformMockApi::requests_to('/signin'));
    }

    // ---- 無効時（従来どおり） ----

    public function test_save_without_turnstile_settings_does_not_verify() {
        $this->assert_saved($this->save());
        $this->assertSame([], $this->verify_requests);
    }

    /**
     * @dataProvider partial_keys_provider
     */
    public function test_turnstile_is_disabled_when_only_one_key_is_set($site_key, $secret_key) {
        $this->enable_turnstile($site_key, $secret_key);

        $this->assertFalse(MacolaboSformTurnstile::is_enabled());
        $this->assertSame('', MacolaboSformTurnstile::public_site_key());
        $this->assert_saved($this->save());
        $this->assertSame([], $this->verify_requests);
    }

    public static function partial_keys_provider() {
        return [
            'サイトキーのみ'       => [self::SITE_KEY, ''],
            'シークレットキーのみ' => ['', self::SECRET_KEY],
        ];
    }

    // ---- 有効時 ----

    public function test_save_with_valid_token() {
        $this->enable_turnstile();

        $this->assert_saved($this->save(['turnstile_token' => self::TOKEN]));

        $this->assertCount(1, $this->verify_requests);
        $request = $this->verify_requests[0];
        $this->assertSame('POST', $request['args']['method']);
        $this->assertSame([
            'secret'   => self::SECRET_KEY,
            'response' => self::TOKEN,
            'remoteip' => '192.0.2.10',
        ], $request['args']['body']);
    }

    public function test_token_is_unslashed() {
        $this->enable_turnstile();

        $this->save(['turnstile_token' => wp_slash("a'b")]);

        $this->assertSame("a'b", $this->verify_requests[0]['args']['body']['response']);
    }

    public function test_invalid_remote_ip_is_not_sent() {
        $this->enable_turnstile();
        $this->set_client('not-an-ip', 'MsformTest/1.0');

        $this->save(['turnstile_token' => self::TOKEN]);

        $this->assertArrayNotHasKey('remoteip', $this->verify_requests[0]['args']['body']);
    }

    public function test_save_rejected_when_verification_fails() {
        $this->enable_turnstile();
        $this->respond_verify(200, ['success' => false, 'error-codes' => ['invalid-input-response']]);

        $this->assert_rejected($this->save(['turnstile_token' => self::TOKEN]));
    }

    /**
     * error_log() の出力を一時ファイルに向けて $callback を実行し、出力内容を返す
     */
    private function capture_error_log(callable $callback) {
        $file = tempnam(sys_get_temp_dir(), 'msform-log');
        $original = ini_set('error_log', $file);
        try {
            $callback();
        } finally {
            ini_set('error_log', $original);
        }
        $log = (string) file_get_contents($file);
        unlink($file);
        return $log;
    }

    /**
     * @dataProvider config_error_code_provider
     */
    public function test_invalid_secret_is_always_logged($error_code) {
        $this->enable_turnstile();
        // Cloudflare はシークレットキーの不備を HTTP 400 + JSON で返す
        $this->respond_verify(400, ['success' => false, 'error-codes' => [$error_code], 'messages' => []]);

        $log = $this->capture_error_log(function () {
            $this->assert_rejected($this->save(['turnstile_token' => self::TOKEN]));
        });

        $this->assertStringContainsString('シークレットキーの設定が不正', $log);
        $this->assertStringContainsString($error_code, $log);
        $this->assertStringNotContainsString(self::SECRET_KEY, $log, 'シークレットキーの値はログに出さないこと');
    }

    public static function config_error_code_provider() {
        return [['invalid-input-secret'], ['missing-input-secret']];
    }

    public function test_user_side_failure_is_not_logged_as_config_error() {
        $this->enable_turnstile();
        $this->respond_verify(200, ['success' => false, 'error-codes' => ['invalid-input-response']]);

        $log = $this->capture_error_log(function () {
            $this->save(['turnstile_token' => self::TOKEN]);
        });

        $this->assertStringNotContainsString('シークレットキーの設定が不正', $log);
    }

    /**
     * @dataProvider missing_token_provider
     */
    public function test_save_rejected_without_calling_siteverify_when_token_is_missing_or_invalid(array $post) {
        $this->enable_turnstile();

        $this->assert_rejected($this->save($post));
        $this->assertSame([], $this->verify_requests);
    }

    public static function missing_token_provider() {
        return [
            'トークン無し'   => [[]],
            '空文字'         => [['turnstile_token' => '']],
            '配列'           => [['turnstile_token' => ['x']]],
            '長すぎる'       => [['turnstile_token' => str_repeat('a', MacolaboSformTurnstile::MAX_TOKEN_LENGTH + 1)]],
        ];
    }

    public function test_save_rejected_when_siteverify_is_unreachable() {
        $this->enable_turnstile();
        $this->verify_response = new WP_Error('http_request_failed', 'timeout');

        $this->assert_rejected($this->save(['turnstile_token' => self::TOKEN]));
    }

    /**
     * @dataProvider unexpected_response_provider
     */
    public function test_save_rejected_on_unexpected_siteverify_response($status, $body) {
        $this->enable_turnstile();
        $this->respond_verify($status, $body);

        $this->assert_rejected($this->save(['turnstile_token' => self::TOKEN]));
    }

    public static function unexpected_response_provider() {
        return [
            'HTTP 500'                => [500, ['success' => true]],
            'JSON でない'             => [200, '<html>error</html>'],
            'success が真偽値でない'  => [200, ['success' => 'true']],
            'success が無い'          => [200, ['error-codes' => []]],
        ];
    }

    public function test_rate_limit_is_checked_before_siteverify() {
        $this->enable_turnstile();
        $this->use_rate_limit_rules(['msform_save_form' => ['ip_ua' => [31536000, 1]]]);

        $this->save(['turnstile_token' => self::TOKEN]);
        $response = json_decode($this->save(['turnstile_token' => self::TOKEN]), true);

        $this->assertSame('too_many_requests', $response['data']['code']);
        $this->assertCount(1, $this->verify_requests, '連続リクエストで siteverify を呼ばせないこと');
    }

    public function test_missing_token_does_not_consume_rate_limit() {
        $this->enable_turnstile();
        $this->use_rate_limit_rules(['msform_save_form' => ['ip_ua' => [31536000, 1]]]);

        $this->assert_rejected($this->save());
        $this->assert_rejected($this->save(['turnstile_token' => '']));

        $this->assert_saved($this->save(['turnstile_token' => self::TOKEN]));
    }

    // ---- action の照合 ----

    public function test_save_with_matching_action() {
        $this->enable_turnstile(self::SITE_KEY, self::REAL_SECRET_KEY);
        $this->respond_verify(200, ['success' => true, 'error-codes' => [], 'action' => MacolaboSformTurnstile::ACTION]);

        $this->assert_saved($this->save(['turnstile_token' => self::TOKEN]));
    }

    /**
     * @dataProvider mismatched_action_provider
     */
    public function test_save_rejected_when_action_does_not_match(array $extra) {
        $this->enable_turnstile(self::SITE_KEY, self::REAL_SECRET_KEY);
        $this->respond_verify(200, array_merge(['success' => true, 'error-codes' => []], $extra));

        $this->assert_rejected($this->save(['turnstile_token' => self::TOKEN]));
    }

    public static function mismatched_action_provider() {
        return [
            '別の action'   => [['action' => 'login']],
            '空文字'        => [['action' => '']],
            'action が無い' => [[]],
        ];
    }

    public function test_test_secret_key_skips_action_check() {
        // Cloudflare のテスト用シークレットキーの応答には action が含まれない
        $this->enable_turnstile();
        $this->respond_verify(200, ['success' => true, 'error-codes' => [], 'hostname' => 'example.com']);

        $this->assert_saved($this->save(['turnstile_token' => self::TOKEN]));
    }

    /**
     * @dataProvider unguarded_action_provider
     */
    public function test_other_actions_do_not_require_token($action, $path) {
        $this->enable_turnstile();

        $this->call_ajax($action, ['form_id' => 'form-1', 'cache_id' => self::CACHE_ID, 'data' => ['name' => 'x']]);

        $this->assertCount(1, MsformMockApi::requests_to($path));
        $this->assertSame([], $this->verify_requests);
    }

    public static function unguarded_action_provider() {
        return [
            ['msform_load_form', '/load'],
            ['msform_validate_form', '/validate'],
            ['msform_confirm_form', '/confirm'],
        ];
    }

    // ---- ブラウザへのサイトキーの受け渡し ----

    private function footer_output() {
        ob_start();
        msform_js_footer();
        return ob_get_clean();
    }

    public function test_footer_outputs_site_key_when_enabled() {
        $this->enable_turnstile();

        $output = $this->footer_output();

        $this->assertStringContainsString('var msformTurnstileSiteKey = "' . self::SITE_KEY . '";', $output);
        $this->assertStringNotContainsString(self::SECRET_KEY, $output, 'シークレットキーをブラウザに渡さないこと');
        $this->assertStringContainsString("'turnstile_token' : msformTurnstile.token", $output);
        $this->assertStringContainsString('var msformTurnstileAction = "' . MacolaboSformTurnstile::ACTION . '";', $output);
    }

    public function test_footer_outputs_empty_site_key_when_disabled() {
        $this->enable_turnstile(self::SITE_KEY, '');

        $this->assertStringContainsString('var msformTurnstileSiteKey = "";', $this->footer_output());
    }

    public function test_footer_escapes_site_key() {
        $this->enable_turnstile('</script><script>alert(1)</script>');

        $this->assertStringNotContainsString('</script><script>alert(1)', $this->footer_output());
    }
}
