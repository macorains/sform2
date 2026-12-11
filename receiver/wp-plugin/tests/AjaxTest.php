<?php
/**
 * admin-ajax.php 経由の各アクションのテスト（formApi はモックサーバー）
 */
class AjaxTest extends WP_Ajax_UnitTestCase {

    use MsformTestSetup;

    /** formApi が発行するキャッシュID（UUID） */
    const CACHE_ID = '0f8fad5b-d9cb-469f-a165-70867728950e';

    public function set_up() {
        parent::set_up();
        $this->set_up_msform();
    }

    public function tear_down() {
        $this->tear_down_msform();
        parent::tear_down();
    }

    /**
     * アクションを実行し、wp_die() に渡されたレスポンスを返す
     */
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

    public function test_validate_form() {
        $response = $this->call_ajax('msform_validate_form', [
            'form_id' => 'form-1',
            'data'    => ['name' => '山田', 'email' => 'a@example.com'],
        ]);

        // JS 側は JSON.parse(JSON.parse(response).data) で読む
        $data = json_decode(json_decode($response, true)['data'], true);
        $this->assertSame([], $data['validate_result']);
        $this->assertSame('cache-form-1', $data['cache_id']);
    }

    public function test_confirm_form() {
        $response = $this->call_ajax('msform_confirm_form', [
            'form_id'  => 'form-1',
            'data'     => ['name' => '山田'],
            'cache_id' => self::CACHE_ID,
        ]);

        $html = json_decode(json_decode($response, true)['data']);
        $this->assertSame('<div class="sform-form-wrapper">CONFIRM:form-1:' . self::CACHE_ID . '</div>', $html);
    }

    public function test_save_form() {
        $response = $this->call_ajax('msform_save_form', ['form_id' => 'form-1', 'cache_id' => self::CACHE_ID]);

        // JS 側は JSON.parse(JSON.parse(response).html) で読む
        $html = json_decode(json_decode($response, true)['html']);
        $this->assertSame('<div class="sform-form-wrapper">SAVED:form-1:' . self::CACHE_ID . '</div>', $html);
    }

    public function test_load_form() {
        $response = $this->call_ajax('msform_load_form', ['form_id' => 'form-1', 'cache_id' => self::CACHE_ID]);

        $this->assertSame(
            '<div class="sform-form-wrapper">LOAD:form-1:' . self::CACHE_ID . '</div><input type="hidden" id="sform_form_id" value="form-1"/>',
            $response
        );
    }

    // ---- パラメータの検証 ----

    /**
     * 最後に $path へ送った JSON リクエストの本文
     */
    private function last_api_body($path) {
        $requests = MsformMockApi::requests_to($path);
        $this->assertNotEmpty($requests, "{$path} が呼ばれていません");
        return json_decode(end($requests)['body'], true);
    }

    /**
     * @dataProvider cache_id_action_provider
     */
    public function test_invalid_cache_id_is_not_sent_to_api($action, $path) {
        $this->call_ajax($action, [
            'form_id'  => 'form-1',
            'cache_id' => '"><img src=x onerror=alert(1)>',
            'data'     => ['name' => 'x'],
        ]);

        $this->assertNull($this->last_api_body($path)['cache_id']);
    }

    public static function cache_id_action_provider() {
        return [
            ['msform_load_form', '/load'],
            ['msform_confirm_form', '/confirm'],
            ['msform_save_form', '/save'],
        ];
    }

    public function test_load_form_does_not_output_invalid_cache_id() {
        $response = $this->call_ajax('msform_load_form', ['form_id' => 'form-1', 'cache_id' => '<script>alert(1)</script>']);

        $this->assertStringNotContainsString('<script', $response);
    }

    public function test_post_data_is_unslashed_and_keeps_raw_input() {
        // WordPress は $_POST をスラッシュ付きにするので、外してから formApi に送る（エスケープは出力時に formApi が行う）
        $this->call_ajax('msform_confirm_form', [
            'form_id'  => 'form-1',
            'cache_id' => self::CACHE_ID,
            'data'     => wp_slash(['name' => "O'Brien", 'note' => "1行目\n<b>2行目</b>", 'nested' => ['x']]),
        ]);

        $this->assertSame(
            ['name' => "O'Brien", 'note' => "1行目\n<b>2行目</b>"],
            $this->last_api_body('/confirm')['postdata'],
            '文字列以外の値は送らないこと'
        );
    }

    public function test_post_data_keeps_numeric_column_ids() {
        // 項目IDは管理画面で自由に付けられるので "123" のような数字だけの ID もある（PHP では int キーになる）
        $this->call_ajax('msform_confirm_form', [
            'form_id'  => 'form-1',
            'cache_id' => self::CACHE_ID,
            'data'     => ['123' => '数字ID', 'name' => '山田'],
        ]);

        $this->assertSame(['123' => '数字ID', 'name' => '山田'], $this->last_api_body('/confirm')['postdata']);
    }

