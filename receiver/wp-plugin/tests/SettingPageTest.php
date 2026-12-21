<?php
/**
 * MacolaboSformSettingPage のテスト
 */
class SettingPageTest extends WP_UnitTestCase {

    /** @var MacolaboSformSettingPage */
    private $page;

    public static function set_up_before_class() {
        parent::set_up_before_class();
        require_once ABSPATH . 'wp-admin/includes/template.php';   // add_settings_error() など
    }

    public function set_up() {
        parent::set_up();
        global $wp_settings_errors;
        $wp_settings_errors = [];
        update_option('msform_setting', [
            'api_url'  => 'http://old.example.com',
            'group'    => 'old-group',
            'password' => 'old-password',
        ]);
        $this->page = new MacolaboSformSettingPage();
    }

    private function error_codes() {
        return array_column(get_settings_errors('msform_setting'), 'code');
    }

    public function test_registers_admin_hooks() {
        $this->assertSame(10, has_action('admin_menu', [$this->page, 'add_plugin_page']));
        $this->assertSame(10, has_action('admin_init', [$this->page, 'page_init']));
    }

    public function test_sanitize_accepts_valid_input() {
        $result = $this->page->sanitize([
            'api_url'  => ' http://api.example.com ',
            'group'    => 'group-1',
            'password' => 'token-1',
        ]);

        $this->assertSame([
            'api_url'  => 'http://api.example.com',
            'group'    => 'group-1',
            'password' => 'token-1',
            'turnstile_site_key'   => '',
            'turnstile_secret_key' => '',
        ], $result);
        $this->assertSame([], $this->error_codes());
    }

    public function test_sanitize_strips_tags() {
        $result = $this->page->sanitize([
            'api_url'  => 'http://api.example.com',
            'group'    => '<b>group</b>',
            'password' => 'token',
        ]);

        $this->assertSame('group', $result['group']);
    }

    public function test_sanitize_keeps_old_values_and_reports_errors_for_empty_input() {
        $result = $this->page->sanitize(['api_url' => '', 'group' => '   ', 'password' => '']);

        $this->assertSame([
            'api_url'  => 'http://old.example.com',
            'group'    => 'old-group',
            'password' => 'old-password',
            'turnstile_site_key'   => '',
            'turnstile_secret_key' => '',
        ], $result);
        $this->assertSame(['api_url', 'group', 'password'], $this->error_codes());
    }

    public function test_sanitize_handles_missing_keys_without_previous_settings() {
        delete_option('msform_setting');

        $result = $this->page->sanitize([]);

        $this->assertSame([
            'api_url' => '', 'group' => '', 'password' => '', 'turnstile_site_key' => '', 'turnstile_secret_key' => '',
        ], $result);
        $this->assertSame(['api_url', 'group', 'password'], $this->error_codes());
    }

    // ---- Turnstile ----

    private function valid_input(array $turnstile) {
        return array_merge(['api_url' => 'http://api.example.com', 'group' => 'group-1', 'password' => 'token-1'], $turnstile);
    }

    public function test_sanitize_accepts_turnstile_keys() {
        $result = $this->page->sanitize($this->valid_input([
            'turnstile_site_key'   => ' 0x4AAAAAAA-site ',
            'turnstile_secret_key' => '0x4AAAAAAA-secret',
        ]));

        $this->assertSame('0x4AAAAAAA-site', $result['turnstile_site_key']);
        $this->assertSame('0x4AAAAAAA-secret', $result['turnstile_secret_key']);
        $this->assertSame([], $this->error_codes());
    }

    public function test_sanitize_allows_clearing_turnstile_keys() {
        update_option('msform_setting', array_merge(get_option('msform_setting'), [
            'turnstile_site_key' => 'old-site', 'turnstile_secret_key' => 'old-secret',
        ]));

        $result = $this->page->sanitize($this->valid_input(['turnstile_site_key' => '', 'turnstile_secret_key' => '']));

        $this->assertSame('', $result['turnstile_site_key'], '空欄にすれば Turnstile を使わない設定に戻せること');
        $this->assertSame('', $result['turnstile_secret_key']);
        $this->assertSame([], $this->error_codes());
    }

    /**
     * @dataProvider partial_turnstile_provider
     */
    public function test_sanitize_warns_when_only_one_turnstile_key_is_set(array $turnstile) {
        $result = $this->page->sanitize($this->valid_input($turnstile));

        $this->assertSame(['turnstile'], $this->error_codes());
        $this->assertSame($turnstile['turnstile_site_key'], $result['turnstile_site_key'], '入力した値は保存すること');
    }

    public static function partial_turnstile_provider() {
        return [
            'サイトキーのみ'       => [['turnstile_site_key' => 'site', 'turnstile_secret_key' => '']],
            'シークレットキーのみ' => [['turnstile_site_key' => '', 'turnstile_secret_key' => 'secret']],
        ];
    }

    public function test_sanitize_ignores_non_string_turnstile_keys() {
        $result = $this->page->sanitize($this->valid_input(['turnstile_site_key' => ['x'], 'turnstile_secret_key' => ['y']]));

        $this->assertSame('', $result['turnstile_site_key']);
        $this->assertSame('', $result['turnstile_secret_key']);
    }

    /**
     * @dataProvider invalid_turnstile_key_provider
     */
    public function test_sanitize_rejects_turnstile_key_with_invalid_characters($key, $value) {
        update_option('msform_setting', array_merge(get_option('msform_setting'), [
            'turnstile_site_key' => 'old-site', 'turnstile_secret_key' => 'old-secret',
        ]));
        $input = ['turnstile_site_key' => 'new-site', 'turnstile_secret_key' => 'new-secret'];
        $input[$key] = $value;

        $result = $this->page->sanitize($this->valid_input($input));

        $this->assertSame([$key], $this->error_codes());
        $expected = ['turnstile_site_key' => 'new-site', 'turnstile_secret_key' => 'new-secret'];
        $expected[$key] = $key === 'turnstile_site_key' ? 'old-site' : 'old-secret';
        $this->assertSame($expected['turnstile_site_key'], $result['turnstile_site_key'], '不正な値は保存せず元の値のままにすること');
        $this->assertSame($expected['turnstile_secret_key'], $result['turnstile_secret_key']);
    }

    public static function invalid_turnstile_key_provider() {
        return [
            'シークレットキーに空白と+'   => ['turnstile_secret_key', '1x000000000000000 +0000000000000000AA'],
            'シークレットキーに改行'      => ['turnstile_secret_key', "1x0000\n0000AA"],
            'サイトキーにタグ'            => ['turnstile_site_key', '<b>site</b>'],
            'サイトキーに全角文字'        => ['turnstile_site_key', '１x00AA'],
        ];
    }

    public function test_sanitize_rejected_turnstile_key_without_previous_value_reports_partial_setting() {
        $result = $this->page->sanitize($this->valid_input([
            'turnstile_site_key' => 'site', 'turnstile_secret_key' => 'bad secret',
        ]));

        $this->assertSame('', $result['turnstile_secret_key']);
        $this->assertSame(['turnstile_secret_key', 'turnstile'], $this->error_codes());
    }

    public function test_registers_turnstile_fields() {
        global $wp_settings_fields;
        $this->page->page_init();

        $fields = $wp_settings_fields['msform_setting']['msform_setting_turnstile_section_id'];
        $this->assertSame(['turnstile_site_key', 'turnstile_secret_key'], array_keys($fields));
    }
}