    public function test_post_data_with_sequential_numeric_ids_is_sent_as_json_object() {
        // "0","1" だけだと PHP の配列が JSON の配列 ["a","b"] になってしまい、formApi が項目IDで引けない
        $this->call_ajax('msform_validate_form', [
            'form_id' => 'form-1',
            'data'    => ['0' => 'a', '1' => 'b'],
        ]);

        $requests = MsformMockApi::requests_to('/validate');
        $postdata = json_decode(end($requests)['body'])->postdata;
        $this->assertInstanceOf(stdClass::class, $postdata);
        $this->assertSame(['0' => 'a', '1' => 'b'], (array)$postdata);
    }

    public function test_non_string_form_id_is_ignored() {
        $this->call_ajax('msform_validate_form', ['form_id' => ['form-1'], 'data' => ['name' => 'x']]);

        $this->assertSame('', $this->last_api_body('/validate')['hashed_form_id']);
    }

    // ---- 接続テスト（設定画面の「テスト」ボタン） ----

    /**
     * 接続テストを実行する。$role のユーザーでログインし、$with_nonce なら正しい nonce を付ける
     */
    private function call_connection_check(array $data, $role = 'administrator', $with_nonce = true) {
        wp_set_current_user(self::factory()->user->create(['role' => $role]));
        $post = ['data' => $data];
        if ($with_nonce) {
            $post['_ajax_nonce'] = wp_create_nonce('msform_connection_check');
        }
        return $this->call_ajax('msform_connection_check', $post);
    }

    private function valid_connection_data() {
        return [
            'api_url'  => MsformMockApi::url(),
            'group'    => 'test-group',
            'password' => 'test-password',
        ];
    }

    public function test_connection_check_as_admin() {
        $response = json_decode($this->call_connection_check($this->valid_connection_data()), true);

        $this->assertSame('test-token', trim($response['token']));
    }

    public function test_connection_check_reports_login_failure() {
        $data = array_merge($this->valid_connection_data(), ['password' => 'wrong']);
        $response = json_decode($this->call_connection_check($data), true);

        $this->assertSame('', $response['token']);
        $this->assertSame('invalid credentials', $response['message']);
    }

    public function test_connection_check_unslashes_input() {
        // WordPress は $_POST にスラッシュを付加するため、そのまま使うと引用符を含む値が変わってしまう
        $data = array_merge($this->valid_connection_data(), ['password' => wp_slash("pa'ss")]);
        $this->call_connection_check($data);

        parse_str(MsformMockApi::requests_to('/signin')[0]['body'], $params);
        $this->assertSame("pa'ss", $params['password']);
    }

    public function test_connection_check_handles_missing_fields() {
        $response = json_decode($this->call_connection_check([]), true);

        $this->assertSame('', $response['token']);
    }

    /**
     * @dataProvider non_admin_role_provider
     */
    public function test_connection_check_rejects_non_admin($role) {
        $response = $this->call_connection_check($this->valid_connection_data(), $role);

        $this->assertSame('-1', $response);
        $this->assertSame([], MsformMockApi::requests(), '権限の無いユーザーの指定 URL へリクエストしないこと');
    }

    public static function non_admin_role_provider() {
        return [['subscriber'], ['contributor'], ['author'], ['editor']];
    }

    public function test_connection_check_rejects_missing_nonce() {
        $response = $this->call_connection_check($this->valid_connection_data(), 'administrator', false);

        $this->assertSame('-1', $response);
        $this->assertSame([], MsformMockApi::requests(), 'CSRF で管理者に任意の URL へリクエストさせられないこと');
    }

    public function test_connection_check_rejects_invalid_nonce() {
        wp_set_current_user(self::factory()->user->create(['role' => 'administrator']));
        $response = $this->call_ajax('msform_connection_check', [
            'data'        => $this->valid_connection_data(),
            '_ajax_nonce' => 'invalid',
        ]);

        $this->assertSame('-1', $response);
        $this->assertSame([], MsformMockApi::requests());
    }

    // ---- 連続リクエスト制限 ----

    public function test_save_form_is_rate_limited() {
        $this->use_rate_limit_rules([
            'msform_save_form' => ['ip_ua' => [31536000, 2], 'ip' => [31536000, 20]],
        ]);
        $post = ['form_id' => 'form-1', 'cache_id' => self::CACHE_ID];

        $this->call_ajax('msform_save_form', $post);
        $this->call_ajax('msform_save_form', $post);
        $response = json_decode($this->call_ajax('msform_save_form', $post), true);

        $this->assertFalse($response['success']);
        $this->assertSame('too_many_requests', $response['data']['code']);
        $this->assertCount(2, MsformMockApi::requests_to('/save'), '拒否したリクエストは formApi に送らないこと');
        $this->assertCount(2, MsformMockApi::requests_to('/signin'));
    }

    /**
     * @dataProvider limited_action_provider
     */
    public function test_all_public_actions_are_rate_limited($action) {
        $this->use_rate_limit_rules([$action => ['ip_ua' => [31536000, 1]]]);
        $post = ['form_id' => 'form-1', 'cache_id' => self::CACHE_ID, 'data' => ['name' => 'x']];

        $this->call_ajax($action, $post);
        $response = json_decode($this->call_ajax($action, $post), true);

        $this->assertSame('too_many_requests', $response['data']['code']);
    }

    public static function limited_action_provider() {
        return [
            ['msform_load_form'],
            ['msform_validate_form'],
            ['msform_confirm_form'],
            ['msform_save_form'],
        ];
    }
}
